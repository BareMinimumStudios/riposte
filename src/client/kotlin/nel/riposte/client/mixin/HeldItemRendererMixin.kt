package nel.riposte.client.mixin

import dev.kosmx.playerAnim.api.TransformType
import dev.kosmx.playerAnim.core.util.Vec3f
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess
import nel.riposte.Riposte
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
class HeldItemRendererMixin {
    @Inject(
        method = ["renderFirstPersonItem"],
        at = [At("HEAD")]
    )
    private fun `riposte$renderCustomViewmodel`(
        player: AbstractClientPlayerEntity,
        tickDelta: Float,
        pitch: Float,
        hand: Hand?,
        swingProgress: Float,
        item: ItemStack?,
        equipProgress: Float,
        matrices: MatrixStack,
        vertexConsumers: VertexConsumerProvider?,
        light: Int,
        ci: CallbackInfo?
    ) {
        if (FPMCompat.isFpmEnabled) return

        if (player === MinecraftClient.getInstance().player && hand == Hand.MAIN_HAND) {
            val animationContainer =
                PlayerAnimationAccess.getPlayerAssociatedData(player)
                    .get(Identifier.of(Riposte.MOD_ID, "animation"))

            if (animationContainer != null && animationContainer.isActive()) {
                val rotation = animationContainer.get3DTransform(
                    "rightArm",
                    TransformType.ROTATION,
                    tickDelta,
                    Vec3f(0f, 0f, 0f)
                )
                val position = animationContainer.get3DTransform(
                    "rightArm",
                    TransformType.POSITION,
                    tickDelta,
                    Vec3f(0f, 0f, 0f)
                )

                matrices.translate(0.0, -0.5, 0.0)

                matrices.multiply(RotationAxis.POSITIVE_Z.rotation(rotation.getZ()))
                matrices.multiply(RotationAxis.POSITIVE_Y.rotation(rotation.getY()))
                matrices.multiply(RotationAxis.POSITIVE_X.rotation(rotation.getX()))

                matrices.translate(position.getX() / 16.0, position.getY() / 16.0, position.getZ() / 16.0)

                val itemRotation = animationContainer.get3DTransform(
                    "rightItem",
                    TransformType.ROTATION,
                    tickDelta,
                    Vec3f(0f, 0f, 0f)
                )
                val itemPosition = animationContainer.get3DTransform(
                    "rightItem",
                    TransformType.POSITION,
                    tickDelta,
                    Vec3f(0f, 0f, 0f)
                )

                matrices.multiply(RotationAxis.POSITIVE_Z.rotation(itemRotation.getZ()))
                matrices.multiply(RotationAxis.POSITIVE_Y.rotation(itemRotation.getY()))
                matrices.multiply(RotationAxis.POSITIVE_X.rotation(itemRotation.getX()))

                matrices.translate(itemPosition.getX() / 16.0, itemPosition.getY() / 16.0, itemPosition.getZ() / 16.0)
            }
        }
    }
}