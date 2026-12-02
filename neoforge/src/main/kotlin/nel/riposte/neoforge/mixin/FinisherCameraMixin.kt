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

    @Inject(method = ["setup"], at = [At("TAIL")])
    private fun riposteMoveFinisherCamera(
        level: BlockGetter,
        entity: Entity,
        thirdPerson: Boolean,
        mirrored: Boolean,
        partialTick: Float,
        callback: CallbackInfo,
    ) {
        if (entity !== Minecraft.getInstance().player) return
        val movement = NeoForgeParryClient.cameraMovement(!thirdPerson, partialTick)
        if (movement != null) move(movement.z, movement.y, movement.x)
    }
}
