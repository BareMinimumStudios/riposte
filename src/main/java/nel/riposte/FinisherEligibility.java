package nel.riposte;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;

public final class FinisherEligibility {
    public static final double RANGE = 6.0;
    public static final float REQUIRED_GAUGE = 100.0f;
    private static final double MIN_VIEW_DOT = 0.35;

    private FinisherEligibility() {}

    public static boolean canTarget(PlayerEntity player, LivingEntity target) {
        if (!player.isAlive() || player.isSpectator() || target == player || !target.isAlive()
                || target.isSpectator() || player.squaredDistanceTo(target) > RANGE * RANGE
                || !player.canSee(target)) {
            return false;
        }

        var direction = target.getBoundingBox().getCenter().subtract(player.getEyePos()).normalize();
        if (player.getRotationVec(1.0f).dotProduct(direction) < MIN_VIEW_DOT) {
            return false;
        }

        var config = Riposte.CONFIG.addons.finishers;
        var entityId = Registries.ENTITY_TYPE.getId(target.getType()).toString();
        return config.isFinisherAllowedFor(entityId)
                && target.getMaxHealth() > 0
                && config.isHealthEligible(target.getHealth() / target.getMaxHealth() * 100.0f);
    }
}
