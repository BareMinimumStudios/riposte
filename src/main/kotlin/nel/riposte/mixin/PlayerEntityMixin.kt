package nel.riposte.mixin

import java.util.HashMap
import java.util.HashSet
import nel.riposte.FinisherData
import nel.riposte.FinisherDefinition
import nel.riposte.FinisherCameraTrack
import nel.riposte.FinisherLoader
import nel.riposte.ParryData
import nel.riposte.Riposte
import nel.riposte.config.RiposteConfig
import nel.riposte.item.AccessoryLookup
import nel.riposte.network.RipostePayloads
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.block.Blocks
import net.minecraft.entity.Entity
import net.minecraft.entity.LivingEntity
import net.minecraft.entity.attribute.EntityAttributeModifier
import net.minecraft.entity.attribute.EntityAttributes
import net.minecraft.entity.effect.StatusEffectInstance
import net.minecraft.entity.effect.StatusEffects
import net.minecraft.entity.mob.AbstractSkeletonEntity
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.entity.projectile.ExplosiveProjectileEntity
import net.minecraft.entity.projectile.PersistentProjectileEntity
import net.minecraft.entity.projectile.ProjectileEntity
import net.minecraft.item.MiningToolItem
import net.minecraft.item.SwordItem
import net.minecraft.item.TridentItem
import net.minecraft.particle.BlockStateParticleEffect
import net.minecraft.particle.ParticleTypes
import net.minecraft.particle.SimpleParticleType
import net.minecraft.registry.Registries
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.util.Identifier
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Unique
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(PlayerEntity::class)
abstract class PlayerEntityMixin : ParryData, FinisherData {
    @Unique private var riposteParryTimestamp = 0L
    @Unique private var riposteParryCooldownCreditMs = 0L
    @Unique private var riposteSuccessfulParryTimestamp = 0L
    @Unique private var riposteSuccessfulComboTimestamp = 0L
    @Unique private var riposteLastParriedEntityId = -1
    @Unique private var riposteLeatherSockTicks = 0
    @Unique private var riposteShulkerAttackSpeedTicks = 0
    @Unique private val riposteLeatherSpeedId = Identifier.of(Riposte.MOD_ID, "leather_sock_speed")
    @Unique private val riposteShulkerSpeedId = Identifier.of(Riposte.MOD_ID, "shulker_attack_speed")
    @Unique private var riposteExecutingFinisher = false
    @Unique private var riposteFinisherTargetId = -1
    @Unique private var riposteFinisherTick = 0
    @Unique private var riposteActiveFinisherId: String? = ""
    @Unique private var ripostePostFinisherInvuln = 0
    @Unique private val riposteGauges = HashMap<Int, Float>()
    @Unique private val riposteCounts = HashMap<Int, Int>()
    @Unique private val riposteGaugeReady = HashMap<Int, Long>()
    @Unique private val riposteParryReady = HashMap<Int, Long>()
    @Unique private val riposteDeflectedProjectiles = HashSet<Int>()

    override var parryTimestamp: Long
        get() = riposteParryTimestamp
        set(value) {
            riposteParryTimestamp = value
            parryCooldownCreditMs = 0L
        }
    override var parryCooldownCreditMs: Long
        get() = riposteParryCooldownCreditMs
        set(value) { riposteParryCooldownCreditMs = value }
    override var successfulParryTimestamp: Long
        get() = riposteSuccessfulParryTimestamp
        set(value) { riposteSuccessfulParryTimestamp = value }
    override var successfulComboTimestamp: Long
        get() = riposteSuccessfulComboTimestamp
        set(value) { riposteSuccessfulComboTimestamp = value }
    override var lastParriedEntityId: Int
        get() = riposteLastParriedEntityId
        set(value) { riposteLastParriedEntityId = value }
    override var leatherSockTicks: Int
        get() = riposteLeatherSockTicks
        set(value) { riposteLeatherSockTicks = value }

    override val isExecutingFinisher: Boolean get() = riposteExecutingFinisher
    override val finisherTargetId: Int get() = riposteFinisherTargetId
    override val finisherTick: Int get() = riposteFinisherTick
    override var activeFinisherId: String?
        get() = riposteActiveFinisherId
        set(value) { riposteActiveFinisherId = value }
    override var postFinisherInvuln: Int
        get() = ripostePostFinisherInvuln
        set(value) { ripostePostFinisherInvuln = value }

