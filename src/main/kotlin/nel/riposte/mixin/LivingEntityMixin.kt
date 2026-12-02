package nel.riposte.mixin

import nel.riposte.FinisherData
import nel.riposte.HitstopData
import nel.riposte.ParryData
import nel.riposte.Riposte
import nel.riposte.config.RiposteConfig
import nel.riposte.item.AccessoryLookup
import nel.riposte.item.EquippedAccessories
import nel.riposte.network.RipostePayloads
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
import net.minecraft.item.MiningToolItem
import net.minecraft.item.SwordItem
import net.minecraft.item.TridentItem
import net.minecraft.registry.Registries
import net.minecraft.registry.tag.DamageTypeTags
import net.minecraft.registry.tag.ItemTags
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.sound.SoundCategory
import java.util.UUID
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Unique
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.ModifyVariable
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

@Mixin(LivingEntity::class)
abstract class LivingEntityMixin : HitstopData {
    @Unique private var riposteHitstopTicks = 0
    @Unique private var riposteGuardedAttacker: UUID? = null
    @Unique private var riposteGuardedTick = -1L
    override var hitstop: Int
        get() = riposteHitstopTicks
        set(value) { riposteHitstopTicks = value }

    @Inject(method = ["tickMovement"], at = [At("HEAD")], cancellable = true)
    private fun riposteOnTickMovement(ci: CallbackInfo) {
        if (hitstop > 0) {
            hitstop--
            ci.cancel()
        }
    }

    @Inject(method = ["takeKnockback"], at = [At("HEAD")], cancellable = true)
    private fun riposteCancelKnockback(strength: Double, x: Double, z: Double, ci: CallbackInfo) {
        val entity = this as Any as LivingEntity
        if (entity is PlayerEntity) {
            val equipment = AccessoryLookup.find(entity)
            if (equipment != null && (equipment.isEquipped(Riposte.COPPER_GUARD) || equipment.isEquipped(Riposte.VOID_GUARD))) {
                ci.cancel()
                return
            }
        }
        if (!entity.world.isClient && entity.world.players.any { player ->
                val data = player as FinisherData
                data.isExecutingFinisher && data.finisherTargetId == entity.id
            }) ci.cancel()
    }

    @ModifyVariable(method = ["damage"], at = At("HEAD"), argsOnly = true, ordinal = 0)
    private fun riposteAccessoryDamageModifiers(amount: Float, source: DamageSource): Float {
        val victim = this as Any as LivingEntity
        val config = Riposte.CONFIG
        var modified = amount
        val attacker = source.attacker as? PlayerEntity
        if (attacker != null) {
            val equipment = AccessoryLookup.find(attacker)
            if (equipment?.isEquipped(Riposte.HONORABLE_CAPE) == true) {
                modified *= config.accessories.honorableCape.damageDealtMultiplier.toFloat()
            }
            if (equipment?.isEquipped(Riposte.BLOODLUSTFUL_RING) == true) {
                val data = attacker as ParryData
                val elapsed = System.currentTimeMillis() - data.successfulParryTimestamp
                if (victim.id == data.lastParriedEntityId && elapsed <= config.kickComboWindowMs) {
                    modified *= config.accessories.bloodlustfulRing.kickDamageMultiplier.toFloat()
                }
            }
        }
        if (victim is PlayerEntity && AccessoryLookup.find(victim)?.isEquipped(Riposte.BLOODLUSTFUL_RING) == true) {
            modified *= config.accessories.bloodlustfulRing.damageTakenMultiplier.toFloat()
        }
        return modified
    }

    @Inject(
        method = ["addStatusEffect(Lnet/minecraft/entity/effect/StatusEffectInstance;Lnet/minecraft/entity/Entity;)Z"],
        at = [At("HEAD")], cancellable = true,
    )
    private fun riposteBlockDebuffsDuringParry(effect: StatusEffectInstance?, source: Entity?, cir: CallbackInfoReturnable<Boolean>) {
        val player = (this as Any) as? PlayerEntity ?: return
        val data = player as ParryData
        val window = data.getCalculatedWindow(Riposte.CONFIG.parryWindowMs)
        if (effect?.effectType?.value()?.category == StatusEffectCategory.HARMFUL && data.isParryActive(window)) {
            cir.returnValue = false
        }
    }

