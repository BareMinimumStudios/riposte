package nel.riposte.neoforge.mixin

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod
import com.llamalad7.mixinextras.injector.wrapoperation.Operation
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import dev.kosmx.playerAnim.api.TransformType
import dev.kosmx.playerAnim.core.util.Vec3f
import nel.riposte.neoforge.NeoForgeParryClient
import net.minecraft.client.Minecraft
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.renderer.ItemInHandRenderer
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.item.ItemStack
import org.spongepowered.asm.mixin.Mixin

@Mixin(ItemInHandRenderer::class)
abstract class HeldItemAnimationMixin {
    @WrapMethod(method = ["renderArmWithItem"])
    private fun riposteRenderAnimatedHand(
        player: AbstractClientPlayer,
        partialTick: Float,
        pitch: Float,
        hand: InteractionHand,
        swing: Float,
        item: ItemStack,
        equip: Float,
        pose: PoseStack,
        buffers: MultiBufferSource,
        light: Int,
        original: Operation<Void>,
    ) {
        val animation = if (player === Minecraft.getInstance().player) {
            NeoForgeParryClient.firstPersonAnimation(player)
        } else null
        if (animation == null || item.isEmpty) {
            original.call(player, partialTick, pitch, hand, swing, item, equip, pose, buffers, light)
            return
        }

        val right = if (hand == InteractionHand.MAIN_HAND) player.mainArm == HumanoidArm.RIGHT
            else player.mainArm == HumanoidArm.LEFT
        val side = if (right) "right" else "left"
        pose.pushPose()
        try {
            pose.translate(0.0, -0.5, 0.0)
            for (part in listOf(side + "Arm", side + "Item")) {
                val rotation = animation.get3DTransform(part, TransformType.ROTATION, partialTick, Vec3f(0f, 0f, 0f))
                val position = animation.get3DTransform(part, TransformType.POSITION, partialTick, Vec3f(0f, 0f, 0f))
                pose.mulPose(Axis.ZP.rotation(rotation.z))
                pose.mulPose(Axis.YP.rotation(rotation.y))
                pose.mulPose(Axis.XP.rotation(rotation.x))
                pose.translate(position.x / 16.0, position.y / 16.0, position.z / 16.0)
            }
            original.call(player, partialTick, pitch, hand, swing, item, equip, pose, buffers, light)
        } finally {
            pose.popPose()
        }
    }
}
