package nel.riposte.client.mixin

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod
import com.llamalad7.mixinextras.injector.wrapoperation.Operation
import nel.riposte.RipostePalPlayback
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
import com.zigythebird.playeranim.api.PlayerAnimationAccess
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(value = [HeldItemRenderer::class], priority = 900)
abstract class HeldItemRendererMixin {
    @Shadow private var equipProgressMainHand: Float = 0f
    @Shadow private var equipProgressOffHand: Float = 0f

    @Inject(method = ["updateHeldItems"], at = [At("TAIL")])
    private fun ripostePreserveEquipProgress(ci: CallbackInfo) {
        val player = MinecraftClient.getInstance().player ?: return
        val controller = RiposteClient.getAnimationContainer(player)?.takeIf { it.isActive } ?: return
        if (controller.firstPersonMode != FirstPersonMode.THIRD_PERSON_MODEL) return
        val manager = PlayerAnimationAccess.getPlayerAnimManager(player)
        if (manager.firstPersonMode != FirstPersonMode.THIRD_PERSON_MODEL) return
        // PAL lowers the hidden vanilla items. Keep vanilla equip progress for the handoff.
        val scale = 0.4f + 0.6f * (1f - manager.firstPersonTransitionProgress)
        equipProgressMainHand /= scale
        equipProgressOffHand /= scale
    }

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
            RiposteClient.CLIENT_CONFIG.firstPersonAnimations && !FPMCompat.isFpmEnabled
        ) RiposteClient.getAnimationContainer(player)?.takeIf { it.isActive } else null

        if (animation != null && RipostePalPlayback.hidesFirstPersonHands(animation)) return

        if (animation == null || item.isEmpty) {
            original.call(player, tickDelta, pitch, hand, swingProgress, item, equipProgress, matrices, vertexConsumers, light)
            return
        }

        val right = if (hand == Hand.MAIN_HAND) player.mainArm == Arm.RIGHT else player.mainArm == Arm.LEFT
        val side = if (right) "right" else "left"
        matrices.push()
        try {
            matrices.translate(0.0, -0.5, 0.0)
            for (isItem in listOf(false, true)) {
                val bone = animation.getBone(side + if (isItem) "_item" else "_arm") ?: continue
                val x = if (isItem) -bone.rotX else bone.rotX
                val y = if (isItem) -bone.rotZ else bone.rotY
                val z = if (isItem) -bone.rotY else bone.rotZ
                matrices.multiply(RotationAxis.POSITIVE_Z.rotation(z))
                matrices.multiply(RotationAxis.POSITIVE_Y.rotation(y))
                matrices.multiply(RotationAxis.POSITIVE_X.rotation(x))
                if (isItem) {
                    matrices.translate(-bone.posX / 16.0, -bone.posZ / 16.0, bone.posY / 16.0)
                } else {
                    matrices.translate(bone.posX / 16.0, -bone.posY / 16.0, bone.posZ / 16.0)
                }
            }
            original.call(player, tickDelta, pitch, hand, swingProgress, item, equipProgress, matrices, vertexConsumers, light)
        } finally {
            matrices.pop()
        }
    }
}