    @Inject(method = ["damage"], at = [At("HEAD")], cancellable = true)
    private fun riposteCancelDamageDuringFinisher(source: DamageSource, amount: Float, cir: CallbackInfoReturnable<Boolean>) {
        val entity = this as Any as LivingEntity
        if (entity is PlayerEntity && entity is FinisherData &&
            (entity.isExecutingFinisher || entity.postFinisherInvuln > 0)
        ) {
            cir.returnValue = false
            return
        }
        if (!entity.world.isClient && !Riposte.CONFIG.addons.finishers.enemyDamageFinisher &&
            entity.world.players.any { player ->
                val data = player as FinisherData
                data.isExecutingFinisher && data.finisherTargetId == entity.id && source.attacker !== player
            }
        ) cir.returnValue = false
    }

    @Inject(method = ["onDeath"], at = [At("HEAD")])
    private fun riposteOnCreeperDeath(source: DamageSource, ci: CallbackInfo) {
        val creeper = (this as Any) as? CreeperEntity ?: return
        if (creeper.world.isClient || source.attacker !is PlayerEntity) return
        val projectile = source.source as? ProjectileEntity ?: return
        if ("riposte_from_skeleton" !in projectile.commandTags) return

        Registries.ITEM.getEntryList(ItemTags.CREEPER_DROP_MUSIC_DISCS)
            .flatMap { it.getRandom(creeper.world.random) }
            .ifPresent { creeper.dropItem(it.value()) }
    }

    @Inject(method = ["damage"], at = [At("HEAD")], cancellable = true)
    private fun riposteOnDamage(source: DamageSource, amount: Float, cir: CallbackInfoReturnable<Boolean>) {
        val entity = this as Any as LivingEntity
        val config = Riposte.CONFIG
        val finishers = config.addons.finishers
        val projectile = source.isIn(DamageTypeTags.IS_PROJECTILE)
        val attacker = source.attacker
        val direct = source.source
        if (!entity.world.isClient && finishers.enableFinishers && projectile &&
            attacker is PlayerEntity && direct != null && (attacker as FinisherData).isProjectileDeflected(direct.id)
        ) {
            riposteCreditFinisher(attacker, entity.id)
        }

        val player = entity as? PlayerEntity ?: return
        val tick = player.world.time
        if (attacker is LivingEntity && attacker.uuid == riposteGuardedAttacker &&
            tick - riposteGuardedTick in 0L..1L && !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)
        ) {
            cir.returnValue = false
            return
        }
        val data = player as ParryData
        if (!data.canParryDamageType(source)) return
        val window = data.getCalculatedWindow(config.parryWindowMs)
        val fall = source.isOf(DamageTypes.FALL)
        val equipment = AccessoryLookup.find(player)
        if (fall && !data.isParryActive(window)) {
            val neuralCount = equipment?.countEquipped(Riposte.NEURAL_LINK) ?: 0
            if (neuralCount > 0 && player.world.random.nextFloat() < config.accessories.neuralLink.autoParryChance * neuralCount &&
                data.canParry(data.getCalculatedCooldown(config.parryCooldownMs))
            ) data.parryTimestamp = System.currentTimeMillis()
        }
        if (!data.isParryActive(window) || (!config.allowMultiParry && data.successfulParryTimestamp >= data.parryTimestamp)) return

        cir.returnValue = false
        player.extinguish()
        if (fall) {
            if (equipment?.isEquipped(Riposte.LEATHER_SOCK) == true) {
                data.leatherSockTicks = config.accessories.leatherSocks.speedDurationTicks
            }
            val pitch = 1f + (player.world.random.nextFloat() - 0.5f) * 0.6f
            player.world.playSound(null, player.blockPos, Riposte.PARRY_ROLL_SOUND, SoundCategory.PLAYERS, 1f, pitch)
            data.successfulParryTimestamp = System.currentTimeMillis()
            if (!player.world.isClient) {
                val effects = RipostePayloads.FallParryVfxPayload(player.x, player.y, player.z)
                for (tracker in PlayerLookup.tracking(player)) ServerPlayNetworking.send(tracker, effects)
                if (player is ServerPlayerEntity) ServerPlayNetworking.send(player, effects)
            }
            riposteRefundCooldown(data, equipment)
            if (player is ServerPlayerEntity) ServerPlayNetworking.send(player, RipostePayloads.ParrySuccessPayload(true, 0, 0f))
            return
        }

