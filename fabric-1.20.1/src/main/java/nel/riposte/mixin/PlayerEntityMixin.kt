package nel.riposte.mixin

import dev.emi.trinkets.api.TrinketsApi
import nel.riposte.FinisherData
import nel.riposte.FinisherLoader.Companion.getFinisherById
import nel.riposte.FinisherVisuals
import nel.riposte.FinisherVisuals.Companion.from
import nel.riposte.ParryData
import nel.riposte.Riposte
import nel.riposte.config.RiposteConfig
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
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
import net.minecraft.particle.DefaultParticleType
import net.minecraft.particle.ParticleTypes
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
import java.util.*
import java.util.function.Predicate
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min

@Mixin(PlayerEntity::class)
class PlayerEntityMixin : ParryData, FinisherData {
    @Unique
    private var parryTimestamp = 0L

    @Unique
    var successfulParryTimestamp: Long = 0L

    @Unique
    var successfulComboTimestamp: Long = 0L

    @Unique
    var lastParriedEntityId: Int = -1

    @Unique
    var leatherSockTicks: Int = 0

    @Unique
    private var `riposte$shulkerAttackSpeedTicks` = 0

    @Unique
    var isExecutingFinisher: Boolean = false
        private set

    @Unique
    var finisherTargetId: Int = -1
        private set

    @Unique
    var finisherTick: Int = 0
        private set

    @Unique
    var activeFinisherId: String? = ""

    @Unique
    var postFinisherInvuln: Int = 0

    @Unique
    private val `riposte$gaugeMeters`: MutableMap<Int?, Float?> = HashMap<Int?, Float?>()

    @Unique
    private val `riposte$parryCounts`: MutableMap<Int?, Int?> = HashMap<Int?, Int?>()

    @Unique
    private val `riposte$gaugeReadyTimestamps`: MutableMap<Int?, Long?> = HashMap<Int?, Long?>()

    @Unique
    private val `riposte$parryReadyTimestamps`: MutableMap<Int?, Long?> = HashMap<Int?, Long?>()

    @Unique
    private val `riposte$deflectedProjectiles`: MutableSet<Int?> = HashSet<Int?>()

    override fun getParryTimestamp(): Long {
        return this.parryTimestamp
    }

    @Unique
    var parryCooldownCreditMs: Long = 0

    override fun setParryTimestamp(timestamp: Long) {
        this.parryTimestamp = timestamp
        this.parryCooldownCreditMs = 0
    }

    override fun markProjectileDeflected(projectileId: Int) {
        this.`riposte$deflectedProjectiles`.add(projectileId)
    }

    override fun isProjectileDeflected(projectileId: Int): Boolean {
        return this.`riposte$deflectedProjectiles`.contains(projectileId)
    }

    override fun getFinisherGauge(targetId: Int): Float {
        return this.`riposte$gaugeMeters`.getOrDefault(targetId, 0f)!!
    }

    override fun getParryCount(targetId: Int): Int {
        return this.`riposte$parryCounts`.getOrDefault(targetId, 0)!!
    }

    override fun clearParryCount(targetId: Int) {
        this.`riposte$parryCounts`.remove(targetId)
        this.`riposte$parryReadyTimestamps`.remove(targetId)
    }

    override fun getGaugeReadyTimestamp(targetId: Int): Long {
        return this.`riposte$gaugeReadyTimestamps`.getOrDefault(targetId, 0L)!!
    }

    override fun setGaugeReadyTimestamp(targetId: Int, time: Long) {
        this.`riposte$gaugeReadyTimestamps`.put(targetId, time)
    }

    override fun getParryReadyTimestamp(targetId: Int): Long {
        return this.`riposte$parryReadyTimestamps`.getOrDefault(targetId, 0L)!!
    }

    override fun setParryReadyTimestamp(targetId: Int, time: Long) {
        this.`riposte$parryReadyTimestamps`.put(targetId, time)
    }

    override fun addFinisherGauge(targetId: Int, amount: Float) {
        val before = getFinisherGauge(targetId)
        val after = min(300f, before + amount)
        this.`riposte$gaugeMeters`.put(targetId, after)
    }

    override fun consumeFinisherGauge(targetId: Int, amount: Float) {
        val after = max(0f, getFinisherGauge(targetId) - amount)
        this.`riposte$gaugeMeters`.put(targetId, after)
        if (after < 100f) {
            this.`riposte$gaugeReadyTimestamps`.remove(targetId)
        }
    }

