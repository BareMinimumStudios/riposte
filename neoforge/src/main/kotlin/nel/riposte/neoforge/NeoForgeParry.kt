package nel.riposte.neoforge

import nel.riposte.FinisherCameraTrack
import nel.riposte.ParryAnimations
import nel.riposte.FinisherCameraCue
import nel.riposte.combat.ParryTiming
import nel.riposte.config.RiposteConfig
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.TickTask
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.neoforged.neoforge.event.tick.EntityTickEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.minecraft.world.entity.projectile.AbstractArrow
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.item.DiggerItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.SwordItem
import net.minecraft.world.item.TridentItem
import net.neoforged.bus.api.IEventBus
import net.neoforged.bus.api.EventPriority
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import top.theillusivec4.curios.api.CuriosApi
import java.util.UUID
import java.util.WeakHashMap

internal class NeoForgeParry(private val config: RiposteConfig) {
    private val finishers = NeoForgeFinishers(config.addons.finishers)
    private class State {
        val timing = ParryTiming()
        var counterTarget = -1
        var counterUntil = 0L
        var leatherSpeedUntil = 0L
        var attackSpeedUntil = 0L
        var guardedAttacker: UUID? = null
        var guardedTick = -1L
    }

    private val states = WeakHashMap<ServerPlayer, State>()

    private val hitstopTicks = WeakHashMap<LivingEntity, Int>()
    private val leatherSpeedId = ResourceLocation.fromNamespaceAndPath("riposte", "leather_fall_speed")
    private val shulkerSpeedId = ResourceLocation.fromNamespaceAndPath("riposte", "shulker_attack_speed")

