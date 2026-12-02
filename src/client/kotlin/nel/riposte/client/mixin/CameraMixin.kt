package nel.riposte.client.mixin

import dev.kosmx.playerAnim.api.TransformType
import dev.kosmx.playerAnim.core.util.Vec3f
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer
import java.util.Random
import kotlin.math.pow
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.cos
import nel.riposte.FinisherData
import nel.riposte.FinisherCameraTrack
import nel.riposte.FinisherDefinition
import nel.riposte.FinisherLoader
import nel.riposte.ParryData
import nel.riposte.client.RiposteClient
import net.minecraft.client.MinecraftClient
import net.minecraft.client.render.Camera
import net.minecraft.entity.Entity
import net.minecraft.world.BlockView
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.Unique
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(Camera::class)
abstract class CameraMixin {
    @Shadow
    protected abstract fun moveBy(x: Float, y: Float, z: Float)

    @Shadow
    protected abstract fun setRotation(yaw: Float, pitch: Float)

    @Unique private var riposteCameraDefinition: FinisherDefinition? = null
    @Unique private var riposteCameraTrack: FinisherCameraTrack? = null

    @Inject(method = ["update"], at = [At("TAIL")])
    private fun `riposte$applyEssenceOfParryCamera`(
        area: BlockView?,
        focusedEntity: Entity?,
        thirdPerson: Boolean,
        inverseView: Boolean,
        tickDelta: Float,
        ci: CallbackInfo?
    ) {
        val player = MinecraftClient.getInstance().player ?: return
        if (focusedEntity !== player) return
        val camera = this as Any as Camera
        val config = RiposteClient.CLIENT_CONFIG
        val finisher = player as FinisherData
        val playback = RiposteClient.getAnimationContainer(player)?.animation as? KeyframeAnimationPlayer
        val definition = if (finisher.isExecutingFinisher) FinisherLoader.getFinisherById(finisher.activeFinisherId) else null
        if (definition !== riposteCameraDefinition) {
            riposteCameraDefinition = definition
            riposteCameraTrack = definition?.let(FinisherCameraTrack::from)
        }
        val track = riposteCameraTrack
        if (track != null && playback?.isActive == true) {
            val head = if (!thirdPerson && track.trackHead) {
                playback.get3DTransform("head", TransformType.ROTATION, tickDelta, Vec3f(0f, 0f, 0f))
            } else null
            val offset = track.sample(playback.currentTick + tickDelta, !thirdPerson, config,
                Math.toDegrees(head?.x?.toDouble() ?: 0.0).toFloat(),
                Math.toDegrees(head?.y?.toDouble() ?: 0.0).toFloat())
            moveBy(offset.z, offset.y, offset.x)
            setRotation(camera.yaw + offset.yaw, camera.pitch + offset.pitch)
            return
        }

        val data = player as ParryData
        val timeSince = System.currentTimeMillis() - data.successfulParryTimestamp
        if (timeSince < 0L) return

        var finalPitchOffset = 0f
        var finalYawOffset = 0f

        var forwardMove = 0f
        var upMove = 0f
        var rightMove = 0f

        if (RiposteClient.CLIENT_CONFIG.cameraRecoil && timeSince < RiposteClient.CLIENT_CONFIG.recoilDurationMs) {
            val progress: Float = timeSince.toFloat() / RiposteClient.CLIENT_CONFIG.recoilDurationMs
            val ease = (1.0 - progress).pow(3.0).toFloat()

            if (RiposteClient.lastParryWasFall) {
                finalPitchOffset += RiposteClient.CLIENT_CONFIG.recoilIntensity * ease
            } else {
                val rand =
                    Random(data.successfulParryTimestamp)
                val angle = rand.nextDouble() * Math.PI * 2.0

                val yawDir = cos(angle).toFloat()
                val pitchDir = sin(angle).toFloat()

                finalYawOffset += yawDir * RiposteClient.CLIENT_CONFIG.recoilIntensity * ease
                finalPitchOffset += pitchDir * RiposteClient.CLIENT_CONFIG.recoilIntensity * ease
            }
        }

        if (RiposteClient.CLIENT_CONFIG.cameraShake && timeSince < 250 && !RiposteClient.lastParryWasFall) {
            val progress = timeSince.toFloat() / 250f
            val fade = max(0.0f, 1.0f - progress)

            val noiseX = (sin(timeSince * 0.1) * cos(timeSince * 0.05)).toFloat()
            val noiseY = (cos(timeSince * 0.13) * sin(timeSince * 0.07)).toFloat()

            finalPitchOffset += noiseX * RiposteClient.CLIENT_CONFIG.shakeIntensity * fade * 3.0f
            finalYawOffset += noiseY * RiposteClient.CLIENT_CONFIG.shakeIntensity * fade * 3.0f

            rightMove = noiseX * RiposteClient.CLIENT_CONFIG.cameraWalkAmplitude * fade
            upMove = noiseY * RiposteClient.CLIENT_CONFIG.cameraWalkAmplitude * fade

            forwardMove = -RiposteClient.CLIENT_CONFIG.cameraPushback * fade
        }

        if (RiposteClient.CLIENT_CONFIG.parryFallCameraFlow && RiposteClient.lastParryWasFall && timeSince < 1000) {
            val progress = timeSince.toFloat() / 1000f
            val ease = (1.0 - progress).pow(3.0).toFloat()
            upMove -= 0.75f * ease
        }

        this.moveBy(forwardMove, upMove, rightMove)
        this.setRotation(camera.yaw + finalYawOffset, camera.pitch + finalPitchOffset)
    }
}