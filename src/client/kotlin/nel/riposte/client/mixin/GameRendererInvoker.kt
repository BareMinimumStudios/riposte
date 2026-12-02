package nel.riposte.client.mixin

import net.minecraft.client.gl.PostEffectProcessor
import net.minecraft.client.render.GameRenderer
import net.minecraft.util.Identifier
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.gen.Accessor
import org.spongepowered.asm.mixin.gen.Invoker

@Mixin(GameRenderer::class)
interface GameRendererInvoker {
    @Accessor("postProcessor")
    fun `riposte$getPostProcessor`(): PostEffectProcessor?

    @Invoker("loadPostProcessor")
    fun invokeLoadPostProcessor(id: Identifier)
}