    fun register(bus: IEventBus) {
        finishers.register()
        NeoForge.EVENT_BUS.addListener<LivingIncomingDamageEvent>(EventPriority.HIGHEST) { event ->
            if (finishers.blocksDamage(event.entity, event.source.entity)) event.isCanceled = true
        }
        NeoForge.EVENT_BUS.addListener(::parryDamage)
        NeoForge.EVENT_BUS.addListener(::kickCombo)
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ::applyAccessoryDamage)
        NeoForge.EVENT_BUS.addListener<LivingKnockBackEvent> { event ->
            val player = event.entity as? ServerPlayer ?: return@addListener
            if (equipped(player, NeoForgeRiposte.copperGuard.get()) || equipped(player, NeoForgeRiposte.voidGuard.get())) {
                event.isCanceled = true
            }
        }
        NeoForge.EVENT_BUS.addListener<EntityTickEvent.Pre> { event ->
            val entity = event.entity as? LivingEntity ?: return@addListener
            val ticks = hitstopTicks[entity] ?: return@addListener
            if (ticks == 1) hitstopTicks.remove(entity) else hitstopTicks[entity] = ticks - 1
            event.isCanceled = true
        }
        NeoForge.EVENT_BUS.addListener<PlayerTickEvent.Post> { event ->
            val player = event.entity as? ServerPlayer ?: return@addListener
            val state = states[player] ?: return@addListener
            val tick = player.serverLevel().gameTime
            val speed = player.getAttribute(Attributes.MOVEMENT_SPEED)
            if (tick >= state.leatherSpeedUntil) speed?.removeModifier(leatherSpeedId)
            val attackSpeed = player.getAttribute(Attributes.ATTACK_SPEED)
            if (tick >= state.attackSpeedUntil) attackSpeed?.removeModifier(shulkerSpeedId)
        }
        bus.addListener<RegisterPayloadHandlersEvent> { event ->
            val registrar = event.registrar("6")
            registrar.playToServer(ParryRequest.TYPE, ParryRequest.CODEC) { _, context ->
                context.enqueueWork { (context.player() as? ServerPlayer)?.let(::begin) }
            }
            registrar.playToServer(ExecuteFinisher.TYPE, ExecuteFinisher.CODEC) { packet, context ->
                context.enqueueWork { (context.player() as? ServerPlayer)?.let { finishers.execute(it, packet.entityId) } }
            }
            registrar.playToClient(FinisherPrompt.TYPE, FinisherPrompt.CODEC) { packet, context ->
                context.enqueueWork { NeoForgeParryClient.setPrompt(packet) }
            }
            registrar.playToClient(ParryVisuals.TYPE, ParryVisuals.CODEC) { packet, context ->
                context.enqueueWork { NeoForgeParryClient.showParryParticles(packet) }
            }
            registrar.playToClient(ParryCooldown.TYPE, ParryCooldown.CODEC) { packet, context ->
                context.enqueueWork { NeoForgeParryClient.startCooldown(packet.duration, packet.elapsed) }
            }
            registrar.playToClient(ParryAnimation.TYPE, ParryAnimation.CODEC) { packet, context ->
                context.enqueueWork { NeoForgeParryClient.animate(packet) }
            }
        }
    }

    private fun begin(player: ServerPlayer) {
        if (finishers.isExecuting(player) || !player.isAlive || player.isSpectator || (!config.allowParryWhileUsingItem && player.isUsingItem)) return
        val state = states.getOrPut(player, ::State)
        val now = now()
        val cooldown = cooldown(player)
        if (!state.timing.canBegin(now, cooldown)) return

        state.timing.begin(now)
        state.counterTarget = -1
        PacketDistributor.sendToPlayer(player, ParryCooldown(cooldown))
        val armed = hasRiposteWeapon(player)
        animate(player, if (armed) "parry_weapon_ready" else "parry_fist_ready")
        playSound(player, (if (armed) NeoForgeRiposte.weaponReady else NeoForgeRiposte.fistReady).get(), volume = 0.25f)
    }

    private fun parryDamage(event: LivingIncomingDamageEvent) {
        val player = event.entity as? ServerPlayer ?: return
        val source = event.source
        val isFall = source.`is`(DamageTypes.FALL)
        val state = states[player] ?: if (isFall) states.getOrPut(player, ::State) else return
        val tick = player.serverLevel().gameTime
        val attacker = source.entity as? LivingEntity
        if (attacker != null && attacker.uuid == state.guardedAttacker &&
            tick - state.guardedTick in 0L..1L && !source.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY)
        ) {
            event.isCanceled = true
            return
        }
        val bloodring = equipped(player, NeoForgeRiposte.bloodlustfulRing.get())
        val window = config.parryWindowMs * if (bloodring) config.accessories.bloodlustfulRing.windowMultiplier else 1.0
        val time = now()

        val projectile = source.directEntity as? Projectile
        val isProjectile = source.`is`(DamageTypeTags.IS_PROJECTILE)
        val voidGuard = equipped(player, NeoForgeRiposte.voidGuard.get())
        val copperGuard = equipped(player, NeoForgeRiposte.copperGuard.get())
        val ironGuard = equipped(player, NeoForgeRiposte.ironGuard.get())
        val validDamage = when {
            voidGuard -> true
            isFall -> copperGuard || equipped(player, NeoForgeRiposte.leatherSock.get())
            isProjectile -> ironGuard || copperGuard
            else -> attacker != null && attacker === source.directEntity
        }
        if (!validDamage) return

        if (isFall && !state.timing.isOpen(time, window)) {
            val links = CuriosApi.getCuriosInventory(player)
                .map { it.findCurios(NeoForgeRiposte.neuralLink.get()).size }.orElse(0)
            if (links > 0 && state.timing.elapsedCooldown(time) >= cooldown(player) &&
                player.random.nextFloat() < config.accessories.neuralLink.autoParryChance * links
            ) {
                state.timing.begin(time)
            }
        }
        if (!state.timing.canParry(time, window, config.allowMultiParry)) return

        val lethal = event.amount >= player.health + player.absorptionAmount
        event.isCanceled = true
        state.timing.recordSuccess()
        if (attacker != null) {
            state.guardedAttacker = attacker.uuid
            state.guardedTick = tick
        }
        player.clearFire()
        if (isFall && equipped(player, NeoForgeRiposte.leatherSock.get())) {
            val settings = config.accessories.leatherSocks
            state.leatherSpeedUntil = tick + settings.speedDurationTicks
            player.getAttribute(Attributes.MOVEMENT_SPEED)?.addOrUpdateTransientModifier(
                AttributeModifier(leatherSpeedId, settings.speedMultiplier, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
            )
        }
        if (isProjectile && projectile != null && config.deflectProjectiles) {
            deflect(projectile, player)
        } else if (attacker != null && !isProjectile) {
            knockBack(attacker, player, config.parryKnockback * if (ironGuard) config.accessories.ironGuard.knockbackMultiplier else 1.0)
            if (config.hitstop) {
                val ticks = (config.hitstopMs / 50).coerceAtLeast(1)
                hitstopTicks[player] = ticks
                hitstopTicks[attacker] = ticks
            }
            finishers.credit(player, attacker, kick = false)
            if (config.kickCombo) {
                state.counterTarget = attacker.id
                state.counterUntil = time + config.kickComboWindowMs
            }
        }

        if (!isFall) {
            player.invulnerableTime = when {
                copperGuard -> config.accessories.copperGuard.invulnTimeTicks
                voidGuard -> config.accessories.voidGuard.invulnTimeTicks
                ironGuard -> config.accessories.ironGuard.invulnTimeTicks
                else -> 10
            }
        }

        val cooldown = cooldown(player)
        if (config.enableSuccessParryRecharge) {
            state.timing.refundCooldown((cooldown * config.globalParryCooldownRecharge).toLong())
        }
        if (equipped(player, NeoForgeRiposte.honorableCape.get())) {
            state.timing.refundCooldown((cooldown * config.accessories.honorableCape.cooldownCharge).toLong())
        }
        PacketDistributor.sendToPlayer(player, ParryCooldown(cooldown, state.timing.elapsedCooldown(time)))

        val armed = hasRiposteWeapon(player)
        val animation = if (isFall) ParryAnimations.FALL else ParryAnimations.groundVariant(armed)
        animate(player, animation)
        if (lethal) PacketDistributor.sendToPlayer(player, ParryAnimation(player.id, "lethal_outline"))
        val sound = when {
            isFall -> NeoForgeRiposte.parryRoll
            lethal -> NeoForgeRiposte.lethalParry
            armed -> NeoForgeRiposte.weaponParry
            else -> NeoForgeRiposte.normalParry
        }
        playSound(player, sound.get())
        player.serverLevel().sendParticles(ParticleTypes.FIREWORK, player.x, player.eyeY, player.z, 12, 0.25, 0.25, 0.25, 0.1)
    }

    private fun deflect(projectile: Projectile, player: ServerPlayer) {
        val look = player.lookAngle
        val position = player.eyePosition.add(look)
        val velocity = look.scale(projectile.deltaMovement.length().coerceAtLeast(1.5))
        projectile.owner = player
        projectile.setPos(position)
        projectile.deltaMovement = velocity
        projectile.hurtMarked = true
        if (projectile is AbstractArrow) {
            // Arrow collision can reverse velocity after the canceled damage call returns.
            val server = player.serverLevel().server
            server.tell(TickTask(server.tickCount) {
                if (!projectile.isRemoved && projectile.owner === player && projectile.deltaMovement.dot(velocity) <= 0.0) {
                    projectile.setPos(position)
                    projectile.deltaMovement = velocity
                    projectile.hurtMarked = true
                }
            })
        }
    }

    private fun applyAccessoryDamage(event: LivingIncomingDamageEvent) {
        val attacker = event.source.entity as? ServerPlayer
        val victim = event.entity
        var amount = event.amount
        if (attacker != null) {
            val accessories = config.accessories
            if (equipped(attacker, NeoForgeRiposte.honorableCape.get())) {
                amount *= accessories.honorableCape.damageDealtMultiplier.toFloat()
            }
            val state = states[attacker]
            if (state != null && state.counterTarget == victim.id && now() <= state.counterUntil &&
                equipped(attacker, NeoForgeRiposte.bloodlustfulRing.get())
            ) {
                amount *= accessories.bloodlustfulRing.kickDamageMultiplier.toFloat()
            }
        }
        if (victim is ServerPlayer && equipped(victim, NeoForgeRiposte.bloodlustfulRing.get())) {
            amount *= config.accessories.bloodlustfulRing.damageTakenMultiplier.toFloat()
        }
        event.amount = amount
    }

    private fun kickCombo(event: LivingDamageEvent.Post) {
        if (!config.kickCombo || event.newDamage <= 0f) return
        val player = event.source.entity as? ServerPlayer ?: return
        if (event.source.directEntity !== player) return
        val state = states[player] ?: return
        val target = event.entity
        if (state.counterTarget != target.id || now() > state.counterUntil) return

        state.counterTarget = -1
        if (equipped(player, NeoForgeRiposte.shulkerHeadPlate.get())) {
            val settings = config.accessories.shulkerHeadPlate
            state.attackSpeedUntil = player.serverLevel().gameTime + settings.attackSpeedDurationTicks
            player.getAttribute(Attributes.ATTACK_SPEED)?.addOrUpdateTransientModifier(
                AttributeModifier(shulkerSpeedId, settings.attackSpeedBoost, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
            )
        }
        finishers.credit(player, target, kick = true)
        knockBack(target, player, config.parryKnockback * config.kickComboKnockbackMultiplier)
        animate(player, if (hasRiposteWeapon(player)) "weapon_kick_hit" else "kick_hit")
        playSound(player, NeoForgeRiposte.kickCombo.get(), pitchSpread = 0.4f)
    }

    private fun playSound(player: ServerPlayer, sound: SoundEvent, volume: Float = 1f, pitchSpread: Float = 0.6f) {
        val level = player.serverLevel()
        val pitch = 1f + (level.random.nextFloat() - 0.5f) * pitchSpread
        level.playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch)
    }

    private fun knockBack(target: LivingEntity, player: ServerPlayer, strength: Double) {
        if (strength <= 0.0) return
        val x = player.x - target.x
        val z = player.z - target.z
        if (!config.enforceKnockback) {
            target.knockback(strength, x, z)
            return
        }
        val direction = net.minecraft.world.phys.Vec3(x, 0.0, z).normalize().scale(strength)
        val current = target.deltaMovement
        val vertical = if (target.onGround()) minOf(0.4, current.y / 2.0 + strength) else current.y
        target.setDeltaMovement(current.x / 2.0 - direction.x, vertical, current.z / 2.0 - direction.z)
        target.hurtMarked = true
    }

    private fun cooldown(player: ServerPlayer): Long {
        val accessories = config.accessories
        var rate = 1.0
        if (equipped(player, NeoForgeRiposte.ironGuard.get())) rate += accessories.ironGuard.rechargeRate
        if (equipped(player, NeoForgeRiposte.voidGuard.get())) rate += accessories.voidGuard.rechargeRate
        if (equipped(player, NeoForgeRiposte.copperGuard.get())) rate += accessories.copperGuard.rechargeRate
        if (equipped(player, NeoForgeRiposte.neuralLink.get())) rate *= accessories.neuralLink.rechargeMultiplier
        return (config.parryCooldownMs / rate.coerceAtLeast(0.01)).toLong()
    }

    private fun equipped(player: ServerPlayer, item: Item): Boolean =
        CuriosApi.getCuriosInventory(player).map { it.findFirstCurio(item).isPresent }.orElse(false)

    private fun animate(player: ServerPlayer, key: String) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, ParryAnimation(player.id, key))
    }

    private fun now(): Long = System.nanoTime() / 1_000_000
}

