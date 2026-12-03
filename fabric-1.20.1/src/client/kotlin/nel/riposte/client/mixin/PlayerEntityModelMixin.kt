package nel.riposte.client.mixin

import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess
import nel.riposte.Riposte
import nel.riposte.client.RiposteClient
import nel.riposte.client.compat.FPMCompat
import nel.riposte.client.render.AnimationBlender
import net.minecraft.client.MinecraftClient
import net.minecraft.client.network.AbstractClientPlayerEntity
import net.minecraft.client.render.entity.model.PlayerEntityModel
import net.minecraft.entity.LivingEntity
import net.minecraft.util.Identifier
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(value = [PlayerEntityModel::class], priority = 10000)
abstract class PlayerEntityModelMixin {
    @Inject(method = ["setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V"], at = [At("RETURN")])
    private fun `riposte$handleParryAnimations`(
        entity: LivingEntity, limbAngle: Float, limbDistance: Float, animationProgress: Float,
        headYaw: Float, headPitch: Float, ci: CallbackInfo
    ) {
        val player = entity as? AbstractClientPlayerEntity ?: return
        val animation = PlayerAnimationAccess.getPlayerAssociatedData(player)
            .get(Identifier(Riposte.MOD_ID, "animation"))
        val active = animation?.isActive == true
        val model = this as Any as PlayerEntityModel<*>
        val client = MinecraftClient.getInstance()
        val local = player === client.player
        val firstPerson = local && client.options.perspective.isFirstPerson
        val inScreen = client.currentScreen != null

        if (active) {
            val fall = RiposteClient.currentParryAnimation == "parry_fall_damage"
            val pitch = headPitch * (Math.PI.toFloat() / 180f)
            if (!fall) {
                model.rightArm.pitch += pitch
                model.rightSleeve.pitch += pitch
                if (RiposteClient.renderLeftArm) {
                    model.leftArm.pitch += pitch
                    model.leftSleeve.pitch += pitch
                }
            }
            if (firstPerson && !FPMCompat.isFpmEnabled && !inScreen) {
                model.head.visible = false
                model.hat.visible = false
                model.body.visible = false
                model.jacket.visible = false
                val showHands = !RiposteClient.CLIENT_CONFIG.firstPersonAnimations || !RiposteClient.currentParryAnimation.startsWith("parry_")
                model.rightArm.visible = showHands
                model.rightSleeve.visible = showHands
                model.leftArm.visible = showHands && RiposteClient.renderLeftArm
                model.leftSleeve.visible = showHands && RiposteClient.renderLeftArm
                model.leftLeg.visible = false
                model.leftPants.visible = false
                model.rightLeg.visible = false
                model.rightPants.visible = false
            } else if (!fall) {
                model.body.pitch += pitch * 0.5f
                model.jacket.pitch += pitch * 0.5f
            }
        } else if (local) {
            RiposteClient.currentParryAnimation = ""
        }

        AnimationBlender.apply(player, model, active, System.currentTimeMillis())
    }
}
