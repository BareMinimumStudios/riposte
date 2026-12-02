package nel.riposte.client.mixin;

import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererInvoker {
    @Accessor("postProcessor")
    PostEffectProcessor riposte$getPostProcessor();

    @Invoker("loadPostProcessor")
    void invokeLoadPostProcessor(Identifier id);
}