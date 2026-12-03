package nel.riposte

import eu.pb4.trinkets.api.TrinketsApi
import nel.riposte.combat.ParryTiming
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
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
    }

    private val states = WeakHashMap<ServerPlayer, State>()
    private val shulkerSpeedId = Identifier.fromNamespaceAndPath("riposte", "shulker_attack_speed")

    fun begin(player: ServerPlayer): Boolean {
        val config = RiposteSettings.main
        if (!player.isAlive || player.isSpectator || (!config.allowParryWhileUsingItem && player.isUsingItem)) return false
        val state = states.getOrPut(player, ::State)
        val now = now()
        if (!state.timing.canBegin(now, cooldown(player))) return false
        state.timing.begin(now)
        state.counterTarget = null
        return true
    }

    fun preventsDamage(player: ServerPlayer, source: DamageSource): Boolean {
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
        val projectile = source.`is`(DamageTypeTags.IS_PROJECTILE)
        val permitted = when {
            voidGuard -> true
            falling -> copperGuard || equipped(player, Accessory.LEATHER_SOCK)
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
        if (attacker != null && !projectile && attacker === source.directEntity) {
            val strength = config.parryKnockback *
                if (ironGuard) config.accessories.ironGuard.knockbackMultiplier else 1.0
            knockBack(attacker, player, strength, player.damageSources().playerAttack(player), 0f)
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
        return true
    }

    fun onDamageDealt(target: LivingEntity, source: DamageSource, amount: Float) {
        val config = RiposteSettings.main
        if (!config.kickCombo || amount <= 0f) return
        val player = source.entity as? ServerPlayer ?: return
        if (source.directEntity !== player) return
        val state = states[player] ?: return
        if (state.counterTarget != target.uuid || now() > state.counterUntil) return

        state.counterTarget = null
        if (equipped(player, Accessory.SHULKER_HEAD_PLATE)) {
            val settings = config.accessories.shulkerHeadPlate
            state.attackSpeedUntil = player.level().gameTime + settings.attackSpeedDurationTicks
            player.getAttribute(Attributes.ATTACK_SPEED)?.addOrUpdateTransientModifier(
                AttributeModifier(shulkerSpeedId, settings.attackSpeedBoost, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
            )
        }
        knockBack(target, player, config.parryKnockback * config.kickComboKnockbackMultiplier, source, amount)
        player.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1f, 1f)
    }

    fun tick(player: ServerPlayer) {
        val state = states[player] ?: return
        if (state.attackSpeedUntil != 0L && player.level().gameTime >= state.attackSpeedUntil) {
            state.attackSpeedUntil = 0
            player.getAttribute(Attributes.ATTACK_SPEED)?.removeModifier(shulkerSpeedId)
        }
    }

    private fun knockBack(target: LivingEntity, player: ServerPlayer, strength: Double, source: DamageSource, amount: Float) {
        if (strength <= 0.0) return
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

    private fun now(): Long = System.nanoTime() / 1_000_000
}