    override fun setFinisherGauge(targetId: Int, amount: Float) {
        this.`riposte$gaugeMeters`.put(targetId, amount)
        if (amount < 100f) {
            this.`riposte$gaugeReadyTimestamps`.remove(targetId)
        }
    }

    override fun addParryCount(targetId: Int) {
        val current = getParryCount(targetId)
        this.`riposte$parryCounts`.put(targetId, current + 1)
    }

    override fun setParryCount(targetId: Int, amount: Int) {
        this.`riposte$parryCounts`.put(targetId, amount)
        if (amount < Riposte.CONFIG.addons.finishers.finisherParryCountMax) {
            this.`riposte$parryReadyTimestamps`.remove(targetId)
        }
    }

    @Unique
    var finisherVisuals: FinisherVisuals? = null

    override fun startFinisher(targetId: Int, finisherId: String?) {
        val player = this as Any as PlayerEntity
        val definition = if (player.getWorld().isClient) null else getFinisherById(finisherId)
        if (!player.getWorld().isClient && definition == null) return

        this.isExecutingFinisher = true
        this.finisherTargetId = targetId
        this.finisherTick = 0
        this.activeFinisherId = finisherId

        if (definition != null) {
            val visuals = from(definition)
            for (viewer in `riposte$finisherViewers`(player)) {
                val buf = PacketByteBufs.create()
                buf.writeUuid(player.getUuid())
                buf.writeInt(targetId)
                buf.writeString(finisherId)
                visuals.write(buf)
                ServerPlayNetworking.send(viewer, Riposte.START_FINISHER_ANIM_PACKET, buf)
            }
        }
    }

    override fun cancelFinisher() {
        if (this.isExecutingFinisher) {
            this.postFinisherInvuln = 8
            val player = this as Any as PlayerEntity
            if (!player.getWorld().isClient) {
                for (viewer in `riposte$finisherViewers`(player)) {
                    val buf = PacketByteBufs.create()
                    buf.writeUuid(player.getUuid())
                    ServerPlayNetworking.send(viewer, Riposte.STOP_FINISHER_ANIM_PACKET, buf)
                }
            }
        }
        this.isExecutingFinisher = false
        this.finisherTick = 0
        this.activeFinisherId = ""
        this.finisherVisuals = null
    }

    @Unique
    private fun `riposte$finisherViewers`(player: PlayerEntity): MutableSet<ServerPlayerEntity> {
        val viewers = HashSet<ServerPlayerEntity>(PlayerLookup.tracking(player))
        if (player is ServerPlayerEntity) viewers.add(player)
        return viewers
    }

    @Inject(method = ["tick"], at = [At("HEAD")])
    private fun `riposte$tickPostFinisherInvuln`(ci: CallbackInfo?) {
        if (this.postFinisherInvuln > 0) {
            this.postFinisherInvuln--
        }
    }

    @Inject(method = ["tickMovement"], at = [At("HEAD")])
    private fun `riposte$lockPlayerDuringFinisher`(ci: CallbackInfo?) {
        val player = this as Any as PlayerEntity
        if (this.isExecutingFinisher) {
            player.forwardSpeed = 0.0f
            player.sidewaysSpeed = 0.0f
            player.upwardSpeed = 0.0f
            player.setJumping(false)
            player.setSprinting(false)
        }
    }

