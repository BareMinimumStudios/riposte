package nel.riposte.client.mixin

import nel.riposte.FinisherData
import nel.riposte.client.RiposteClient
import net.minecraft.client.MinecraftClient
import net.minecraft.client.Mouse
import net.minecraft.entity.Entity
import net.minecraft.util.math.MathHelper
import net.minecraft.util.math.Vec3d
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Unique
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import kotlin.math.atan2
import kotlin.math.hypot

@Mixin(Mouse::class)
abstract class MouseMixin {
    @Unique private var riposteSmoothYaw = 0f
    @Unique private var riposteSmoothPitch = 0f
    @Unique private var riposteHasTarget = false

    @Inject(method = ["updateMouse"], at = [At("HEAD")], cancellable = true)
    private fun `riposte$smoothCameraPan`(ci: CallbackInfo) {
        val client = MinecraftClient.getInstance()
        val player = client.player ?: return
        val world = client.world ?: return
        val config = RiposteClient.CLIENT_CONFIG.addons.finishers
        if (!config.cameraLock) {
            riposteHasTarget = false
            return
        }

        val data = player as FinisherData
        val now = System.currentTimeMillis()
        val duration = config.cameraCenterPanningDurationMs.coerceAtLeast(1).toFloat()
        if (data.isExecutingFinisher) {
            ci.cancel()
            val target = world.getEntityById(data.finisherTargetId)
            if (target == null || RiposteClient.finisherStartTime == 0L) {
                riposteHasTarget = false
                return
            }
            val tickDelta = client.tickDelta.toDouble()
            val direction = riposteEyePosition(target, tickDelta).subtract(riposteEyePosition(player, tickDelta))
            val yaw = Math.toDegrees(atan2(-direction.x, direction.z)).toFloat()
            val pitch = Math.toDegrees(atan2(-direction.y, hypot(direction.x, direction.z))).toFloat()
            riposteSmoothYaw = if (riposteHasTarget) MathHelper.lerpAngleDegrees(0.04f, riposteSmoothYaw, yaw) else yaw
            riposteSmoothPitch = if (riposteHasTarget) MathHelper.lerpAngleDegrees(0.04f, riposteSmoothPitch, pitch) else pitch
            riposteHasTarget = true

            val ease = riposteEase(now - RiposteClient.finisherStartTime, duration)
            player.yaw = MathHelper.lerpAngleDegrees(ease, RiposteClient.originalYaw, riposteSmoothYaw)
            player.pitch = MathHelper.lerp(ease, RiposteClient.originalPitch, riposteSmoothPitch)
            player.prevYaw = player.yaw
            player.prevPitch = player.pitch
            return
        }

        riposteHasTarget = false
        if (RiposteClient.finisherEndTime <= 0) return
        val elapsed = now - RiposteClient.finisherEndTime
        if (elapsed > duration) {
            RiposteClient.finisherEndTime = 0
            return
        }
        ci.cancel()
        val ease = riposteEase(elapsed, duration)
        player.yaw = MathHelper.lerpAngleDegrees(ease, RiposteClient.lockedYaw, RiposteClient.originalYaw)
        player.pitch = MathHelper.lerp(ease, RiposteClient.lockedPitch, RiposteClient.originalPitch)
        player.prevYaw = player.yaw
        player.prevPitch = player.pitch
    }

    @Unique
    private fun riposteEyePosition(entity: Entity, delta: Double): Vec3d = Vec3d(
        MathHelper.lerp(delta, entity.prevX, entity.x),
        MathHelper.lerp(delta, entity.prevY, entity.y) + entity.getEyeHeight(entity.pose),
        MathHelper.lerp(delta, entity.prevZ, entity.z),
    )

    @Unique
    private fun riposteEase(elapsed: Long, duration: Float): Float {
        val t = (elapsed / duration).coerceIn(0f, 1f)
        return t * t * t * (t * (t * 6 - 15) + 10)
    }
}
