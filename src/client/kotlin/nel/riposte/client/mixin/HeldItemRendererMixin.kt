package nel.riposte.client.mixin

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod
import com.llamalad7.mixinextras.injector.wrapoperation.Operation
import dev.kosmx.playerAnim.api.TransformType
import dev.kosmx.playerAnim.core.util.Vec3f
import nel.riposte.client.RiposteClient
import nel.riposte.client.compat.FPMCompat
import net.minecraft.client.MinecraftClient
import net.minecraft.client.network.AbstractClientPlayerEntity
import net.minecraft.client.render.VertexConsumerProvider
import net.minecraft.client.render.item.HeldItemRenderer
import net.minecraft.client.util.math.MatrixStack
import net.minecraft.item.ItemStack
import net.minecraft.util.Arm
import net.minecraft.util.Hand
import net.minecraft.util.math.RotationAxis
import org.spongepowered.asm.mixin.Mixin

@Mixin(HeldItemRenderer::class)
abstract class HeldItemRendererMixin {
    @WrapMethod(method = ["renderFirstPersonItem"])
    private fun riposteRenderAnimatedHand(
        player: AbstractClientPlayerEntity,
        tickDelta: Float,
        pitch: Float,
        hand: Hand,
        swingProgress: Float,
        item: ItemStack,
        equipProgress: Float,
        matrices: MatrixStack,
        vertexConsumers: VertexConsumerProvider,
        light: Int,
        original: Operation<Void>,
    ) {
        val animation = if (player === MinecraftClient.getInstance().player &&
            RiposteClient.CLIENT_CONFIG.firstPersonAnimations && !FPMCompat.isFpmEnabled && !item.isEmpty
        ) RiposteClient.getAnimationContainer(player)?.takeIf { it.isActive } else null

        if (animation == null) {
            original.call(player, tickDelta, pitch, hand, swingProgress, item, equipProgress, matrices, vertexConsumers, light)
            return
        }

        val right = if (hand == Hand.MAIN_HAND) player.mainArm == Arm.RIGHT else player.mainArm == Arm.LEFT
        val side = if (right) "right" else "left"
        matrices.push()
        try {
            matrices.translate(0.0, -0.5, 0.0)
            for (part in listOf(side + "Arm", side + "Item")) {
                val rotation = animation.get3DTransform(part, TransformType.ROTATION, tickDelta, Vec3f(0f, 0f, 0f))
                val position = animation.get3DTransform(part, TransformType.POSITION, tickDelta, Vec3f(0f, 0f, 0f))
                matrices.multiply(RotationAxis.POSITIVE_Z.rotation(rotation.z))
                matrices.multiply(RotationAxis.POSITIVE_Y.rotation(rotation.y))
                matrices.multiply(RotationAxis.POSITIVE_X.rotation(rotation.x))
                matrices.translate(position.x / 16.0, position.y / 16.0, position.z / 16.0)
            }
            original.call(player, tickDelta, pitch, hand, swingProgress, item, equipProgress, matrices, vertexConsumers, light)
        } finally {
            matrices.pop()
        }
    }
}