    override fun markProjectileDeflected(projectileId: Int) {
        riposteDeflectedProjectiles.add(projectileId)
    }
    override fun isProjectileDeflected(projectileId: Int) = projectileId in riposteDeflectedProjectiles
    override fun getFinisherGauge(targetId: Int) = riposteGauges[targetId] ?: 0f
    override fun getParryCount(targetId: Int) = riposteCounts[targetId] ?: 0
    override fun getGaugeReadyTimestamp(targetId: Int) = riposteGaugeReady[targetId] ?: 0L
    override fun getParryReadyTimestamp(targetId: Int) = riposteParryReady[targetId] ?: 0L

    override fun setGaugeReadyTimestamp(targetId: Int, time: Long) {
        riposteGaugeReady[targetId] = time
    }

    override fun setParryReadyTimestamp(targetId: Int, time: Long) {
        riposteParryReady[targetId] = time
    }

    override fun clearParryCount(targetId: Int) {
        riposteCounts.remove(targetId)
        riposteParryReady.remove(targetId)
    }

    override fun addFinisherGauge(targetId: Int, amount: Float) =
        setFinisherGauge(targetId, minOf(300f, getFinisherGauge(targetId) + amount))

    override fun consumeFinisherGauge(targetId: Int, amount: Float) =
        setFinisherGauge(targetId, maxOf(0f, getFinisherGauge(targetId) - amount))

    override fun setFinisherGauge(targetId: Int, amount: Float) {
        riposteGauges[targetId] = amount
        if (amount < 100f) riposteGaugeReady.remove(targetId)
    }

    override fun addParryCount(targetId: Int) = setParryCount(targetId, getParryCount(targetId) + 1)

    override fun setParryCount(targetId: Int, amount: Int) {
        riposteCounts[targetId] = amount
        if (amount < Riposte.CONFIG.addons.finishers.finisherParryCountMax) riposteParryReady.remove(targetId)
    }

    @Unique private var riposteFinisherCameraTrack: FinisherCameraTrack? = null
    override val finisherCameraTrack: FinisherCameraTrack? get() = riposteFinisherCameraTrack

    override fun startFinisher(targetId: Int, finisherId: String?, cameraTrack: FinisherCameraTrack?) {
        val player = this as Any as PlayerEntity
        val definition = if (!player.world.isClient) FinisherLoader.getFinisherById(finisherId) ?: return else null
        riposteFinisherCameraTrack = cameraTrack
        riposteExecutingFinisher = true
        riposteFinisherTargetId = targetId
        riposteFinisherTick = 0
        activeFinisherId = finisherId
        if (definition != null && finisherId != null) {
            val packet = RipostePayloads.StartFinisherAnimPayload(
                player.uuid, targetId, finisherId, requireNotNull(definition.animation_id), FinisherCameraTrack.from(definition),
            )
            for (tracker in PlayerLookup.tracking(player)) {
                if (ServerPlayNetworking.canSend(tracker, packet.id)) ServerPlayNetworking.send(tracker, packet)
            }
            if (player is ServerPlayerEntity && ServerPlayNetworking.canSend(player, packet.id)) {
                ServerPlayNetworking.send(player, packet)
            }
        }
    }

    override fun cancelFinisher() {
        if (isExecutingFinisher) postFinisherInvuln = 8
        riposteExecutingFinisher = false
        riposteFinisherTick = 0
        activeFinisherId = ""
        riposteFinisherCameraTrack = null
    }

    @Inject(method = ["tick"], at = [At("HEAD")])
    private fun riposteTickInvulnerability(ci: CallbackInfo) {
        if (postFinisherInvuln > 0) postFinisherInvuln--
    }

    @Inject(method = ["tickMovement"], at = [At("HEAD")])
    private fun riposteLockMovement(ci: CallbackInfo) {
        if (!isExecutingFinisher) return
        val player = this as Any as PlayerEntity
        player.forwardSpeed = 0f
        player.sidewaysSpeed = 0f
        player.upwardSpeed = 0f
        player.setJumping(false)
        player.isSprinting = false
    }

