package nel.riposte.neoforge

import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.util.Mth
import kotlin.math.atan2

internal class FinisherLook {
    private data class Angles(val yaw: Float, val pitch: Float) {
        fun interpolate(to: Angles, fraction: Float) =
            Angles(Mth.rotLerp(fraction, yaw, to.yaw), Mth.lerp(fraction, pitch, to.pitch))
    }

    private data class Lock(val targetId: Int, val deadline: Int, val start: Long, val original: Angles)
    private data class Return(val start: Long, val from: Angles, val to: Angles)
    private var lock: Lock? = null
    private var returning: Return? = null
    private var lookedAt: Angles? = null

    fun start(player: AbstractClientPlayer, targetId: Int, duration: Int, time: Long) {
        lock = Lock(targetId, player.tickCount + duration + 2, time, Angles(player.yRot, player.xRot))
        returning = null
        lookedAt = null
    }

    fun finish(player: AbstractClientPlayer, time: Long) {
        val active = lock ?: return
        if (lookedAt != null) returning = Return(time, Angles(player.yRot, player.xRot), active.original)
        lock = null
        lookedAt = null
    }

    fun clear() {
        lock = null
        returning = null
        lookedAt = null
    }

    fun update(player: AbstractClientPlayer, enabled: Boolean, duration: Long, time: Long, partial: Float): Boolean {
        if (!enabled) {
            clear()
            return false
        }
        val active = lock
        if (active != null) {
            val target = player.level().getEntity(active.targetId)
            if (target == null || player.tickCount >= active.deadline) {
                finish(player, time)
            } else {
                val direction = target.getEyePosition(partial).subtract(player.getEyePosition(partial))
                val aim = Angles(
                    Math.toDegrees(atan2(-direction.x, direction.z)).toFloat(),
                    Math.toDegrees(atan2(-direction.y, direction.horizontalDistance())).toFloat(),
                )
                val smoothed = lookedAt?.interpolate(aim, 0.04f) ?: aim
                lookedAt = smoothed
                val result = active.original.interpolate(smoothed, ease(time - active.start, duration))
                player.yRot = result.yaw
                player.xRot = result.pitch
                return true
            }
        }
        val back = returning ?: return false
        val fraction = ease(time - back.start, duration)
        val result = back.from.interpolate(back.to, fraction)
        player.yRot = result.yaw
        player.xRot = result.pitch
        if (fraction >= 1f) returning = null
        return true
    }

    private fun ease(elapsed: Long, duration: Long): Float {
        val t = (elapsed.toFloat() / duration.coerceAtLeast(1L)).coerceIn(0f, 1f)
        return t * t * t * (t * (t * 6f - 15f) + 10f)
    }
}
