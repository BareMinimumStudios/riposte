package nel.riposte.client.mixin

import net.minecraft.client.render.GameRenderer
import net.minecraft.util.Identifier
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.gen.Invoker

@Mixin(GameRenderer::class)
interface GameRendererInvoker {
    @Invoker("loadPostProcessor")
    fun invokeLoadPostProcessor(id: Identifier)
}