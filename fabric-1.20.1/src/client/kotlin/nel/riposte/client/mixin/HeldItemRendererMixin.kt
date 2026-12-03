package nel.riposte.client.mixin

import dev.kosmx.playerAnim.api.TransformType
import dev.kosmx.playerAnim.api.layered.IAnimation
import dev.kosmx.playerAnim.core.util.Vec3f
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess
import nel.riposte.Riposte
import nel.riposte.client.RiposteClient
import nel.riposte.client.compat.FPMCompat
import net.minecraft.client.MinecraftClient
import net.minecraft.client.network.AbstractClientPlayerEntity
import net.minecraft.client.render.VertexConsumerProvider
import net.minecraft.client.render.item.HeldItemRenderer
import net.minecraft.client.util.math.MatrixStack
import net.minecraft.item.ItemStack
import net.minecraft.util.Hand
import net.minecraft.util.Identifier
import net.minecraft.util.math.RotationAxis
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(HeldItemRenderer::class)
abstract class HeldItemRendererMixin {
    @Inject(method = ["renderFirstPersonItem"], at = [At("HEAD")], cancellable = true)
    private fun `riposte$renderCustomViewmodel`(
        player: AbstractClientPlayerEntity, tickDelta: Float, pitch: Float, hand: Hand,
        swingProgress: Float, item: ItemStack, equipProgress: Float, matrices: MatrixStack,
        vertexConsumers: VertexConsumerProvider, light: Int, ci: CallbackInfo
    ) {
        if (!RiposteClient.CLIENT_CONFIG.firstPersonAnimations || FPMCompat.isFpmEnabled) return
        if (player !== MinecraftClient.getInstance().player) return
        val animation = PlayerAnimationAccess.getPlayerAssociatedData(player)
            .get(Identifier(Riposte.MOD_ID, "animation")) ?: return
        if (!animation.isActive) return
        if (RiposteClient.currentParryAnimation.startsWith("parry_")) {
            ci.cancel()
            return
        }
        if (hand != Hand.MAIN_HAND) return

        matrices.translate(0.0, -0.5, 0.0)
        applyBone(animation, "rightArm", tickDelta, matrices)
        applyBone(animation, "rightItem", tickDelta, matrices)
    }

    @org.spongepowered.asm.mixin.Unique
    private fun applyBone(animation: IAnimation, bone: String, tickDelta: Float, matrices: MatrixStack) {
        val zero = Vec3f(0f, 0f, 0f)
        val rotation = animation.get3DTransform(bone, TransformType.ROTATION, tickDelta, zero)
        val position = animation.get3DTransform(bone, TransformType.POSITION, tickDelta, zero)
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(rotation.z))
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation(rotation.y))
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(rotation.x))
        matrices.translate(position.x / 16.0, position.y / 16.0, position.z / 16.0)
    }
}
