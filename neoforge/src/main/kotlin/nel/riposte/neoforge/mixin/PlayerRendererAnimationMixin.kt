package nel.riposte.neoforge.mixin

import com.mojang.blaze3d.vertex.PoseStack
import nel.riposte.neoforge.NeoForgeParryClient
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.entity.player.PlayerRenderer
import net.minecraft.util.Mth
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(PlayerRenderer::class)
abstract class PlayerRendererAnimationMixin {
    @Inject(method = ["render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"], at = [At("HEAD")])
    private fun riposteFollowHeadYaw(
        player: AbstractClientPlayer,
        yaw: Float,
        partialTick: Float,
        pose: PoseStack,
        buffers: MultiBufferSource,
        light: Int,
        callback: CallbackInfo,
    ) {
        if (NeoForgeParryClient.activeAnimation(player) == null) return
        val viewYaw = Mth.rotLerp(partialTick, player.yRotO, player.yRot)
        player.yBodyRot = viewYaw
        player.yBodyRotO = viewYaw
        player.yHeadRot = viewYaw
        player.yHeadRotO = viewYaw
    }
}
