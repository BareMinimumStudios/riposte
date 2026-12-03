package nel.riposte.neoforge.mixin

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod
import com.llamalad7.mixinextras.injector.wrapoperation.Operation
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import nel.riposte.RipostePalPlayback
import nel.riposte.neoforge.NeoForgeParryClient
import net.minecraft.client.Minecraft
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.renderer.ItemInHandRenderer
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.item.ItemStack
import com.zigythebird.playeranim.api.PlayerAnimationAccess
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(value = [ItemInHandRenderer::class], priority = 900)
abstract class HeldItemAnimationMixin {
    @Shadow private var mainHandHeight: Float = 0f
    @Shadow private var offHandHeight: Float = 0f

    @Inject(method = ["tick"], at = [At("TAIL")])
    private fun ripostePreserveEquipProgress(ci: CallbackInfo) {
        val player = Minecraft.getInstance().player ?: return
        val controller = NeoForgeParryClient.firstPersonAnimation(player) ?: return
        if (controller.firstPersonMode != FirstPersonMode.THIRD_PERSON_MODEL) return
        val manager = PlayerAnimationAccess.getPlayerAnimManager(player)
        if (manager.firstPersonMode != FirstPersonMode.THIRD_PERSON_MODEL) return
        // PAL lowers the hidden vanilla items. Keep vanilla equip progress for the handoff.
        val scale = 0.4f + 0.6f * (1f - manager.firstPersonTransitionProgress)
        mainHandHeight /= scale
        offHandHeight /= scale
    }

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
        if (animation != null && RipostePalPlayback.hidesFirstPersonHands(animation)) return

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
            for (isItem in listOf(false, true)) {
                val bone = animation.getBone(side + if (isItem) "_item" else "_arm") ?: continue
                val x = if (isItem) -bone.rotX else bone.rotX
                val y = if (isItem) -bone.rotZ else bone.rotY
                val z = if (isItem) -bone.rotY else bone.rotZ
                pose.mulPose(Axis.ZP.rotation(z))
                pose.mulPose(Axis.YP.rotation(y))
                pose.mulPose(Axis.XP.rotation(x))
                if (isItem) {
                    pose.translate(-bone.posX / 16.0, -bone.posZ / 16.0, bone.posY / 16.0)
                } else {
                    pose.translate(bone.posX / 16.0, -bone.posY / 16.0, bone.posZ / 16.0)
                }
            }
            original.call(player, partialTick, pitch, hand, swing, item, equip, pose, buffers, light)
        } finally {
            pose.popPose()
        }
    }
}
