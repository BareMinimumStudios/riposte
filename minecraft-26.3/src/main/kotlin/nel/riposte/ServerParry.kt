package nel.riposte

import eu.pb4.trinkets.api.TrinketsApi
import nel.riposte.combat.ParryTiming
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.server.TickTask
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.entity.projectile.arrow.AbstractArrow
import net.minecraft.world.phys.Vec3
import java.util.UUID
import java.util.WeakHashMap

internal object ServerParry {
    private class State {
        val timing = ParryTiming()
        var guardedAttacker: UUID? = null
        var guardedTick = -1L
        var counterTarget: UUID? = null
        var counterUntil = 0L
        var attackSpeedUntil = 0L
        var fallSpeedUntil = 0L
    }

    var sendAnimation: (ServerPlayer, CombatAnimation) -> Unit = { _, _ -> }

    var sendCooldown: (ServerPlayer, ParryCooldown) -> Unit = { _, _ -> }

    private val states = WeakHashMap<ServerPlayer, State>()
    private val hitstopTicks = WeakHashMap<LivingEntity, Int>()
    private val fallSpeedId = Identifier.fromNamespaceAndPath("riposte", "leather_fall_speed")
    private val shulkerSpeedId = Identifier.fromNamespaceAndPath("riposte", "shulker_attack_speed")

    fun begin(player: ServerPlayer): Boolean {
        val config = RiposteSettings.main
        if (ServerFinishers.isExecuting(player) || !player.isAlive || player.isSpectator || (!config.allowParryWhileUsingItem && player.isUsingItem)) return false
        val state = states.getOrPut(player, ::State)
        val now = now()
        val cooldown = cooldown(player)
        if (!state.timing.canBegin(now, cooldown)) return false
        state.timing.begin(now)
        state.counterTarget = null
        sendCooldown(player, ParryCooldown(cooldown, 0))
        val armed = hasRiposteWeapon(player)
        animate(player, if (armed) "parry_weapon_ready" else "parry_fist_ready")
        (if (armed) RiposteSound.WEAPON_READY else RiposteSound.FIST_READY).play(player, 0.25f)
        return true
    }

    fun preventsDamage(player: ServerPlayer, source: DamageSource, amount: Float): Boolean {
        val falling = source.`is`(DamageTypes.FALL)
        val state = states[player] ?: if (falling) states.getOrPut(player, ::State) else return false
        val attacker = source.entity as? LivingEntity
        val tick = player.level().gameTime
        if (attacker != null && attacker.uuid == state.guardedAttacker &&
            tick - state.guardedTick in 0L..1L && !source.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY)
        ) return true

        val config = RiposteSettings.main
        val voidGuard = equipped(player, Accessory.VOID_GUARD)
        val copperGuard = equipped(player, Accessory.COPPER_GUARD)
        val ironGuard = equipped(player, Accessory.IRON_GUARD)
        val leatherSock = falling && equipped(player, Accessory.LEATHER_SOCK)
        val projectile = source.`is`(DamageTypeTags.IS_PROJECTILE)
        val permitted = when {
            voidGuard -> true
            falling -> copperGuard || leatherSock
            projectile -> ironGuard || copperGuard
            else -> attacker != null && attacker === source.directEntity
        }
        if (!permitted) return false

        val window = config.parryWindowMs *
            if (equipped(player, Accessory.BLOODLUSTFUL_RING)) config.accessories.bloodlustfulRing.windowMultiplier else 1.0
        val now = now()
        if (falling && !state.timing.isOpen(now, window)) {
            val links = TrinketsApi.getAttachment(player).equipped(item(Accessory.NEURAL_LINK), false).size
            if (links > 0 && state.timing.canBegin(now, cooldown(player)) &&
                player.random.nextFloat() < config.accessories.neuralLink.autoParryChance * links
            ) state.timing.begin(now)
        }
        if (!state.timing.canParry(now, window, config.allowMultiParry)) return false

