package nel.riposte

import nel.riposte.client.config.RiposteClientConfig
import java.util.Random
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

data class FinisherCameraCue(
    val tick: Int,
    val action: String,
    val amount: Float,
    val x: Float,
    val y: Float,
    val z: Float,
)

data class FinisherCameraOffset(
    val pitch: Float,
    val yaw: Float,
    val x: Float,
    val y: Float,
    val z: Float,
)

/** Samples the finisher timeline against animation time, independent of the render frame rate. */
class FinisherCameraTrack(
    val duration: Int,
    val trackHead: Boolean,
    val cues: List<FinisherCameraCue>,
) {
    fun sample(
        animationTick: Float,
        firstPerson: Boolean,
        config: RiposteClientConfig,
        headPitch: Float = 0f,
        headYaw: Float = 0f,
    ): FinisherCameraOffset {
        var pitch = 0f
        var yaw = 0f
        var x = 0f
        var y = 0f
        var z = 0f
        if (!animationTick.isFinite() || animationTick < 0f || animationTick >= duration) {
            return FinisherCameraOffset(pitch, yaw, x, y, z)
        }

        val recoil = cues.lastOrNull { it.action == "camera_recoil" && it.tick <= animationTick }
        if (recoil != null) {
            val milliseconds = (animationTick - recoil.tick) * 50f
            if (config.cameraRecoil && config.recoilDurationMs > 0 && milliseconds < config.recoilDurationMs) {
                val fade = 1f - milliseconds / config.recoilDurationMs
                val strength = config.recoilIntensity * fade * fade * fade
                val direction = Random(recoil.tick.toLong()).nextDouble() * Math.PI * 2.0
                pitch += sin(direction).toFloat() * strength
                yaw += cos(direction).toFloat() * strength
            }
            if (config.cameraShake && milliseconds < 250f) {
                val fade = 1f - milliseconds / 250f
                val noiseX = (sin(milliseconds * 0.1) * cos(milliseconds * 0.05)).toFloat()
                val noiseY = (cos(milliseconds * 0.13) * sin(milliseconds * 0.07)).toFloat()
                pitch += noiseX * config.shakeIntensity * fade * 3f
                yaw += noiseY * config.shakeIntensity * fade * 3f
                x += noiseX * config.cameraWalkAmplitude * fade
                y += noiseY * config.cameraWalkAmplitude * fade
                z -= config.cameraPushback * fade
            }
        }

        if (firstPerson) {
            if (trackHead) {
                val weight = 1f - 0.92f.pow(animationTick * 3f)
                pitch += headPitch * weight
                yaw += headYaw * weight
            }
            for (cue in cues) {
                val elapsed = animationTick - cue.tick
                if (elapsed < 0f) break
                val frames = elapsed * 3f
                when (cue.action) {
                    "camera_shake" -> if (config.cameraShake) {
                        val amplitude = cue.amount * config.shakeIntensity * 0.8f.pow(frames) * 0.5f
                        pitch += sin(frames * 1.73f + cue.tick) * amplitude
                        yaw += cos(frames * 1.37f + cue.tick) * amplitude
                    }
                    "camera_pitch" -> pitch += cue.amount * 0.9f.pow(frames)
                    "camera_yaw" -> yaw += cue.amount * 0.9f.pow(frames)
                    "camera_move" -> {
                        val fade = 0.85f.pow(frames)
                        x += cue.x * fade
                        y += cue.y * fade
                        z += cue.z * fade
                    }
                }
            }
        }
        return FinisherCameraOffset(pitch, yaw, x, y, z)
    }

    companion object {
        const val MAX_CUES = 256

        fun from(definition: FinisherDefinition): FinisherCameraTrack {
            val cues = definition.timeline.orEmpty().asSequence()
                .filter { it.action in actions && it.tick in 0 until definition.total_duration_ticks }
                .map { FinisherCameraCue(it.tick, requireNotNull(it.action), it.amount, it.x_offset, it.y_offset, it.z_offset) }
                .sortedBy { it.tick }.take(MAX_CUES).toList()
            return FinisherCameraTrack(definition.total_duration_ticks, !definition.disable_head_tracking, cues)
        }

        private val actions = setOf("camera_recoil", "camera_shake", "camera_pitch", "camera_yaw", "camera_move")
    }
}
