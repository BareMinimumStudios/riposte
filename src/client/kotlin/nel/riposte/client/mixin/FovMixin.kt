package nel.riposte.client.mixin

import kotlin.math.pow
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

        if (RiposteClient.CLIENT_CONFIG.fovChange) {
            val data: ParryData = player as ParryData
            val timeSince: kotlin.Long = java.lang.System.currentTimeMillis() - data.successfulParryTimestamp
            val totalDuration: Int = RiposteClient.CLIENT_CONFIG.fovDurationMs

            if (timeSince in 0L until totalDuration.toLong()) {
                val intensity: Float
                val snapTime = 40.0f

                if (timeSince <= snapTime) {
                    intensity = kotlin.math.sin((timeSince / snapTime) * (java.lang.Math.PI / 2.0)).toFloat()
                } else {
                    val progress = (timeSince - snapTime) / (totalDuration - snapTime)
                    intensity = (1.0f - progress).toDouble().pow(3.0).toFloat()
                }

                val currentFov: kotlin.Double = cir.getReturnValue()!!
                cir.setReturnValue(currentFov + (RiposteClient.CLIENT_CONFIG.fovZoom * intensity))
            }
        }
    }
}