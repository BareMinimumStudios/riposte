package nel.riposte.neoforge

import com.google.gson.Gson
import nel.riposte.FinisherDefinition
import nel.riposte.FinisherCameraTrack
import nel.riposte.config.RiposteConfig
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.server.packs.resources.SimplePreparableReloadListener
import net.minecraft.sounds.SoundSource
import net.minecraft.util.profiling.ProfilerFiller
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.AddReloadListenerEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.network.PacketDistributor
import org.slf4j.LoggerFactory
import java.util.WeakHashMap

internal class NeoForgeFinishers(private val config: RiposteConfig.Finishers) {
    private data class Charge(var gauge: Float, var count: Int, var touched: Long)
    private data class Active(val target: LivingEntity, val definition: FinisherDefinition, var tick: Int = 0)
    private class PlayerState {
        val charges = mutableMapOf<LivingEntity, Charge>()
        var active: Active? = null
        var prompt = -1
    }

    private val states = WeakHashMap<ServerPlayer, PlayerState>()
    private val logger = LoggerFactory.getLogger(NeoForgeFinishers::class.java)
    private val gson = Gson()
    private var definitions = emptyList<FinisherDefinition>()

    fun register() {
        NeoForge.EVENT_BUS.addListener<AddReloadListenerEvent> {
            it.addListener(object : SimplePreparableReloadListener<List<FinisherDefinition>>() {
                override fun prepare(manager: ResourceManager, profiler: ProfilerFiller): List<FinisherDefinition> =
                    manager.listResources("finishers") { it.path.endsWith(".json") }.toSortedMap().mapNotNull { (id, resource) ->
                        try {
                            resource.openAsReader().use { gson.fromJson(it, FinisherDefinition::class.java) }
                                ?.takeIf { def -> !def.id.isNullOrBlank() && !def.animation_id.isNullOrBlank()
                                        && def.total_duration_ticks > 0 }
                        } catch (error: Exception) {
                            logger.warn("Skipping invalid finisher {}", id, error)
                            null
                        }
                    }.distinctBy { def -> def.id }

                override fun apply(data: List<FinisherDefinition>, manager: ResourceManager, profiler: ProfilerFiller) {
                    definitions = data
                    logger.info("Loaded {} Riposte finisher definitions", data.size)
                }
            })
        }
        NeoForge.EVENT_BUS.addListener<PlayerTickEvent.Post> { event ->
            (event.entity as? ServerPlayer)?.let(::tick)
        }
    }

    fun isExecuting(player: ServerPlayer): Boolean = states[player]?.active != null

    fun blocksDamage(entity: LivingEntity, attacker: net.minecraft.world.entity.Entity?): Boolean {
        if (entity is ServerPlayer && isExecuting(entity)) return true
        if (config.enemyDamageFinisher) return false
        return states.any { (player, state) -> state.active?.target === entity && attacker !== player }
    }

    fun credit(player: ServerPlayer, target: LivingEntity, kick: Boolean) {
        if (!config.enableFinishers || !target.isAlive || target === player ||
            !config.isFinisherAllowedFor(BuiltInRegistries.ENTITY_TYPE.getKey(target.type).toString())
        ) return
        val trigger = config.finisherFillOn
        if ((kick && trigger == RiposteConfig.FinisherTrigger.NORMAL_PARRY) ||
            (!kick && trigger == RiposteConfig.FinisherTrigger.KICK_COMBO)
        ) return

        val state = states.getOrPut(player, ::PlayerState)
        if (state.active != null) return
        val time = player.serverLevel().gameTime
        val charge = state.charges.getOrPut(target) { Charge(0f, 0, time) }
        val amount = if (kick) config.finisherFillOnKickCombo else config.finisherFillOnParry
        charge.gauge = (charge.gauge + amount).coerceIn(0f, 100f)
        charge.count++
        charge.touched = time
    }