    @Inject(method = ["tick"], at = [At("TAIL")])
    private fun riposteProcessFinisher(ci: CallbackInfo) {
        val player = this as Any as PlayerEntity
        val config = Riposte.CONFIG.addons.finishers
        if (player is ServerPlayerEntity && config.enableFinishers && player.age % 20 == 0) {
            riposteTickCharges(player, config, System.currentTimeMillis())
        }
        if (!isExecutingFinisher) return
        riposteFinisherTick++
        val definition = if (player.world.isClient) null else FinisherLoader.getFinisherById(activeFinisherId)
        val duration = definition?.total_duration_ticks ?: finisherCameraTrack?.duration
        if (duration == null) {
            cancelFinisher()
            return
        }

        val target = player.world.getEntityById(finisherTargetId) as? LivingEntity
        if (target != null && !target.isRemoved) {
            val difference = target.pos.subtract(player.pos).multiply(1.0, 0.0, 1.0)
            val direction = if (difference.lengthSquared() < 0.01) {
                player.rotationVector.multiply(1.0, 0.0, 1.0).normalize()
            } else difference.normalize()
            val distance = target.width / 2.0 + 0.5
            if (difference.length() > distance) {
                val x = target.x - direction.x * distance - player.x
                val z = target.z - direction.z * distance - player.z
                player.setVelocity(x * 0.4, player.velocity.y, z * 0.4)
            } else {
                player.setVelocity(0.0, player.velocity.y, 0.0)
            }

            if (!player.world.isClient) {
                val yaw = Math.toDegrees(kotlin.math.atan2(player.z - target.z, player.x - target.x)).toFloat() - 90f
                target.yaw = yaw
                target.headYaw = yaw
                target.bodyYaw = yaw
                target.addStatusEffect(StatusEffectInstance(StatusEffects.SLOWNESS, 10, 255, false, false, false))
                target.addStatusEffect(StatusEffectInstance(StatusEffects.WEAKNESS, 10, 255, false, false, false))
                for (event in definition?.timeline.orEmpty()) {
                    if (event.tick == finisherTick) riposteApplyTimeline(player, target, event, config)
                }
            }
        } else if (!player.world.isClient) {
            cancelFinisher()
        }

        if (finisherTick >= duration) cancelFinisher()
    }

    @Unique
    private fun riposteTickCharges(player: ServerPlayerEntity, config: RiposteConfig.Finishers, now: Long) {
        val gaugeMode = config.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER
        val ids = if (gaugeMode) riposteGauges.keys else riposteCounts.keys
        val ready = if (gaugeMode) riposteGaugeReady else riposteParryReady
        val iterator = ids.iterator()
        while (iterator.hasNext()) {
            val id = iterator.next()
            val target = player.world.getEntityById(id) as? LivingEntity
            if (target == null || target.isRemoved) {
                iterator.remove()
                ready.remove(id)
                ServerPlayNetworking.send(player, RipostePayloads.SyncFinisherGaugePayload(id, 0f, 0))
                continue
            }

            val gauge = getFinisherGauge(id)
            val charged = if (gaugeMode) gauge >= 100f else getParryCount(id) >= config.finisherParryCountMax
            val healthPercent = if (target.maxHealth > 0f) target.health / target.maxHealth * 100f else 0f
            if (charged && config.isHealthEligible(healthPercent)) {
                val since = ready[id] ?: 0L
                if (since <= 0L) {
                    ready[id] = now
                } else if (now - since > config.finisherTimeoutMs) {
                    iterator.remove()
                    ready.remove(id)
                    ServerPlayNetworking.send(player, RipostePayloads.SyncFinisherGaugePayload(id, 0f, 0))
                }
            } else {
                ready.remove(id)
                if (gaugeMode && !charged && gauge > 0f) {
                    val decayed = maxOf(0f, gauge - config.finisherGaugeConsumptionPerSecond)
                    riposteGauges[id] = decayed
                    ServerPlayNetworking.send(player, RipostePayloads.SyncFinisherGaugePayload(id, decayed, getParryCount(id)))
                }
            }
        }
    }

