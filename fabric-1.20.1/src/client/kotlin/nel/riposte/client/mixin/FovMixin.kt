package nel.riposte.client.mixin

import nel.riposte.ParryData
import nel.riposte.client.RiposteClient
import net.minecraft.client.MinecraftClient
import net.minecraft.client.render.Camera
import net.minecraft.client.render.GameRenderer
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

@Mixin(GameRenderer::class)
abstract class FovMixin {
    @Inject(method = ["getFov"], at = [At("RETURN")], cancellable = true)
    private fun `riposte$applyParryFovPunch`(
        camera: Camera, tickDelta: Float, changingFov: Boolean, cir: CallbackInfoReturnable<Double>
    ) {
        val player = MinecraftClient.getInstance().player ?: return
        val config = RiposteClient.CLIENT_CONFIG
        if (!config.fovChange || camera.focusedEntity !== player) return

        val elapsed = System.currentTimeMillis() - (player as ParryData).successfulParryTimestamp
        val duration = config.fovDurationMs
        if (elapsed !in 0L until duration.toLong()) return

        val snap = 40f
        val intensity = if (elapsed <= snap) {
            sin(elapsed / snap * (PI / 2)).toFloat()
        } else {
            val progress = (elapsed - snap) / (duration - snap)
            (1f - progress).toDouble().pow(3).toFloat()
        }
        cir.returnValue = cir.returnValue + config.fovZoom * intensity
    }
}