internal fun hasRiposteWeapon(player: ServerPlayer): Boolean = player.mainHandItem.item.let {
    it is SwordItem || it is DiggerItem || it is TridentItem
}

internal object ParryRequest : CustomPacketPayload {
    val TYPE = CustomPacketPayload.Type<ParryRequest>(ResourceLocation.fromNamespaceAndPath("riposte", "parry_sync"))
    val CODEC: StreamCodec<RegistryFriendlyByteBuf, ParryRequest> = StreamCodec.unit(this)
    override fun type(): CustomPacketPayload.Type<ParryRequest> = TYPE
}

internal data class ParryAnimation(
    val entityId: Int,
    val key: String,
    val cameraTrack: FinisherCameraTrack? = null,
    val targetId: Int = -1,
) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<ParryAnimation> = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<ParryAnimation>(ResourceLocation.fromNamespaceAndPath("riposte", "parry_animation"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, ParryAnimation> = StreamCodec.of(
            { buffer, packet ->
                buffer.writeVarInt(packet.entityId)
                buffer.writeUtf(packet.key, 64)
                buffer.writeVarInt(packet.targetId)
                val track = packet.cameraTrack
                buffer.writeBoolean(track != null)
                if (track != null) {
                    buffer.writeVarInt(track.duration)
                    buffer.writeBoolean(track.trackHead)
                    buffer.writeVarInt(track.cues.size)
                    for (cue in track.cues) {
                        buffer.writeVarInt(cue.tick)
                        buffer.writeUtf(cue.action, 32)
                        buffer.writeFloat(cue.amount)
                        buffer.writeFloat(cue.x)
                        buffer.writeFloat(cue.y)
                        buffer.writeFloat(cue.z)
                    }
                }
            },
            { buffer ->
                val entityId = buffer.readVarInt()
                val key = buffer.readUtf(64)
                val targetId = buffer.readVarInt()
                val track = if (buffer.readBoolean()) {
                    val duration = buffer.readVarInt()
                    val trackHead = buffer.readBoolean()
                    val count = buffer.readVarInt()
                    require(duration > 0 && count in 0..FinisherCameraTrack.MAX_CUES)
                    val cues = List(count) {
                        FinisherCameraCue(buffer.readVarInt(), buffer.readUtf(32), buffer.readFloat(),
                            buffer.readFloat(), buffer.readFloat(), buffer.readFloat())
                    }
                    FinisherCameraTrack(duration, trackHead, cues)
                } else null
                ParryAnimation(entityId, key, track, targetId)
            },
        )
    }
}

