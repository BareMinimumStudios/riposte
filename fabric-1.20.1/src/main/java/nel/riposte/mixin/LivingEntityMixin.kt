package nel.riposte.mixin

import dev.emi.trinkets.api.TrinketsApi
import nel.riposte.FinisherData
import nel.riposte.HitstopData
import nel.riposte.ParryData
import nel.riposte.Riposte
import nel.riposte.config.RiposteConfig
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.entity.Entity
import net.minecraft.entity.LivingEntity
import net.minecraft.entity.boss.WitherEntity
import net.minecraft.entity.boss.dragon.EnderDragonEntity
import net.minecraft.entity.damage.DamageSource
import net.minecraft.entity.damage.DamageTypes
import net.minecraft.entity.effect.StatusEffectCategory
import net.minecraft.entity.effect.StatusEffectInstance
import net.minecraft.entity.mob.CreeperEntity
import net.minecraft.entity.mob.ElderGuardianEntity
import net.minecraft.entity.mob.WardenEntity
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.entity.projectile.ProjectileEntity
import net.minecraft.item.*
import net.minecraft.registry.Registries
import net.minecraft.registry.entry.RegistryEntry
import net.minecraft.registry.entry.RegistryEntryList
import net.minecraft.registry.tag.DamageTypeTags
import net.minecraft.registry.tag.ItemTags
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import net.minecraft.util.math.Vec3d
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Unique
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.ModifyVariable
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
import java.util.function.Function
import kotlin.math.max

@Mixin(LivingEntity::class)
abstract class LivingEntityMixin : HitstopData {
    @Unique
    var hitstop: Int = 0

    @Inject(method = ["tickMovement"], at = [At("HEAD")], cancellable = true)
    private fun `riposte$onTickMovement`(ci: CallbackInfo) {
        if (this.hitstop > 0) {
            this.hitstop--
            ci.cancel()
        }
    }

    @Inject(method = ["takeKnockback"], at = [At("HEAD")], cancellable = true)
    private fun `riposte$cancelKnockback`(strength: Double, x: Double, z: Double, ci: CallbackInfo) {
        val thisEntity = this as Any as LivingEntity

        if (thisEntity is PlayerEntity) {
            val component = TrinketsApi.getTrinketComponent(thisEntity).orElse(null)
            if (component != null && (component.isEquipped(Riposte.COPPER_GUARD) || component.isEquipped(Riposte.VOID_GUARD))) {
                ci.cancel()
                return
            }
        }

        if (!thisEntity.getWorld().isClient) {
            for (p in thisEntity.getWorld().getPlayers()) {
                val fData = p as FinisherData
                if (fData.isExecutingFinisher && fData.finisherTargetId == thisEntity.getId()) {
                    ci.cancel()
                    return
                }
            }
        }
    }

    @ModifyVariable(method = ["damage"], at = At("HEAD"), argsOnly = true, ordinal = 0)
    private fun `riposte$accessoryDamageModifiers`(amount: Float, source: DamageSource): Float {
        var modifiedAmount = amount

        if (source.getAttacker() is PlayerEntity) {
            val component = TrinketsApi.getTrinketComponent(attacker).orElse(null)
            if (component != null && component.isEquipped(Riposte.HONORABLE_CAPE)) {
                modifiedAmount *= Riposte.CONFIG.accessories.honorableCape.damageDealtMultiplier.toFloat()
            }

            if (component != null && component.isEquipped(Riposte.BLOODLUSTFUL_RING)) {
                val parryData = attacker as ParryData
                if ((this as Any is LivingEntity) && victim.getId() == parryData.lastParriedEntityId) {
                    val timeSinceParry = System.currentTimeMillis() - parryData.successfulParryTimestamp
                    if (timeSinceParry <= Riposte.CONFIG.kickComboWindowMs) {
                        modifiedAmount *= Riposte.CONFIG.accessories.bloodlustfulRing.kickDamageMultiplier.toFloat()
                    }
                }
            }
        }

        if (this as Any is PlayerEntity) {
            val component = TrinketsApi.getTrinketComponent(victim).orElse(null)
            if (component != null && component.isEquipped(Riposte.BLOODLUSTFUL_RING)) {
                modifiedAmount *= Riposte.CONFIG.accessories.bloodlustfulRing.damageTakenMultiplier.toFloat()
            }
        }

        return modifiedAmount
    }