    fun execute(player: ServerPlayer, entityId: Int) {
        if (!config.enableFinishers) return
        val state = states[player] ?: return
        if (state.active != null) return
        val target = player.serverLevel().getEntity(entityId) as? LivingEntity ?: return
        val charge = state.charges[target] ?: return
        if (!ready(player, target, charge)) return
        val definition = definitions.filter { matches(it, player, target) }.randomOrNull() ?: return
        val animation = definition.animation_id ?: return

        state.charges.remove(target)
        state.active = Active(target, definition)
        updatePrompt(player, state, -1)
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
            player, ParryAnimation(player.id, animation, FinisherCameraTrack.from(definition), target.id)
        )
    }

    private fun tick(player: ServerPlayer) {
        val state = states[player] ?: return
        val time = player.serverLevel().gameTime
        state.charges.entries.removeIf { (target, charge) ->
            !config.enableFinishers || !target.isAlive || target.level() !== player.level() ||
                (time - charge.touched) * 50L > config.finisherTimeoutMs.coerceAtLeast(0)
        }

        if (time % 20L == 0L && config.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
            for (charge in state.charges.values) {
                charge.gauge = (charge.gauge - config.finisherGaugeConsumptionPerSecond).coerceIn(0f, 100f)
            }
        }

        val active = state.active
        if (active != null) {
            val target = active.target
            if (!config.enableFinishers || !player.isAlive || !target.isAlive || target.level() !== player.level() ||
                player.distanceToSqr(target) > 36.0 || active.tick >= active.definition.total_duration_ticks
            ) {
                state.active = null
                PacketDistributor.sendToPlayer(player, ParryAnimation(player.id, "finisher_stop"))
            } else {
                active.tick++
                player.setDeltaMovement(0.0, player.deltaMovement.y, 0.0)
                for (event in active.definition.timeline.orEmpty()) {
                    if (event.tick == active.tick) applyEvent(player, target, event)
                }
            }
            return
        }

        val candidate = state.charges.entries.asSequence()
            .filter { (target, charge) -> ready(player, target, charge) && definitions.any { matches(it, player, target) } }
            .minByOrNull { (target, _) -> player.distanceToSqr(target) }
        updatePrompt(player, state, candidate?.key?.id ?: -1)
    }

    private fun updatePrompt(player: ServerPlayer, state: PlayerState, id: Int) {
        if (state.prompt == id) return
        state.prompt = id
        PacketDistributor.sendToPlayer(player, FinisherPrompt(id))
    }

    private fun ready(player: ServerPlayer, target: LivingEntity, charge: Charge): Boolean {
        val charged = when (config.finisherMode) {
            RiposteConfig.FinisherMode.GAUGE_METER -> charge.gauge >= 100f
            RiposteConfig.FinisherMode.PARRY_COUNT -> charge.count >= config.finisherParryCountMax
        }
        if (!charged || !player.isAlive || player.isSpectator || target === player || !target.isAlive ||
            target.isSpectator || player.distanceToSqr(target) > 36.0 || target.maxHealth <= 0f ||
            !config.isHealthEligible(target.health / target.maxHealth * 100f) ||
            !config.isFinisherAllowedFor(BuiltInRegistries.ENTITY_TYPE.getKey(target.type).toString())
        ) return false
        val direction = target.boundingBox.center.subtract(player.eyePosition).normalize()
        return player.lookAngle.dot(direction) >= 0.35 && player.hasLineOfSight(target)
    }

    private fun matches(definition: FinisherDefinition, player: ServerPlayer, target: LivingEntity): Boolean {
        val width = target.bbWidth
        val height = target.bbHeight
        val size = when {
            height < 0.9f || (width > 1.2f && height < 1.2f) -> "SMALL"
            height > 2.3f || width > 1.4f -> "LARGE"
            else -> "MEDIUM"
        }
        val weapon = if (hasRiposteWeapon(player)) "WEAPON" else "FIST"
        val requirement = definition.weapon_requirement
        return (definition.target_size.equals(size, true) || definition.target_size.equals("ALL", true))
            && (!definition.requires_grounded || target.onGround())
            && (requirement == null || requirement.equals("ANY", true) || requirement.equals(weapon, true))
    }

    private fun applyEvent(player: ServerPlayer, target: LivingEntity, event: FinisherDefinition.TimelineEvent) {
        val level = player.serverLevel()
        when (event.action) {
            "damage" -> {
                val damage = when (event.value) {
                    "half_current" -> maxOf(1f, target.health / 2f)
                    "lethal" -> Float.MAX_VALUE
                    else -> event.amount.coerceAtLeast(0f)
                }
                target.hurt(player.damageSources().playerAttack(player), damage)
                if (event.value == "lethal" && !target.isAlive && config.finisherRewardEnabled) {
                    player.heal(player.maxHealth * config.finisherHealthReturnPercent / 100f)
                    val food = (20f * config.finisherFoodReturnPercent / 100f).coerceAtLeast(0f)
                    player.foodData.eat(food.toInt(), 0f)
                }
            }
            "entity_pitch" -> target.xRot = event.amount
            "sound" -> {
                val sound = event.values?.randomOrNull() ?: event.value ?: return
                val id = ResourceLocation.tryParse(sound) ?: return
                BuiltInRegistries.SOUND_EVENT.getOptional(id).ifPresent {
                    val pitch = 1f + (level.random.nextFloat() - 0.5f) * 0.4f
                    level.playSound(null, target.x, target.y, target.z, it, SoundSource.PLAYERS, 1f, pitch)
                }
            }
            "blood" -> level.sendParticles(
                BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                target.x + event.x_offset, target.y + target.bbHeight * 0.5 + event.y_offset, target.z + event.z_offset,
                (if (event.count == 0) 25 else event.count).coerceIn(0, 256), 0.2, 0.2, 0.2, 0.15,
            )
            "flash" -> PacketDistributor.sendToPlayer(player, ParryAnimation(player.id, "finisher_flash"))
        }
    }
}

internal data class ExecuteFinisher(val entityId: Int) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<ExecuteFinisher> = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<ExecuteFinisher>(ResourceLocation.fromNamespaceAndPath("riposte", "execute_finisher"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, ExecuteFinisher> =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, ExecuteFinisher::entityId, ::ExecuteFinisher)
    }
}

internal data class FinisherPrompt(val entityId: Int) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<FinisherPrompt> = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<FinisherPrompt>(ResourceLocation.fromNamespaceAndPath("riposte", "finisher_prompt"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, FinisherPrompt> =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, FinisherPrompt::entityId, ::FinisherPrompt)
    }
}