internal data class ParryCooldown(val duration: Long, val elapsed: Long = 0L) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<ParryCooldown> = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<ParryCooldown>(ResourceLocation.fromNamespaceAndPath("riposte", "parry_cooldown"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, ParryCooldown> = StreamCodec.of(
            { buffer, packet ->
                buffer.writeVarLong(packet.duration)
                buffer.writeVarLong(packet.elapsed)
            },
            { buffer -> ParryCooldown(buffer.readVarLong(), buffer.readVarLong()) },
        )
    }
}

internal data class ParryVisuals(
    val position: net.minecraft.world.phys.Vec3,
    val fall: Boolean,
    val weapon: Boolean,
    val heavy: Boolean,
) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<ParryVisuals> = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<ParryVisuals>(ResourceLocation.fromNamespaceAndPath("riposte", "parry_visuals"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, ParryVisuals> = StreamCodec.of(
            { buffer, packet ->
                buffer.writeDouble(packet.position.x)
                buffer.writeDouble(packet.position.y)
                buffer.writeDouble(packet.position.z)
                buffer.writeBoolean(packet.fall)
                buffer.writeBoolean(packet.weapon)
                buffer.writeBoolean(packet.heavy)
            },
            { buffer -> ParryVisuals(net.minecraft.world.phys.Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()),
                buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean()) },
        )
    }
}