    @Unique
    private fun riposteApplyTimeline(
        player: PlayerEntity, target: LivingEntity, event: FinisherDefinition.TimelineEvent, config: RiposteConfig.Finishers,
    ) {
        val world = player.world
        when (event.action) {
            "flash" -> if (player is ServerPlayerEntity && ServerPlayNetworking.canSend(player, RipostePayloads.FinisherFlashPayload.ID)) {
                ServerPlayNetworking.send(player, RipostePayloads.FinisherFlashPayload())
            }
            "sound" -> {
                val values = event.values
                val soundId = if (!values.isNullOrEmpty()) values[world.random.nextInt(values.size)] else event.value
                val id = soundId?.let(Identifier::of) ?: return
                val sound = Registries.SOUND_EVENT.get(id) ?: return
                val pitch = 1f + (world.random.nextFloat() - 0.5f) * 0.4f
                world.playSound(null, target.x, target.y, target.z, sound, SoundCategory.PLAYERS, 1f, pitch)
            }
            "damage" -> {
                val damage = when (event.value) {
                    "lethal" -> Float.MAX_VALUE
                    "half_current" -> maxOf(1f, target.health * 0.5f)
                    else -> event.amount
                }
                target.damage(player.damageSources.playerAttack(player), damage)
                if (event.value == "lethal") {
                    target.health = 0f
                    if (config.finisherRewardEnabled) {
                        player.heal(player.maxHealth * config.finisherHealthReturnPercent / 100f)
                        val food = 20f * (config.finisherFoodReturnPercent / 100f)
                        val hunger = player.hungerManager
                        if (hunger.foodLevel < 20) hunger.foodLevel = minOf(20, hunger.foodLevel + Math.round(food))
                        else hunger.saturationLevel = minOf(20f, hunger.saturationLevel + food)
                    }
                }
            }
            "entity_pitch" -> {
                target.pitch = event.amount
                target.headYaw = target.yaw
            }
            "blood", "particle" -> {
                if (world !is ServerWorld) return
                val blood = event.action == "blood"
                val particle = if (blood) BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultState)
                else event.value?.let { Registries.PARTICLE_TYPE.get(Identifier.of(it)) as? SimpleParticleType } ?: return
                val count = if (event.count != 0) event.count else if (blood) 25 else 10
                world.spawnParticles(particle, target.x + event.x_offset, target.y + target.height * 0.5 + event.y_offset,
                    target.z + event.z_offset, count, 0.2, 0.2, 0.2, 0.15)
            }
        }
    }

    @Inject(method = ["tick"], at = [At("HEAD")])
    private fun riposteTickAttributes(ci: CallbackInfo) {
        val player = this as Any as PlayerEntity
        if (player.world.isClient) return
        val config = Riposte.CONFIG.accessories
        val speed = player.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED)
        if (speed != null) {
            if (leatherSockTicks > 0) {
                leatherSockTicks--
                if (speed.getModifier(riposteLeatherSpeedId) == null) speed.addTemporaryModifier(EntityAttributeModifier(
                    riposteLeatherSpeedId, config.leatherSocks.speedMultiplier, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,
                ))
            } else speed.removeModifier(riposteLeatherSpeedId)
        }
        val attackSpeed = player.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_SPEED)
        if (attackSpeed != null) {
            if (riposteShulkerAttackSpeedTicks > 0) {
                riposteShulkerAttackSpeedTicks--
                if (attackSpeed.getModifier(riposteShulkerSpeedId) == null) attackSpeed.addTemporaryModifier(EntityAttributeModifier(
                    riposteShulkerSpeedId, config.shulkerHeadPlate.attackSpeedBoost, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,
                ))
            } else attackSpeed.removeModifier(riposteShulkerSpeedId)
        }
    }

    @Inject(method = ["setFireTicks"], at = [At("HEAD")], cancellable = true)
    private fun riposteBlockFire(ticks: Int, ci: CallbackInfo) {
        val player = this as Any as PlayerEntity
        if (ticks > player.fireTicks && isParryActive(getCalculatedWindow(Riposte.CONFIG.parryWindowMs))) ci.cancel()
    }

    @Inject(method = ["attack"], at = [At("HEAD")], cancellable = true)
    private fun riposteBlockAttack(target: Entity, ci: CallbackInfo) {
        if (isExecutingFinisher) ci.cancel()
    }

    @Inject(method = ["tick"], at = [At("HEAD")])
    private fun riposteAirParry(ci: CallbackInfo) {
        val config = Riposte.CONFIG
        val player = this as Any as PlayerEntity
        val world = player.world
        if (!config.deflectProjectiles || world.isClient || !canParryProjectiles()) return
        if (!isParryActive(getCalculatedWindow(config.parryWindowMs)) ||
            (!config.allowMultiParry && successfulParryTimestamp >= parryTimestamp)
        ) return

        for (projectile in world.getEntitiesByClass(ProjectileEntity::class.java, player.boundingBox.expand(1.5)) { it.owner !== player }) {
            val look = player.rotationVector
            val speed = maxOf(projectile.velocity.length(), 1.5)
            val owner = projectile.owner
            if (owner is AbstractSkeletonEntity) projectile.addCommandTag("riposte_from_skeleton")
            projectile.owner = player
            projectile.setPosition(player.x + look.x * 0.5, player.eyeY + look.y * 0.5, player.z + look.z * 0.5)
            if (projectile is PersistentProjectileEntity) {
                (projectile as PersistentProjectileEntityAccessor).setInGround(false)
                projectile.setVelocity(look.x, look.y, look.z, 3f, 0f)
            } else projectile.setVelocity(look.x, look.y, look.z, speed.toFloat() * 1.5f, 0f)
            if (projectile is ExplosiveProjectileEntity) {
                projectile.setVelocity(look.x * speed * 1.5, look.y * speed * 1.5, look.z * speed * 1.5)
            }
            projectile.velocityModified = true

            val item = player.mainHandStack.item
            val weapon = item is SwordItem || item is MiningToolItem || item is TridentItem
            val sound = if (weapon) Riposte.WEAPON_PARRY_SOUND else Riposte.NORMAL_PARRY_SOUND
            world.playSound(null, player.blockPos, sound, SoundCategory.PLAYERS, 1f, 1f + (world.random.nextFloat() - 0.5f) * 0.6f)

            val finishers = config.addons.finishers
            if (finishers.enableFinishers && finishers.finisherFillOn != RiposteConfig.FinisherTrigger.KICK_COMBO) {
                if (finishers.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
                    addFinisherGauge(owner?.id ?: -1, finishers.finisherFillOnParry)
                } else if (owner != null) addParryCount(owner.id)
            }
            val packet = RipostePayloads.ParryVfxPayload(
                player.x + look.x * 1.2, player.eyeY + look.y * 1.2 - 0.2, player.z + look.z * 1.2, player.yaw, weapon, speed > 2.0,
            )
            for (tracker in PlayerLookup.tracking(player)) {
                if (ServerPlayNetworking.canSend(tracker, packet.id)) ServerPlayNetworking.send(tracker, packet)
            }
            if (player is ServerPlayerEntity && ServerPlayNetworking.canSend(player, packet.id)) {
                ServerPlayNetworking.send(player, packet)
            }

            successfulParryTimestamp = System.currentTimeMillis()
            lastParriedEntityId = projectile.id
            if (config.enableSuccessParryRecharge) refundParryCooldown(config.globalParryCooldownRecharge.toFloat())
            if (AccessoryLookup.find(player)?.isEquipped(Riposte.HONORABLE_CAPE) == true) {
                refundParryCooldown(config.accessories.honorableCape.cooldownCharge.toFloat())
            }
            if (player is ServerPlayerEntity) {
                ServerPlayNetworking.send(player, RipostePayloads.ParrySuccessPayload(false, owner?.id ?: -1,
                    if (owner == null) 0f else getFinisherGauge(owner.id)))
            }
        }
    }

    @Inject(method = ["attack"], at = [At("TAIL")])
    private fun riposteKick(target: Entity, ci: CallbackInfo) {
        val config = Riposte.CONFIG
        if (!config.kickCombo || target !is LivingEntity || target.id != lastParriedEntityId ||
            System.currentTimeMillis() - successfulParryTimestamp > config.kickComboWindowMs
        ) return

        val player = this as Any as PlayerEntity
        val finishers = config.addons.finishers
        if (!player.world.isClient && finishers.enableFinishers &&
            finishers.finisherFillOn != RiposteConfig.FinisherTrigger.NORMAL_PARRY
        ) {
            if (finishers.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
                addFinisherGauge(target.id, finishers.finisherFillOnKickCombo)
            } else addParryCount(target.id)
            if (player is ServerPlayerEntity) ServerPlayNetworking.send(player, RipostePayloads.SyncFinisherGaugePayload(
                target.id, getFinisherGauge(target.id), getParryCount(target.id),
            ))
        }
        val equipment = AccessoryLookup.find(player)
        var knockback = config.parryKnockback * config.kickComboKnockbackMultiplier
        if (equipment?.isEquipped(Riposte.IRON_GUARD) == true) knockback *= config.accessories.ironGuard.knockbackMultiplier
        if (equipment?.isEquipped(Riposte.SHULKER_HEAD_PLATE) == true) {
            riposteShulkerAttackSpeedTicks = config.accessories.shulkerHeadPlate.attackSpeedDurationTicks
        }
        applyParryKnockback(target, knockback, player.x - target.x, player.z - target.z)
        if (knockback > 0.0 && config.enforceKnockback) {
            val velocity = target.velocity
            target.setVelocity(velocity.x, maxOf(velocity.y, 0.3), velocity.z)
        }
        lastParriedEntityId = -1
        val world = player.world
        world.playSound(null, player.blockPos, Riposte.KICK_COMBO_SOUND, SoundCategory.PLAYERS, 1f,
            1f + (world.random.nextFloat() - 0.5f) * 0.4f)
        if (player is ServerPlayerEntity) ServerPlayNetworking.send(player, RipostePayloads.ComboSuccessPayload())
    }
}