        player.timeUntilRegen = when {
            equipment?.isEquipped(Riposte.COPPER_GUARD) == true -> config.accessories.copperGuard.invulnTimeTicks
            equipment?.isEquipped(Riposte.VOID_GUARD) == true -> config.accessories.voidGuard.invulnTimeTicks
            equipment?.isEquipped(Riposte.IRON_GUARD) == true -> config.accessories.ironGuard.invulnTimeTicks
            else -> 10
        }
        if (projectile) {
            if (attacker is LivingEntity) {
                riposteGuardedAttacker = attacker.uuid
                riposteGuardedTick = tick
            }
            return
        }
        if (attacker != null && attacker.id == data.lastParriedEntityId &&
                System.currentTimeMillis() - data.successfulParryTimestamp <= window
        ) return

        val item = player.mainHandStack.item
        val weapon = item is SwordItem || item is MiningToolItem || item is TridentItem
        val lethal = amount >= player.health
        val heavy = amount >= player.maxHealth * 0.4f
        val sound = when {
            lethal -> Riposte.LETHAL_PARRY_SOUND
            weapon -> Riposte.WEAPON_PARRY_SOUND
            else -> Riposte.NORMAL_PARRY_SOUND
        }
        val pitch = 1f + (player.world.random.nextFloat() - 0.5f) * 0.6f
        player.world.playSound(null, player.blockPos, sound, SoundCategory.PLAYERS, 1f, pitch)
        if (!player.world.isClient) {
            if (finishers.enableFinishers && finishers.finisherFillOn != RiposteConfig.FinisherTrigger.KICK_COMBO && attacker != null) {
                riposteCreditFinisher(player, attacker.id)
            }
            val look = player.rotationVector
            val effects = RipostePayloads.ParryVfxPayload(
                player.x + look.x * 1.2, player.eyeY + look.y * 1.2 - 0.2, player.z + look.z * 1.2,
                player.yaw, weapon, heavy,
            )
            for (tracker in PlayerLookup.tracking(player)) ServerPlayNetworking.send(tracker, effects)
            if (player is ServerPlayerEntity) {
                ServerPlayNetworking.send(player, effects)
                if (lethal) ServerPlayNetworking.send(player, RipostePayloads.LethalVfxPayload())
            }
        }

        data.successfulParryTimestamp = System.currentTimeMillis()
        if (player is ServerPlayerEntity) ServerPlayNetworking.send(player, RipostePayloads.ParrySuccessPayload(false, 0, 0f))
        riposteRefundCooldown(data, equipment)
        if (attacker !is LivingEntity) {
            data.lastParriedEntityId = -1
            return
        }

        riposteGuardedAttacker = attacker.uuid
        riposteGuardedTick = tick
        data.lastParriedEntityId = attacker.id
        val strength = config.parryKnockback * if (equipment?.isEquipped(Riposte.IRON_GUARD) == true) {
            config.accessories.ironGuard.knockbackMultiplier
        } else 1.0
        riposteKnockBack(data, attacker, player, strength)
        if (attacker is WitherEntity || attacker is EnderDragonEntity || attacker is WardenEntity || attacker is ElderGuardianEntity) {
            riposteKnockBack(data, player, attacker, strength)
        }
        if (config.hitstop) {
            val frames = maxOf(1, config.hitstopMs / 50)
            hitstop = frames
            (attacker as HitstopData).hitstop = frames
        }
    }

    @Unique
    private fun riposteCreditFinisher(player: PlayerEntity, targetId: Int) {
        val data = player as FinisherData
        val config = Riposte.CONFIG.addons.finishers
        if (config.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
            data.addFinisherGauge(targetId, config.finisherFillOnParry)
        } else {
            data.addParryCount(targetId)
        }
        if (player is ServerPlayerEntity) {
            ServerPlayNetworking.send(player, RipostePayloads.SyncFinisherGaugePayload(
                targetId, data.getFinisherGauge(targetId), data.getParryCount(targetId),
            ))
        }
    }

    @Unique
    private fun riposteRefundCooldown(data: ParryData, equipment: EquippedAccessories?) {
        val config = Riposte.CONFIG
        if (config.enableSuccessParryRecharge) data.refundParryCooldown(config.globalParryCooldownRecharge.toFloat())
        if (equipment?.isEquipped(Riposte.HONORABLE_CAPE) == true) {
            data.refundParryCooldown(config.accessories.honorableCape.cooldownCharge.toFloat())
        }
    }

    @Unique
    private fun riposteKnockBack(data: ParryData, target: LivingEntity, source: LivingEntity, strength: Double) {
        data.applyParryKnockback(target, strength, source.x - target.x, source.z - target.z)
        if (strength > 0.0 && Riposte.CONFIG.enforceKnockback) {
            val velocity = target.velocity
            target.setVelocity(velocity.x, maxOf(velocity.y, 0.3), velocity.z)
        }
    }
}
