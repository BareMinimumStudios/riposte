package nel.riposte.neoforge.mixin

import nel.riposte.neoforge.NeoForgeParryClient
import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.BlockGetter
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(Camera::class)
abstract class FinisherCameraMixin {
    @Shadow protected abstract fun move(forward: Float, up: Float, right: Float)

    @Shadow protected abstract fun setRotation(yaw: Float, pitch: Float, roll: Float)

    @Inject(method = ["setup"], at = [At("TAIL")])
    private fun riposteApplyCameraOffset(
        level: BlockGetter,
        entity: Entity,
        thirdPerson: Boolean,
        mirrored: Boolean,
        partialTick: Float,
        callback: CallbackInfo,
    ) {
        val player = Minecraft.getInstance().player ?: return
        if (entity !== player) return
        val offset = NeoForgeParryClient.cameraOffset(player, partialTick, !thirdPerson) ?: return
        val camera = this as Any as Camera
        move(offset.z, offset.y, offset.x)
        setRotation(camera.yRot + offset.yaw, camera.xRot + offset.pitch, camera.roll)
    }
}