    @Inject(
        method = ["addStatusEffect(Lnet/minecraft/entity/effect/StatusEffectInstance;Lnet/minecraft/entity/Entity;)Z"],
        at = [At("HEAD")],
        cancellable = true
    )
    private fun `riposte$blockDebuffsDuringParry`(
        effect: StatusEffectInstance?,
        source: Entity?,
        cir: CallbackInfoReturnable<Boolean?>?
    ) {
        if (this as Any is PlayerEntity) {
            val parryData: ParryData? = player as ParryData
            val currentWindow = parryData!!.getCalculatedWindow(Riposte.CONFIG.parryWindowMs)

            if (effect != null && effect.getEffectType().getCategory() == StatusEffectCategory.HARMFUL) {
                if (parryData.isParryActive(currentWindow)) {
                    cir!!.setReturnValue(false)
                }
            }
        }
    }

    @Inject(method = ["damage"], at = [At("HEAD")], cancellable = true)
    private fun `riposte$cancelDamageDuringFinisher`(
        source: DamageSource,
        amount: Float,
        cir: CallbackInfoReturnable<Boolean?>
    ) {
        val thisEntity = this as Any as LivingEntity

        if (thisEntity is PlayerEntity) {
            if (thisEntity is FinisherData) {
                if (thisEntity.isExecutingFinisher || thisEntity.postFinisherInvuln > 0) {
                    cir.setReturnValue(false)
                    return
                }
            }
        }

        if (!thisEntity.getWorld().isClient && !Riposte.CONFIG.addons.finishers.enemyDamageFinisher) {
            for (p in thisEntity.getWorld().getPlayers()) {
                val fData = p as FinisherData
                if (fData.isExecutingFinisher && fData.finisherTargetId == thisEntity.getId()) {
                    if (source.getAttacker() !== p) {
                        cir.setReturnValue(false)
                        return
                    }
                }
            }
        }
    }

    @Inject(method = ["onDeath"], at = [At("HEAD")])
    private fun `riposte$onCreeperDeath`(source: DamageSource, ci: CallbackInfo?) {
        val thisEntity = this as Any as LivingEntity

        if (thisEntity is CreeperEntity && !thisEntity.getWorld().isClient) {
            if (source.getSource() is ProjectileEntity) {
                if (projectile.getCommandTags().contains("riposte_from_skeleton")) {
                    if (source.getAttacker() is PlayerEntity) {
                        val optional = Registries.ITEM.getEntryList(ItemTags.CREEPER_DROP_MUSIC_DISCS)
                            .flatMap<RegistryEntry<Item?>?>(Function { entries: RegistryEntryList.Named<Item?>? ->
                                entries!!.getRandom(
                                    thisEntity.getWorld().getRandom()
                                )
                            })
                        if (optional.isPresent()) {
                            thisEntity.dropItem(optional.get().value())
                        }
                    }
                }
            }
        }
    }

