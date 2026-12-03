package nel.riposte

import dev.emi.trinkets.api.TrinketsApi
import net.minecraft.entity.LivingEntity
import net.minecraft.entity.damage.DamageSource
import net.minecraft.entity.damage.DamageTypes
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.registry.tag.DamageTypeTags
import net.minecraft.util.math.Vec3d
import kotlin.math.min

interface ParryData {
    var parryTimestamp: Long

    var parryCooldownCreditMs: Long

    var successfulParryTimestamp: Long

    var successfulComboTimestamp: Long

    var lastParriedEntityId: Int

    var leatherSockTicks: Int

    fun isParryActive(windowMs: Int): Boolean {
        val timeSinceParry = System.currentTimeMillis() - this.parryTimestamp
        return timeSinceParry >= 0 && timeSinceParry <= windowMs
    }

    fun canParry(cooldownMs: Int): Boolean {
        val player = this as PlayerEntity

        if (!Riposte.CONFIG.allowParryWhileUsingItem && player.isUsingItem()) {
            return false
        }

        return parryCooldownElapsedMs(System.currentTimeMillis()) >= cooldownMs
    }

    fun getCalculatedCooldown(baseCooldownMs: Int): Int {
        val player = this as PlayerEntity
        val component = TrinketsApi.getTrinketComponent(player).orElse(null)
        if (component == null) return baseCooldownMs

        var rate = 1.0
        if (component.isEquipped(Riposte.IRON_GUARD)) rate += Riposte.CONFIG.accessories.ironGuard.rechargeRate
        if (component.isEquipped(Riposte.VOID_GUARD)) rate += Riposte.CONFIG.accessories.voidGuard.rechargeRate
        if (component.isEquipped(Riposte.COPPER_GUARD)) rate += Riposte.CONFIG.accessories.copperGuard.rechargeRate

        if (component.isEquipped(Riposte.NEURAL_LINK)) rate *= Riposte.CONFIG.accessories.neuralLink.rechargeMultiplier

        return (baseCooldownMs / rate).toInt()
    }

    fun getCalculatedWindow(baseWindowMs: Int): Int {
        val player = this as PlayerEntity
        val component = TrinketsApi.getTrinketComponent(player).orElse(null)
        if (component == null) return baseWindowMs

        if (component.isEquipped(Riposte.BLOODLUSTFUL_RING)) {
            return (baseWindowMs * Riposte.CONFIG.accessories.bloodlustfulRing.windowMultiplier).toInt()
        }
        return baseWindowMs
    }

    fun canParryDamageType(source: DamageSource): Boolean {
        val player = this as PlayerEntity
        val component = TrinketsApi.getTrinketComponent(player).orElse(null)
        if (component == null) return false

        if (component.isEquipped(Riposte.VOID_GUARD)) return true

        if (source.isOf(DamageTypes.FALL) && (component.isEquipped(Riposte.LEATHER_SOCK) || component.isEquipped(Riposte.COPPER_GUARD))) return true

        val hasPlate = component.isEquipped(Riposte.IRON_GUARD) || component.isEquipped(Riposte.COPPER_GUARD)
        if (source.isIn(DamageTypeTags.IS_PROJECTILE) && hasPlate) return true
        return source.getAttacker() is LivingEntity && !source.isIn(DamageTypeTags.IS_PROJECTILE) && !source.isIndirect
    }

    fun canParryProjectiles(): Boolean {
        val player = this as PlayerEntity
        val component = TrinketsApi.getTrinketComponent(player).orElse(null)
        if (component == null) return false

        if (component.isEquipped(Riposte.VOID_GUARD)) return true
        return component.isEquipped(Riposte.IRON_GUARD) || component.isEquipped(Riposte.COPPER_GUARD)
    }

    fun parryCooldownElapsedMs(now: Long): Long = now - parryTimestamp + parryCooldownCreditMs

    fun refundParryCooldown(percentage: Float) {
        val currentCooldown = getCalculatedCooldown(Riposte.CONFIG.parryCooldownMs)
        val refundAmount = (currentCooldown * percentage).toLong()
        parryCooldownCreditMs += refundAmount
    }

    fun applyParryKnockback(target: LivingEntity, strength: Double, x: Double, z: Double) {
        if (strength <= 0.0) return
        if (Riposte.CONFIG.enforceKnockback) {
            target.velocityModified = true

            val currentVel = target.getVelocity()
            val kbVec = (Vec3d(x, 0.0, z)).normalize().multiply(strength)

            target.setVelocity(
                currentVel.x / 2.0 - kbVec.x,
                if (target.isOnGround()) min(0.4, currentVel.y / 2.0 + strength) else currentVel.y,
                currentVel.z / 2.0 - kbVec.z
            )
        } else {
            target.takeKnockback(strength, x, z)
        }
    }
}