        state.timing.recordSuccess()
        if (attacker != null) {
            state.guardedAttacker = attacker.uuid
            state.guardedTick = tick
        }
        if (leatherSock) {
            val settings = config.accessories.leatherSocks
            state.fallSpeedUntil = tick + settings.speedDurationTicks
            player.getAttribute(Attributes.MOVEMENT_SPEED)?.addOrUpdateTransientModifier(
                AttributeModifier(fallSpeedId, settings.speedMultiplier, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
            )
        }
        val incomingProjectile = source.directEntity as? Projectile
        if (projectile && incomingProjectile != null && config.deflectProjectiles) {
            deflect(incomingProjectile, player)
        } else if (attacker != null && !projectile && attacker === source.directEntity) {
            val strength = config.parryKnockback *
                if (ironGuard) config.accessories.ironGuard.knockbackMultiplier else 1.0
            knockBack(attacker, player, strength, player.damageSources().playerAttack(player), 0f)
            if (config.hitstop) {
                val ticks = (config.hitstopMs / 50).coerceAtLeast(1)
                hitstopTicks[player] = ticks
                hitstopTicks[attacker] = ticks
            }
            ServerFinishers.credit(player, attacker, kick = false)
            if (config.kickCombo) {
                state.counterTarget = attacker.uuid
                state.counterUntil = now + config.kickComboWindowMs
            }
        }
        player.clearFire()
        if (!falling) {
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
        if (equipped(player, Accessory.HONORABLE_CAPE)) {
            state.timing.refundCooldown((cooldown * config.accessories.honorableCape.cooldownCharge).toLong())
        }
        sendCooldown(player, ParryCooldown(cooldown, state.timing.elapsedCooldown(now)))
        val lethal = amount >= player.health + player.absorptionAmount
        val armed = hasRiposteWeapon(player)
        val heavy = amount >= player.maxHealth * 0.4f
        animate(player, if (falling) ParryAnimations.FALL else ParryAnimations.groundVariant(armed), heavy = heavy)
        if (lethal) animate(player, "lethal_outline")
        val sound = when {
            falling -> RiposteSound.PARRY_ROLL
            lethal -> RiposteSound.LETHAL_PARRY
            armed -> RiposteSound.WEAPON_PARRY
            else -> RiposteSound.NORMAL_PARRY
        }
        sound.play(player)
        return true
    }

    fun modifyDamage(target: LivingEntity, source: DamageSource, amount: Float): Float {
        if (amount <= 0f) return amount
        val settings = RiposteSettings.main.accessories
        val attacker = source.entity as? ServerPlayer
        var modified = amount
        if (attacker != null) {
            if (equipped(attacker, Accessory.HONORABLE_CAPE)) {
                modified *= settings.honorableCape.damageDealtMultiplier.toFloat()
            }
            val state = states[attacker]
            if (source.directEntity === attacker && state?.counterTarget == target.uuid &&
                now() <= state.counterUntil && equipped(attacker, Accessory.BLOODLUSTFUL_RING)
            ) {
                modified *= settings.bloodlustfulRing.kickDamageMultiplier.toFloat()
            }
        }
        if (target is ServerPlayer && equipped(target, Accessory.BLOODLUSTFUL_RING)) {
            modified *= settings.bloodlustfulRing.damageTakenMultiplier.toFloat()
        }
        return modified
    }

    fun preventsKnockback(target: LivingEntity): Boolean =
        target is ServerPlayer && (equipped(target, Accessory.COPPER_GUARD) || equipped(target, Accessory.VOID_GUARD))

    fun onDamageDealt(target: LivingEntity, source: DamageSource, amount: Float) {
        val config = RiposteSettings.main
        if (!config.kickCombo || amount <= 0f) return
        val player = source.entity as? ServerPlayer ?: return
        if (source.directEntity !== player) return
        val state = states[player] ?: return
        if (state.counterTarget != target.uuid || now() > state.counterUntil) return

        state.counterTarget = null
        ServerFinishers.credit(player, target, kick = true)
        if (equipped(player, Accessory.SHULKER_HEAD_PLATE)) {
            val settings = config.accessories.shulkerHeadPlate
            state.attackSpeedUntil = player.level().gameTime + settings.attackSpeedDurationTicks
            player.getAttribute(Attributes.ATTACK_SPEED)?.addOrUpdateTransientModifier(
                AttributeModifier(shulkerSpeedId, settings.attackSpeedBoost, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
            )
        }
        knockBack(target, player, config.parryKnockback * config.kickComboKnockbackMultiplier, source, amount)
        animate(player, if (hasRiposteWeapon(player)) "weapon_kick_hit" else "kick_hit")
        RiposteSound.KICK_COMBO.play(player, pitchSpread = 0.4f)
    }

    fun consumeHitstop(entity: LivingEntity): Boolean {
        val ticks = hitstopTicks[entity] ?: return false
        if (!RiposteSettings.main.hitstop || ticks <= 1) hitstopTicks.remove(entity)
        else hitstopTicks[entity] = ticks - 1
        return RiposteSettings.main.hitstop
    }

    fun tick(player: ServerPlayer) {
        ServerFinishers.tick(player)
        val state = states[player] ?: return
        val tick = player.level().gameTime
        if (state.fallSpeedUntil != 0L && tick >= state.fallSpeedUntil) {
            state.fallSpeedUntil = 0
            player.getAttribute(Attributes.MOVEMENT_SPEED)?.removeModifier(fallSpeedId)
        }
        if (state.attackSpeedUntil != 0L && tick >= state.attackSpeedUntil) {
            state.attackSpeedUntil = 0
            player.getAttribute(Attributes.ATTACK_SPEED)?.removeModifier(shulkerSpeedId)
        }
    }

    private fun deflect(projectile: Projectile, player: ServerPlayer) {
        val look = player.lookAngle
        val position = player.eyePosition.add(look)
        val velocity = look.scale(projectile.deltaMovement.length().coerceAtLeast(1.5))
        projectile.setOwner(player)
        projectile.setPos(position)
        projectile.deltaMovement = velocity
        projectile.needsSync = true
        if (projectile is AbstractArrow) {
            // Arrow collision can reverse velocity after the canceled damage call returns.
            val server = player.level().server
            server.schedule(TickTask(server.tickCount) {
                if (!projectile.isRemoved && projectile.owner === player && projectile.deltaMovement.dot(velocity) <= 0.0) {
                    projectile.setPos(position)
                    projectile.deltaMovement = velocity
                    projectile.needsSync = true
                }
            })
        }
    }

    private fun knockBack(target: LivingEntity, player: ServerPlayer, strength: Double, source: DamageSource, amount: Float) {
        if (strength <= 0.0 || preventsKnockback(target)) return
        val x = player.x - target.x
        val z = player.z - target.z
        if (!RiposteSettings.main.enforceKnockback) {
            target.knockback(strength, x, z, source, amount)
            return
        }
        val direction = Vec3(x, 0.0, z).normalize().scale(strength)
        val current = target.deltaMovement
        val vertical = if (target.onGround()) minOf(0.4, current.y / 2.0 + strength) else current.y
        target.setDeltaMovement(current.x / 2.0 - direction.x, vertical, current.z / 2.0 - direction.z)
        target.needsSync = true
    }

    private fun cooldown(player: ServerPlayer): Long {
        val config = RiposteSettings.main
        val accessories = config.accessories
        var rate = 1.0
        if (equipped(player, Accessory.IRON_GUARD)) rate += accessories.ironGuard.rechargeRate
        if (equipped(player, Accessory.VOID_GUARD)) rate += accessories.voidGuard.rechargeRate
        if (equipped(player, Accessory.COPPER_GUARD)) rate += accessories.copperGuard.rechargeRate
        if (equipped(player, Accessory.NEURAL_LINK)) rate *= accessories.neuralLink.rechargeMultiplier
        return (config.parryCooldownMs / rate.coerceAtLeast(0.01)).toLong()
    }

    private fun equipped(player: ServerPlayer, accessory: Accessory): Boolean =
        TrinketsApi.getAttachment(player).isEquipped(item(accessory), false)

    private fun item(accessory: Accessory) = BuiltInRegistries.ITEM.getOrThrow(accessory.key).value()

    fun animate(player: ServerPlayer, clip: String, track: FinisherCameraTrack? = null, targetId: Int = -1, heavy: Boolean = false) =
        sendAnimation(player, CombatAnimation(player.id, clip, track, targetId, heavy))

    private fun now(): Long = System.nanoTime() / 1_000_000
}