    @Inject(method = ["damage"], at = [At("HEAD")], cancellable = true)
    private fun `riposte$onDamage`(source: DamageSource, amount: Float, cir: CallbackInfoReturnable<Boolean?>?) {
        val thisEntity = this as Any as LivingEntity

        if (!thisEntity.getWorld().isClient && Riposte.CONFIG.addons.finishers.enableFinishers && source.isIn(
                DamageTypeTags.IS_PROJECTILE
            )
        ) {
            if (source.getAttacker() is PlayerEntity && source.getSource() != null) {
                val fData = playerAttacker as FinisherData
                if (fData.isProjectileDeflected(source.getSource()!!.getId())) {
                    val victimId = thisEntity.getId()

                    if (Riposte.CONFIG.addons.finishers.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
                        fData.addFinisherGauge(victimId, Riposte.CONFIG.addons.finishers.finisherFillOnParry)
                    } else {
                        fData.addParryCount(victimId)
                    }

                    if (playerAttacker is ServerPlayerEntity) {
                        val syncBuf = PacketByteBufs.create()
                        syncBuf.writeInt(victimId)
                        syncBuf.writeFloat(fData.getFinisherGauge(victimId))
                        syncBuf.writeInt(fData.getParryCount(victimId))
                        ServerPlayNetworking.send(playerAttacker, Riposte.SYNC_FINISHER_GAUGE_PACKET, syncBuf)
                    }
                }
            }
        }

        if (this as Any? is PlayerEntity) {
            val parryData: ParryData? = player as ParryData

            if (!parryData!!.canParryDamageType(source)) return

            val currentWindow = parryData.getCalculatedWindow(Riposte.CONFIG.parryWindowMs)

            if (source.isOf(DamageTypes.FALL) && !parryData.isParryActive(currentWindow)) {
                val component = TrinketsApi.getTrinketComponent(player).orElse(null)
                val neuralCount = if (component != null) component.getEquipped(Riposte.NEURAL_LINK).size else 0

                if (neuralCount > 0 && player.getWorld().getRandom()
                        .nextFloat() < (Riposte.CONFIG.accessories.neuralLink.autoParryChance * neuralCount)
                ) {
                    val cooldown = parryData.getCalculatedCooldown(Riposte.CONFIG.parryCooldownMs)
                    if (parryData.canParry(cooldown)) {
                        parryData.parryTimestamp = System.currentTimeMillis()
                    }
                }
            }

            if (parryData.isParryActive(currentWindow)) {
                if (!Riposte.CONFIG.allowMultiParry && parryData.successfulParryTimestamp >= parryData.parryTimestamp) {
                    return
                }

                cir!!.setReturnValue(false)
                player.extinguish()

                var iFrames = 10
                val component = TrinketsApi.getTrinketComponent(player).orElse(null)

                if (source.isOf(DamageTypes.FALL)) {
                    if (component != null && component.isEquipped(Riposte.LEATHER_SOCK)) {
                        parryData.leatherSockTicks = Riposte.CONFIG.accessories.leatherSocks.speedDurationTicks
                    }

                    val rollPitch: Float = 1.0f + (player.getWorld().random.nextFloat() - 0.5f) * 0.6f
                    player.getWorld().playSound(
                        null,
                        player.getBlockPos(),
                        Riposte.PARRY_ROLL_SOUND,
                        SoundCategory.PLAYERS,
                        1.0f,
                        rollPitch
                    )

                    parryData.successfulParryTimestamp = System.currentTimeMillis()

                    if (!player.getWorld().isClient) {
                        for (tracker in PlayerLookup.tracking(player)) {
                            val vfxBuf = PacketByteBufs.create()
                            vfxBuf.writeDouble(player.getX())
                            vfxBuf.writeDouble(player.getY())
                            vfxBuf.writeDouble(player.getZ())
                            ServerPlayNetworking.send(tracker, Riposte.FALL_PARRY_VFX_PACKET, vfxBuf)
                        }
                        if (player is ServerPlayerEntity) {
                            val vfxBuf = PacketByteBufs.create()
                            vfxBuf.writeDouble(player.getX())
                            vfxBuf.writeDouble(player.getY())
                            vfxBuf.writeDouble(player.getZ())
                            ServerPlayNetworking.send(player, Riposte.FALL_PARRY_VFX_PACKET, vfxBuf)
                        }
                    }

                    if (Riposte.CONFIG.enableSuccessParryRecharge) {
                        parryData.refundParryCooldown(Riposte.CONFIG.globalParryCooldownRecharge.toFloat())
                    }
                    if (component != null && component.isEquipped(Riposte.HONORABLE_CAPE)) {
                        parryData.refundParryCooldown(Riposte.CONFIG.accessories.honorableCape.cooldownCharge.toFloat())
                    }

                    if (player is ServerPlayerEntity) {
                        val buf = PacketByteBufs.create()
                        buf.writeBoolean(true)
                        ServerPlayNetworking.send(player, Riposte.PARRY_SUCCESS_PACKET, buf)
                    }
                    return
                }

                if (component != null) {
                    if (component.isEquipped(Riposte.COPPER_GUARD)) iFrames =
                        Riposte.CONFIG.accessories.copperGuard.invulnTimeTicks
                    else if (component.isEquipped(Riposte.VOID_GUARD)) iFrames =
                        Riposte.CONFIG.accessories.voidGuard.invulnTimeTicks
                    else if (component.isEquipped(Riposte.IRON_GUARD)) iFrames =
                        Riposte.CONFIG.accessories.ironGuard.invulnTimeTicks
                }
                player.timeUntilRegen = iFrames

                if (source.isIn(DamageTypeTags.IS_PROJECTILE)) {
                    return
                }

                val rawAttacker = source.getAttacker()

                if (rawAttacker != null) {
                    val timeSinceLastParry = System.currentTimeMillis() - parryData.successfulParryTimestamp

                    if (rawAttacker.getId() == parryData.lastParriedEntityId && timeSinceLastParry <= currentWindow) {
                        return
                    }
                }

                val mainHand: ItemStack? = player.getMainHandStack()
                val item = mainHand!!.getItem()
                val isWeapon = item is SwordItem || item is MiningToolItem || item is TridentItem

                val isLethal = amount >= player.getHealth()
                val isHeavyDamage = amount >= (player.getMaxHealth() * 0.4f)

                val randomPitch: Float = 1.0f + (player.getWorld().random.nextFloat() - 0.5f) * 0.6f
                val soundToPlay: SoundEvent? =
                    if (isLethal) Riposte.LETHAL_PARRY_SOUND else (if (isWeapon) Riposte.WEAPON_PARRY_SOUND else Riposte.NORMAL_PARRY_SOUND)

                player.getWorld()
                    .playSound(null, player.getBlockPos(), soundToPlay, SoundCategory.PLAYERS, 1.0f, randomPitch)

                if (!player.getWorld().isClient && Riposte.CONFIG.addons.finishers.enableFinishers) {
                    if (Riposte.CONFIG.addons.finishers.finisherFillOn == RiposteConfig.FinisherTrigger.NORMAL_PARRY || Riposte.CONFIG.addons.finishers.finisherFillOn == RiposteConfig.FinisherTrigger.BOTH) {
                        val finisherData: FinisherData? = player as FinisherData
                        if (rawAttacker != null) {
                            val victimId = rawAttacker.getId()
                            if (Riposte.CONFIG.addons.finishers.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
                                finisherData!!.addFinisherGauge(
                                    victimId,
                                    Riposte.CONFIG.addons.finishers.finisherFillOnParry
                                )
                            } else {
                                finisherData!!.addParryCount(victimId)
                            }

                            if (player is ServerPlayerEntity) {
                                val syncBuf = PacketByteBufs.create()
                                syncBuf.writeInt(victimId)
                                syncBuf.writeFloat(finisherData.getFinisherGauge(victimId))
                                syncBuf.writeInt(finisherData.getParryCount(victimId))
                                ServerPlayNetworking.send(player, Riposte.SYNC_FINISHER_GAUGE_PACKET, syncBuf)
                            }
                        }
                    }
                }

                if (!player.getWorld().isClient) {
                    val look: Vec3d? = player.getRotationVector()
                    val midX: Double = player.getX() + (look!!.x * 1.2)
                    val midY: Double = player.getEyeY() + (look.y * 1.2) - 0.2
                    val midZ: Double = player.getZ() + (look.z * 1.2)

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

                        if (isLethal) {
                            ServerPlayNetworking.send(player, Riposte.LETHAL_VFX_PACKET, PacketByteBufs.create())
                        }
                    }
                }

                parryData.successfulParryTimestamp = System.currentTimeMillis()

                if (player is ServerPlayerEntity) {
                    val buf = PacketByteBufs.create()
                    buf.writeBoolean(false)
                    ServerPlayNetworking.send(player, Riposte.PARRY_SUCCESS_PACKET, buf)
                }

                if (Riposte.CONFIG.enableSuccessParryRecharge) {
                    parryData.refundParryCooldown(Riposte.CONFIG.globalParryCooldownRecharge.toFloat())
                }
                if (component != null && component.isEquipped(Riposte.HONORABLE_CAPE)) {
                    parryData.refundParryCooldown(Riposte.CONFIG.accessories.honorableCape.cooldownCharge.toFloat())
                }

                if (rawAttacker is LivingEntity) {
                    parryData.lastParriedEntityId = rawAttacker.getId()

                    var kbStrength = Riposte.CONFIG.parryKnockback
                    if (component != null && component.isEquipped(Riposte.IRON_GUARD)) {
                        kbStrength *= Riposte.CONFIG.accessories.ironGuard.knockbackMultiplier
                    }

                    val isBoss = rawAttacker is WitherEntity ||
                            rawAttacker is EnderDragonEntity ||
                            rawAttacker is WardenEntity ||
                            rawAttacker is ElderGuardianEntity

                    if (isBoss) {
                        parryData.applyParryKnockback(
                            rawAttacker,
                            kbStrength,
                            player.getX() - rawAttacker.getX(),
                            player.getZ() - rawAttacker.getZ()
                        )
                        val atkVel = rawAttacker.getVelocity()
                        rawAttacker.setVelocity(atkVel!!.x, max(atkVel.y, 0.3), atkVel.z)
                        rawAttacker.velocityModified = true

                        parryData.applyParryKnockback(
                            player,
                            kbStrength,
                            rawAttacker.getX() - player.getX(),
                            rawAttacker.getZ() - player.getZ()
                        )
                        val pVel: Vec3d? = player.getVelocity()
                        player.setVelocity(pVel!!.x, max(pVel.y, 0.3), pVel.z)
                        player.velocityModified = true
                    } else {
                        parryData.applyParryKnockback(
                            rawAttacker,
                            kbStrength,
                            player.getX() - rawAttacker.getX(),
                            player.getZ() - rawAttacker.getZ()
                        )
                        val atkVel = rawAttacker.getVelocity()
                        rawAttacker.setVelocity(atkVel!!.x, max(atkVel.y, 0.3), atkVel.z)
                        rawAttacker.velocityModified = true
                    }

                    if (Riposte.CONFIG.hitstop) {
                        val hitstopFrames = max(1, Riposte.CONFIG.hitstopMs / 50)
                        this.hitstop = hitstopFrames
                        (rawAttacker as HitstopData).hitstop = hitstopFrames
                    }
                } else {
                    parryData.lastParriedEntityId = -1
                }
            }
        }
    }
}