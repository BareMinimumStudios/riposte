package nel.riposte.client.render

import net.minecraft.client.model.ModelPart
import net.minecraft.client.render.entity.model.PlayerEntityModel
import net.minecraft.util.math.MathHelper
import java.util.WeakHashMap
import kotlin.math.PI
import kotlin.math.cos

internal object AnimationBlender {
    private val states = WeakHashMap<Any, BlendState>()

    fun apply(player: Any, model: PlayerEntityModel<*>, active: Boolean, now: Long) {
        val state = states.getOrPut(player) { BlendState() }
        val arms = arrayOf(model.rightArm, model.rightSleeve, model.leftArm, model.leftSleeve)
        if (state.active != active) {
            for (i in arms.indices) state.start[i].copyFrom(state.last[i])
            state.startTime = now
            state.active = active
        }
        val elapsed = now - state.startTime
        if (elapsed in 0L until 250L) {
            val progress = (0.5 * (1.0 - cos(PI * elapsed / 250.0))).toFloat()
            for (i in arms.indices) state.start[i].blend(arms[i], progress)
        }
        for (i in arms.indices) state.last[i].capture(arms[i])
    }

    private class BlendState {
        var active = false
        var startTime = Long.MIN_VALUE
        val start = Array(4) { Pose() }
        val last = Array(4) { Pose() }
    }

    private class Pose {
        var pitch = 0f
        var yaw = 0f
        var roll = 0f
        var x = 0f
        var y = 0f
        var z = 0f

        fun capture(part: ModelPart) {
            pitch = part.pitch
            yaw = part.yaw
            roll = part.roll
            x = part.pivotX
            y = part.pivotY
            z = part.pivotZ
        }

        fun copyFrom(other: Pose) {
            pitch = other.pitch
            yaw = other.yaw
            roll = other.roll
            x = other.x
            y = other.y
            z = other.z
        }

        fun blend(part: ModelPart, progress: Float) {
            part.pitch = lerpAngle(pitch, part.pitch, progress)
            part.yaw = lerpAngle(yaw, part.yaw, progress)
            part.roll = lerpAngle(roll, part.roll, progress)
            part.pivotX = MathHelper.lerp(progress, x, part.pivotX)
            part.pivotY = MathHelper.lerp(progress, y, part.pivotY)
            part.pivotZ = MathHelper.lerp(progress, z, part.pivotZ)
        }

        private fun lerpAngle(start: Float, end: Float, progress: Float): Float {
            val pi = PI.toFloat()
            val turn = pi * 2
            var delta = (end - start) % turn
            if (delta < -pi) delta += turn
            if (delta >= pi) delta -= turn
            return start + progress * delta
        }
    }
}
