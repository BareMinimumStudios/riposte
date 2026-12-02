package nel.riposte.client.mixin

import nel.riposte.ParryCameraMotion
import nel.riposte.ParryData
import nel.riposte.client.RiposteClient
import net.minecraft.client.MinecraftClient
import net.minecraft.client.render.Camera
import net.minecraft.client.render.GameRenderer
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

@Mixin(GameRenderer::class)
abstract class FovMixin {
    @Inject(
        method = ["getFov"],
        at = [At("RETURN")],
        cancellable = true
    )
    private fun `riposte$applyParryFovPunch`(
        camera: Camera?,
        tickDelta: Float,
        changingFov: Boolean,
        cir: CallbackInfoReturnable<kotlin.Double?>
    ) {
        val client = MinecraftClient.getInstance()
        val player = client.player ?: return
        if (camera?.focusedEntity !== player) return

        val elapsed = System.currentTimeMillis() - (player as ParryData).successfulParryTimestamp
        val offset = ParryCameraMotion.fovOffset(elapsed, RiposteClient.CLIENT_CONFIG) ?: return
        cir.returnValue = cir.returnValue!! + offset
    }
}
