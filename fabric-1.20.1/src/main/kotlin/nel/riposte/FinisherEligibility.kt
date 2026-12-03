package nel.riposte

import net.minecraft.entity.LivingEntity
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.registry.Registries

object FinisherEligibility {
    const val RANGE: Double = 6.0
    const val REQUIRED_GAUGE: Float = 100.0f
    private const val MIN_VIEW_DOT = 0.35

    @JvmStatic
    fun canTarget(player: PlayerEntity, target: LivingEntity): Boolean {
        if (!player.isAlive() || player.isSpectator() || target === player || !target.isAlive() || target.isSpectator() || player.squaredDistanceTo(
                target
            ) > RANGE * RANGE || !player.canSee(target)
        ) {
            return false
        }

        val direction = target.getBoundingBox().getCenter().subtract(player.getEyePos()).normalize()
        if (player.getRotationVec(1.0f).dotProduct(direction) < MIN_VIEW_DOT) {
            return false
        }

        val config = Riposte.CONFIG.addons.finishers
        val entityId = Registries.ENTITY_TYPE.getId(target.getType()).toString()
        return config.isFinisherAllowedFor(entityId)
                && target.getMaxHealth() > 0 && config.isHealthEligible(target.getHealth() / target.getMaxHealth() * 100.0f)
    }
}
