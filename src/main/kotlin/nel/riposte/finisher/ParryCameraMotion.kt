package nel.riposte

import nel.riposte.client.config.RiposteClientConfig
import java.util.Random
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

object ParryCameraMotion {
    fun sample(start: Long, now: Long, fall: Boolean, config: RiposteClientConfig): FinisherCameraOffset? {
        val elapsed = now - start
        if (elapsed < 0) return null

        val recoil = config.cameraRecoil && elapsed < config.recoilDurationMs
        val shake = config.cameraShake && !fall && elapsed < 250L
        val fallMotion = config.parryFallCameraFlow && fall && elapsed < 1000L
        if (!recoil && !shake && !fallMotion) return null

        var pitch = 0f
        var yaw = 0f
        var x = 0f
        var y = 0f
        var z = 0f

        if (recoil) {
            val progress = elapsed.toFloat() / config.recoilDurationMs
            val ease = (1.0 - progress).pow(3.0).toFloat()
            if (fall) {
                pitch += config.recoilIntensity * ease
            } else {
                val angle = Random(start).nextDouble() * Math.PI * 2.0
                yaw += cos(angle).toFloat() * config.recoilIntensity * ease
                pitch += sin(angle).toFloat() * config.recoilIntensity * ease
            }
        }

        if (shake) {
            val fade = 1f - elapsed.toFloat() / 250f
            val noiseX = (sin(elapsed * 0.1) * cos(elapsed * 0.05)).toFloat()
            val noiseY = (cos(elapsed * 0.13) * sin(elapsed * 0.07)).toFloat()
            pitch += noiseX * config.shakeIntensity * fade * 3f
            yaw += noiseY * config.shakeIntensity * fade * 3f
            x = noiseX * config.cameraWalkAmplitude * fade
            y = noiseY * config.cameraWalkAmplitude * fade
            z = -config.cameraPushback * fade
        }

        if (fallMotion) {
            val ease = (1.0 - elapsed.toFloat() / 1000f).pow(3.0).toFloat()
            y -= 0.75f * ease
        }

        return FinisherCameraOffset(pitch, yaw, x, y, z)
    }
}