    @Inject(method = ["tick"], at = [At("TAIL")])
    private fun `riposte$processFinisherSequence`(ci: CallbackInfo?) {
        val player = this as Any as PlayerEntity
        val now = System.currentTimeMillis()

        if (Riposte.CONFIG.addons.finishers.enableFinishers && player.age % 20 == 0) {
            if (Riposte.CONFIG.addons.finishers.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
                this.`riposte$gaugeMeters`.keys.removeIf { id: Int? ->
                    val targetRaw = player.getWorld().getEntityById(id!!)
                    if (targetRaw !is LivingEntity || targetRaw.isRemoved()) {
                        this.`riposte$gaugeReadyTimestamps`.remove(id)
                        return@removeIf true
                    }

                    val current = this.`riposte$gaugeMeters`.getOrDefault(id, 0f)!!
                    if (current >= 100f) {
                        val healthPercent =
                            if (targetRaw.getMaxHealth() > 0) (targetRaw.getHealth() / targetRaw.getMaxHealth()) * 100f else 0f
                        val healthEligible = Riposte.CONFIG.addons.finishers.isHealthEligible(healthPercent)
                        val readyTime = this.getGaugeReadyTimestamp(id)

                        if (healthEligible) {
                            if (readyTime <= 0) {
                                this.setGaugeReadyTimestamp(id, now)
                            } else if (now - readyTime > Riposte.CONFIG.addons.finishers.finisherTimeoutMs) {
                                this.`riposte$gaugeReadyTimestamps`.remove(id)
                                return@removeIf true
                            }
                        } else if (readyTime > 0) {
                            this.`riposte$gaugeReadyTimestamps`.remove(id)
                        }
                    } else if (current > 0) {
                        this.`riposte$gaugeMeters`.put(
                            id,
                            max(0f, current - Riposte.CONFIG.addons.finishers.finisherGaugeConsumptionPerSecond)
                        )
                    }
                    false
                }
            } else {
                this.`riposte$parryCounts`.entries.removeIf { entry: MutableMap.MutableEntry<Int?, Int?>? ->
                    val targetId: Int = entry!!.key!!
                    val targetRaw = player.getWorld().getEntityById(targetId)
                    if (targetRaw !is LivingEntity || targetRaw.isRemoved()) {
                        this.`riposte$parryReadyTimestamps`.remove(targetId)
                        return@removeIf true
                    }

                    if (entry.value!! >= Riposte.CONFIG.addons.finishers.finisherParryCountMax) {
                        val healthPercent =
                            if (targetRaw.getMaxHealth() > 0) (targetRaw.getHealth() / targetRaw.getMaxHealth()) * 100f else 0f
                        val healthEligible = Riposte.CONFIG.addons.finishers.isHealthEligible(healthPercent)
                        val readyTime = this.getParryReadyTimestamp(targetId)

                        if (healthEligible) {
                            if (readyTime <= 0) {
                                this.setParryReadyTimestamp(targetId, now)
                                return@removeIf false
                            }
                            return@removeIf now - readyTime > Riposte.CONFIG.addons.finishers.finisherTimeoutMs
                        } else if (readyTime > 0) {
                            this.`riposte$parryReadyTimestamps`.remove(targetId)
                        }
                    }
                    false
                }
            }
        }

        if (this.isExecutingFinisher) {
            this.finisherTick++
            if (player.getWorld().isClient) {
                val visuals = this.finisherVisuals
                if (visuals == null || this.finisherTick >= visuals.camera.duration) this.cancelFinisher()
                return
            }

            val def = getFinisherById(this.activeFinisherId)
            if (def == null) {
                this.cancelFinisher()
                return
            }

            val targetRaw = player.getWorld().getEntityById(this.finisherTargetId)

            if (targetRaw is LivingEntity && !targetRaw.isRemoved()) {
                var diff = targetRaw.getPos().subtract(player.getPos()).multiply(1.0, 0.0, 1.0)
                if (diff.lengthSquared() < 0.01) diff = player.getRotationVector().multiply(1.0, 0.0, 1.0)
                val toTarget = diff.normalize()

                val requiredDistance = (targetRaw.getWidth() / 2.0) + 0.5
                val idealX = targetRaw.getX() - toTarget.x * requiredDistance
                val idealZ = targetRaw.getZ() - toTarget.z * requiredDistance

                val dx = idealX - player.getX()
                val dz = idealZ - player.getZ()

                if (diff.length() > requiredDistance) {
                    player.setVelocity(dx * 0.4, player.getVelocity().y, dz * 0.4)
                } else {
                    player.setVelocity(0.0, player.getVelocity().y, 0.0)
                }

                if (!player.getWorld().isClient) {
                    val rotDx = player.getX() - targetRaw.getX()
                    val rotDz = player.getZ() - targetRaw.getZ()
                    val targetYaw = Math.toDegrees(atan2(rotDz, rotDx)).toFloat() - 90.0f

                    targetRaw.setYaw(targetYaw)
                    targetRaw.setHeadYaw(targetYaw)
                    targetRaw.setBodyYaw(targetYaw)

                    targetRaw.addStatusEffect(
                        StatusEffectInstance(
                            StatusEffects.SLOWNESS,
                            10,
                            255,
                            false,
                            false,
                            false
                        )
                    )
                    targetRaw.addStatusEffect(
                        StatusEffectInstance(
                            StatusEffects.WEAKNESS,
                            10,
                            255,
                            false,
                            false,
                            false
                        )
                    )

                    if (def.timeline != null) {
                        for (event in def.timeline) {
                            if (event.tick == this.finisherTick) {
                                if ("sound" == event.action) {
                                    var targetSound: String? = null
                                    if (event.values != null && !event.values!!.isEmpty()) {
                                        targetSound =
                                            event.values!!.get(player.getWorld().random.nextInt(event.values!!.size))
                                    } else if (event.value != null) {
                                        targetSound = event.value
                                    }

                                    if (targetSound != null) {
                                        val sound = Registries.SOUND_EVENT.get(Identifier(targetSound))
                                        if (sound != null) {
                                            val randomPitch =
                                                1.0f + (player.getWorld().random.nextFloat() - 0.5f) * 0.4f
                                            player.getWorld().playSound(
                                                null,
                                                targetRaw.getX(),
                                                targetRaw.getY(),
                                                targetRaw.getZ(),
                                                sound,
                                                SoundCategory.PLAYERS,
                                                1.0f,
                                                randomPitch
                                            )
                                        }
                                    }
                                } else if ("damage" == event.action) {
                                    var dmg = 0f
                                    var isLethal = false

                                    if (event.value != null && event.value == "lethal") {
                                        dmg = Float.MAX_VALUE
                                        isLethal = true
                                    } else if (event.value != null && event.value == "half_current") {
                                        dmg = max(1.0f, targetRaw.getHealth() * 0.5f)
                                    } else {
                                        dmg = event.amount
                                    }

                                    targetRaw.damage(player.getDamageSources().playerAttack(player), dmg)

                                    if (isLethal) {
                                        targetRaw.setHealth(0f)

                                        if (Riposte.CONFIG.addons.finishers.finisherRewardEnabled) {
                                            val hpPercent =
                                                Riposte.CONFIG.addons.finishers.finisherHealthReturnPercent / 100.0f
                                            player.heal(player.getMaxHealth() * hpPercent)

                                            val foodPercent =
                                                Riposte.CONFIG.addons.finishers.finisherFoodReturnPercent / 100.0f
                                            val foodReward = Math.round(20.0f * foodPercent)
                                            val satReward = 20.0f * foodPercent

                                            val hunger = player.getHungerManager()
                                            if (hunger.getFoodLevel() < 20) {
                                                hunger.setFoodLevel(min(20, hunger.getFoodLevel() + foodReward))
                                            } else {
                                                hunger.setSaturationLevel(
                                                    min(
                                                        20.0f,
                                                        hunger.getSaturationLevel() + satReward
                                                    )
                                                )
                                            }
                                        }
                                    }
                                } else if ("entity_pitch" == event.action) {
                                    targetRaw.setPitch(event.amount)
                                    targetRaw.setHeadYaw(targetRaw.getYaw())
                                } else if ("blood" == event.action) {
                                    if (player.getWorld() is ServerWorld) {
                                        sw.spawnParticles<BlockStateParticleEffect?>(
                                            BlockStateParticleEffect(
                                                ParticleTypes.BLOCK,
                                                Blocks.REDSTONE_BLOCK.getDefaultState()
                                            ),
                                            targetRaw.getX() + event.x_offset,
                                            targetRaw.getY() + targetRaw.getHeight() * 0.5 + event.y_offset,
                                            targetRaw.getZ() + event.z_offset,
                                            if (event.count == 0) 25 else event.count,
                                            0.2, 0.2, 0.2, 0.15
                                        )
                                    }
                                } else if ("particle" == event.action && event.value != null) {
                                    val pType =
                                        Registries.PARTICLE_TYPE.get(Identifier(event.value)) as DefaultParticleType?
                                    if (pType != null && player.getWorld() is ServerWorld) {
                                        sw.spawnParticles<DefaultParticleType?>(
                                            pType,
                                            targetRaw.getX() + event.x_offset,
                                            targetRaw.getY() + targetRaw.getHeight() * 0.5 + event.y_offset,
                                            targetRaw.getZ() + event.z_offset,
                                            if (event.count == 0) 10 else event.count,
                                            0.2,
                                            0.2,
                                            0.2,
                                            0.15
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (!player.getWorld().isClient) this.cancelFinisher()
            }

            if (this.finisherTick >= def.total_duration_ticks) {
                this.cancelFinisher()
            }
        }
    }

    @Inject(method = ["tick"], at = [At("HEAD")])
    private fun `riposte$tickAccessoryAttributes`(ci: CallbackInfo?) {
        val player = this as Any as PlayerEntity
        if (!player.getWorld().isClient) {
            val speedAttr = player.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED)
            if (speedAttr != null) {
                if (this.leatherSockTicks > 0) {
                    this.leatherSockTicks--
                    if (speedAttr.getModifier(LEATHER_SOCK_SPEED_UUID) == null) {
                        speedAttr.addTemporaryModifier(
                            EntityAttributeModifier(
                                LEATHER_SOCK_SPEED_UUID,
                                "Leather Sock Speed",
                                Riposte.CONFIG.accessories.leatherSocks.speedMultiplier,
                                EntityAttributeModifier.Operation.MULTIPLY_TOTAL
                            )
                        )
                    }
                } else {
                    if (speedAttr.getModifier(LEATHER_SOCK_SPEED_UUID) != null) {
                        speedAttr.removeModifier(LEATHER_SOCK_SPEED_UUID)
                    }
                }
            }

            val attackSpeedAttr = player.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_SPEED)
            if (attackSpeedAttr != null) {
                if (this.`riposte$shulkerAttackSpeedTicks` > 0) {
                    this.`riposte$shulkerAttackSpeedTicks`--
                    if (attackSpeedAttr.getModifier(SHULKER_ATTACK_SPEED_UUID) == null) {
                        attackSpeedAttr.addTemporaryModifier(
                            EntityAttributeModifier(
                                SHULKER_ATTACK_SPEED_UUID,
                                "Shulker Attack Speed",
                                Riposte.CONFIG.accessories.shulkerHeadPlate.attackSpeedBoost,
                                EntityAttributeModifier.Operation.MULTIPLY_TOTAL
                            )
                        )
                    }
                } else {
                    if (attackSpeedAttr.getModifier(SHULKER_ATTACK_SPEED_UUID) != null) {
                        attackSpeedAttr.removeModifier(SHULKER_ATTACK_SPEED_UUID)
                    }
                }
            }
        }
    }

    @Inject(method = ["setFireTicks"], at = [At("HEAD")], cancellable = true)
    private fun `riposte$blockFireDuringParry`(ticks: Int, ci: CallbackInfo) {
        val player = this as Any as PlayerEntity
        val currentWindow = this.getCalculatedWindow(Riposte.CONFIG.parryWindowMs)

        if (ticks > player.getFireTicks() && this.isParryActive(currentWindow)) {
            ci.cancel()
        }
    }

    @Inject(method = ["attack"], at = [At("HEAD")], cancellable = true)
    private fun `riposte$blockAttackDuringFinisher`(target: Entity?, ci: CallbackInfo) {
        if (this.isExecutingFinisher) {
            ci.cancel()
        }
    }

    @Inject(method = ["tick"], at = [At("HEAD")])
    private fun `riposte$airParryProjectiles`(ci: CallbackInfo?) {
        if (!Riposte.CONFIG.deflectProjectiles) return

        val player = this as Any as PlayerEntity
        if (player.getWorld().isClient) return

        if (!this.canParryProjectiles()) return

        val currentWindow = this.getCalculatedWindow(Riposte.CONFIG.parryWindowMs)
        if (this.isParryActive(currentWindow)) {
            if (!Riposte.CONFIG.allowMultiParry && this.successfulParryTimestamp >= this.parryTimestamp) {
                return
            }

            val parryBox = player.getBoundingBox().expand(1.5)
            val projectiles = player.getWorld().getEntitiesByClass<ProjectileEntity>(
                ProjectileEntity::class.java,
                parryBox,
                Predicate { p: ProjectileEntity -> p.getOwner() !== player }
            )

            for (projectile in projectiles) {
                val lookDir = player.getRotationVector()
                val speed = max(projectile.getVelocity().length(), 1.5)

                val originalOwner = projectile.getOwner()

                // NATIVE TRACKING: Appends vanilla command tags (scoreboard tags) safely
                if (originalOwner is AbstractSkeletonEntity) {
                    projectile.addCommandTag("riposte_from_skeleton")
                }

                projectile.setOwner(player)

                projectile.setPosition(
                    player.getX() + (lookDir.x * 0.5),
                    player.getEyeY() + (lookDir.y * 0.5),
                    player.getZ() + (lookDir.z * 0.5)
                )

                if (projectile is PersistentProjectileEntity) {
                    (projectile as PersistentProjectileEntityAccessor).setInGround(false)
                    projectile.setVelocity(lookDir.x, lookDir.y, lookDir.z, 3.0f, 0.0f)
                } else {
                    projectile.setVelocity(lookDir.x, lookDir.y, lookDir.z, speed.toFloat() * 1.5f, 0.0f)
                }

                if (projectile is ExplosiveProjectileEntity) {
                    projectile.powerX = lookDir.x * 0.1
                    projectile.powerY = lookDir.y * 0.1
                    projectile.powerZ = lookDir.z * 0.1
                }

                projectile.velocityModified = true

                val mainHand = player.getMainHandStack()
                val item = mainHand.getItem()
                val isWeapon = item is SwordItem || item is MiningToolItem || item is TridentItem

                val isHeavyDamage = speed > 2.0

                val randomPitch = 1.0f + (player.getWorld().random.nextFloat() - 0.5f) * 0.6f
                val soundToPlay = if (isWeapon) Riposte.WEAPON_PARRY_SOUND else Riposte.NORMAL_PARRY_SOUND

                player.getWorld()
                    .playSound(null, player.getBlockPos(), soundToPlay, SoundCategory.PLAYERS, 1.0f, randomPitch)

                if (!player.getWorld().isClient && Riposte.CONFIG.addons.finishers.enableFinishers) {
                    if (Riposte.CONFIG.addons.finishers.finisherFillOn == RiposteConfig.FinisherTrigger.NORMAL_PARRY || Riposte.CONFIG.addons.finishers.finisherFillOn == RiposteConfig.FinisherTrigger.BOTH) {
                        val finisherData = player as FinisherData
                        if (Riposte.CONFIG.addons.finishers.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
                            finisherData.addFinisherGauge(
                                if (originalOwner != null) originalOwner.getId() else -1,
                                Riposte.CONFIG.addons.finishers.finisherFillOnParry
                            )
                        } else if (originalOwner != null) {
                            finisherData.addParryCount(originalOwner.getId())
                        }
                    }
                }

                if (!player.getWorld().isClient) {
                    val midX = player.getX() + (lookDir.x * 1.2)
                    val midY = player.getEyeY() + (lookDir.y * 1.2) - 0.2
                    val midZ = player.getZ() + (lookDir.z * 1.2)

                    for (tracker in PlayerLookup.tracking(player)) {
                        val buf = PacketByteBufs.create()
                        buf.writeDouble(midX)
                        buf.writeDouble(midY)
                        buf.writeDouble(midZ)
                        buf.writeFloat(player.getYaw())
                        buf.writeBoolean(isWeapon)
                        buf.writeBoolean(isHeavyDamage)
                        ServerPlayNetworking.send(tracker, Riposte.PARRY_VFX_PACKET, buf)
                    }
                    if (player is ServerPlayerEntity) {
                        val buf = PacketByteBufs.create()
                        buf.writeDouble(midX)
                        buf.writeDouble(midY)
                        buf.writeDouble(midZ)
                        buf.writeFloat(player.getYaw())
                        buf.writeBoolean(isWeapon)
                        buf.writeBoolean(isHeavyDamage)
                        ServerPlayNetworking.send(player, Riposte.PARRY_VFX_PACKET, buf)
                    }
                }

                this.successfulParryTimestamp = System.currentTimeMillis()
                this.lastParriedEntityId = projectile.getId()

                if (Riposte.CONFIG.enableSuccessParryRecharge) {
                    this.refundParryCooldown(Riposte.CONFIG.globalParryCooldownRecharge.toFloat())
                }
                val component = TrinketsApi.getTrinketComponent(player).orElse(null)
                if (component != null && component.isEquipped(Riposte.HONORABLE_CAPE)) {
                    this.refundParryCooldown(Riposte.CONFIG.accessories.honorableCape.cooldownCharge.toFloat())
                }

                if (player is ServerPlayerEntity) {
                    val successBuf = PacketByteBufs.create()
                    successBuf.writeBoolean(false)
                    successBuf.writeInt(if (originalOwner != null) originalOwner.getId() else -1)
                    successBuf.writeFloat((player as FinisherData).getFinisherGauge(if (originalOwner != null) originalOwner.getId() else -1))
                    ServerPlayNetworking.send(player, Riposte.PARRY_SUCCESS_PACKET, successBuf)
                }
            }
        }
    }

    @Inject(method = ["attack"], at = [At("TAIL")])
    private fun `riposte$onAttack`(target: Entity?, ci: CallbackInfo?) {
        if (Riposte.CONFIG.kickCombo && target is LivingEntity) {
            if (target.getId() == this.lastParriedEntityId) {
                val timeSinceParry = System.currentTimeMillis() - this.successfulParryTimestamp

                if (timeSinceParry <= Riposte.CONFIG.kickComboWindowMs) {
                    val player = this as Any as PlayerEntity
                    val victimId = target.getId()

                    if (!player.getWorld().isClient && Riposte.CONFIG.addons.finishers.enableFinishers) {
                        if (Riposte.CONFIG.addons.finishers.finisherFillOn == RiposteConfig.FinisherTrigger.KICK_COMBO || Riposte.CONFIG.addons.finishers.finisherFillOn == RiposteConfig.FinisherTrigger.BOTH) {
                            val fData = player as FinisherData
                            if (Riposte.CONFIG.addons.finishers.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
                                fData.addFinisherGauge(
                                    victimId,
                                    Riposte.CONFIG.addons.finishers.finisherFillOnKickCombo
                                )
                            } else {
                                fData.addParryCount(victimId)
                            }

                            if (player is ServerPlayerEntity) {
                                val syncBuf = PacketByteBufs.create()
                                syncBuf.writeInt(victimId)
                                syncBuf.writeFloat(fData.getFinisherGauge(victimId))
                                syncBuf.writeInt(fData.getParryCount(victimId))
                                ServerPlayNetworking.send(player, Riposte.SYNC_FINISHER_GAUGE_PACKET, syncBuf)
                            }
                        }
                    }

                    var heavyKnockback = Riposte.CONFIG.parryKnockback * Riposte.CONFIG.kickComboKnockbackMultiplier

                    val component = TrinketsApi.getTrinketComponent(player).orElse(null)
                    if (component != null && component.isEquipped(Riposte.IRON_GUARD)) {
                        heavyKnockback *= Riposte.CONFIG.accessories.ironGuard.knockbackMultiplier
                    }
                    if (component != null && component.isEquipped(Riposte.SHULKER_HEAD_PLATE)) {
                        this.`riposte$shulkerAttackSpeedTicks` =
                            Riposte.CONFIG.accessories.shulkerHeadPlate.attackSpeedDurationTicks
                    }

                    this.applyParryKnockback(
                        target,
                        heavyKnockback,
                        player.getX() - target.getX(),
                        player.getZ() - target.getZ()
                    )
                    val targetVel = target.getVelocity()
                    target.setVelocity(targetVel.x, max(targetVel.y, 0.3), targetVel.z)
                    target.velocityModified = true

                    this.lastParriedEntityId = -1

                    val randomPitch = 1.0f + (player.getWorld().random.nextFloat() - 0.5f) * 0.4f
                    player.getWorld().playSound(
                        null,
                        player.getBlockPos(),
                        Riposte.KICK_COMBO_SOUND,
                        SoundCategory.PLAYERS,
                        1.0f,
                        randomPitch
                    )

                    if (player is ServerPlayerEntity) {
                        ServerPlayNetworking.send(player, Riposte.COMBO_SUCCESS_PACKET, PacketByteBufs.create())
                    }
                }
            }
        }
    }

    companion object {
        @Unique
        private val LEATHER_SOCK_SPEED_UUID: UUID = UUID.fromString("b5b8d810-761e-45fa-8eb8-4dc4eb6b871c")

        @Unique
        private val SHULKER_ATTACK_SPEED_UUID: UUID = UUID.fromString("e5c3c0a1-7b0b-4b2a-8c1a-2d3b4a5b6c7d")
    }
}