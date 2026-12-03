package nel.riposte.neoforge.mixin

import nel.riposte.neoforge.NeoForgeParryClient
import net.minecraft.client.MouseHandler
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(MouseHandler::class)
abstract class FinisherMouseMixin {
    @Shadow private var accumulatedDX = 0.0
    @Shadow private var accumulatedDY = 0.0

    @Inject(method = ["turnPlayer"], at = [At("HEAD")], cancellable = true)
    private fun riposteLockFinisherLook(delta: Double, callback: CallbackInfo) {
        if (!NeoForgeParryClient.updateFinisherLook()) return
        accumulatedDX = 0.0
        accumulatedDY = 0.0
        callback.cancel()
    }
}
