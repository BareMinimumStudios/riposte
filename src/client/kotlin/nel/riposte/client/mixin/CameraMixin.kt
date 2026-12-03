package nel.riposte.client.mixin

import nel.riposte.FinisherData
import nel.riposte.ParryCameraMotion
import nel.riposte.ParryData
import nel.riposte.client.RiposteClient
import net.minecraft.client.MinecraftClient
import net.minecraft.client.render.Camera
import net.minecraft.entity.Entity
import net.minecraft.world.BlockView
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(Camera::class)
abstract class CameraMixin {
    @Shadow
    protected abstract fun moveBy(x: Float, y: Float, z: Float)

    @Shadow
    protected abstract fun setRotation(yaw: Float, pitch: Float)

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
        val playback = RiposteClient.getAnimationContainer(player)
        val track = finisher.finisherCameraTrack
        if (track != null && playback?.isActive == true) {
            val head = if (!thirdPerson && track.trackHead) {
                playback.getBone("head")
            } else null
            val offset = track.sample(playback.animationTicks - (playback.animationData?.partialTick ?: 0f) + tickDelta, !thirdPerson, config,
                Math.toDegrees(head?.rotX?.toDouble() ?: 0.0).toFloat(),
                Math.toDegrees(head?.rotY?.toDouble() ?: 0.0).toFloat())
            moveBy(offset.z, offset.y, offset.x)
            setRotation(camera.yaw + offset.yaw, camera.pitch + offset.pitch)
            return
        }

        val data = player as ParryData
        val offset = ParryCameraMotion.sample(
            data.successfulParryTimestamp, System.currentTimeMillis(), RiposteClient.lastParryWasFall, config,
        ) ?: return
        moveBy(offset.z, offset.y, offset.x)
        setRotation(camera.yaw + offset.yaw, camera.pitch + offset.pitch)
    }
}
