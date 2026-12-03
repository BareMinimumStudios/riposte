package nel.riposte.mixin

import nel.riposte.CombatAnimationPlayer
import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(Camera::class)
abstract class CombatCameraMixin {
    @Shadow protected abstract fun move(forward: Float, up: Float, right: Float)

    @Shadow protected abstract fun setRotation(yaw: Float, pitch: Float)

    @Inject(method = ["alignWithEntity"], at = [At("HEAD")])
    private fun riposteAimCamera(partialTick: Float, callback: CallbackInfo) {
        val player = Minecraft.getInstance().player ?: return
        val camera = this as Any as Camera
        if (camera.entity() === player) CombatAnimationPlayer.updateLook(player, partialTick)
    }

    @Inject(method = ["alignWithEntity"], at = [At("TAIL")])
    private fun riposteOffsetCamera(partialTick: Float, callback: CallbackInfo) {
        val player = Minecraft.getInstance().player ?: return
        val camera = this as Any as Camera
        if (camera.entity() !== player) return
        val offset = CombatAnimationPlayer.cameraOffset(player, partialTick, !camera.isDetached) ?: return
        move(offset.z, offset.y, offset.x)
        setRotation(camera.yRot() + offset.yaw, camera.xRot() + offset.pitch)
    }
}
