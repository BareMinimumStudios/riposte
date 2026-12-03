package nel.riposte.mixin

import nel.riposte.LethalParryOutline
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.resources.Identifier
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.ModifyVariable

@Mixin(GameRenderer::class)
abstract class OutlineRendererMixin {
    @ModifyVariable(method = ["preparePostEffects"], at = [At("HEAD")], argsOnly = true)
    private fun riposteUpdateOutline(effects: List<Identifier>): List<Identifier> =
        LethalParryOutline.effects(effects)
}
