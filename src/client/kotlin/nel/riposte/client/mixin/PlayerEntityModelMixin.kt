package nel.riposte.client.mixin

import nel.riposte.client.RiposteClient
import nel.riposte.client.compat.FPMCompat
import nel.riposte.client.render.AnimationBlender
import nel.riposte.client.render.AnimationBlender.PlayerBlendState
import net.minecraft.client.MinecraftClient
import net.minecraft.client.network.AbstractClientPlayerEntity
import net.minecraft.client.render.entity.model.PlayerEntityModel
import net.minecraft.entity.LivingEntity
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(value = [PlayerEntityModel::class], priority = 10000)
class PlayerEntityModelMixin {
    @Inject(
        method = ["setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V"],
        at = [At("RETURN")]
    )
    private fun `riposte$handleParryAnimations`(
        entity: LivingEntity?,
        limbAngle: kotlin.Float,
        limbDistance: kotlin.Float,
        animationProgress: kotlin.Float,
        headYaw: kotlin.Float,
        headPitch: kotlin.Float,
        ci: CallbackInfo?
    ) {
        if (entity is AbstractClientPlayerEntity) {
            val model: PlayerEntityModel<*> = this as kotlin.Any as PlayerEntityModel<*>

            val client = MinecraftClient.getInstance()
            val isFirstPerson = entity === client.player && client.options.getPerspective().isFirstPerson()
            val inInventory = client.currentScreen != null
            val isAnimationActive: kotlin.Boolean = RiposteClient.isAnimationActive(entity)

            val isFpm: kotlin.Boolean = FPMCompat.isFpmEnabled

            val state: PlayerBlendState = AnimationBlender.get(entity.getUuid())

            if (isAnimationActive) {
                val isFallDamage = "parry_fall_damage" == RiposteClient.currentParryAnimation

                val pitchRad = headPitch * (java.lang.Math.PI.toFloat() / 180f)

                if (!isFallDamage) {
                    model.rightArm.pitch += pitchRad
                    model.rightSleeve.pitch += pitchRad

                    model.leftArm.pitch += pitchRad
                    model.leftSleeve.pitch += pitchRad
                }

                if (isFirstPerson && !isFpm && !inInventory) {
                    model.head.visible = false
                    model.hat.visible = false
                    model.body.visible = false
                    model.jacket.visible = false
                    model.leftArm.visible = RiposteClient.renderLeftArm
                    model.leftSleeve.visible = RiposteClient.renderLeftArm
                    model.leftLeg.visible = false
                    model.leftPants.visible = false
                    model.rightLeg.visible = false
                    model.rightPants.visible = false
                } else if (!isFallDamage) {
                    model.body.pitch += pitchRad * 0.5f
                    model.jacket.pitch += pitchRad * 0.5f
                }
            } else {
                RiposteClient.currentParryAnimation = ""

                if (!isFirstPerson || inInventory) {
                    model.head.visible = true
                    model.hat.visible = true
                    model.body.visible = true
                    model.jacket.visible = true
                    model.leftArm.visible = true
                    model.leftSleeve.visible = true
                    model.rightArm.visible = true
                    model.rightSleeve.visible = true
                    model.leftLeg.visible = true
                    model.leftPants.visible = true
                    model.rightLeg.visible = true
                    model.rightPants.visible = true
                }
            }

            val now = java.lang.System.currentTimeMillis()

            if (isAnimationActive && !state.wasActive) {
                state.blendStart.copyFrom(state.lastFrame)
                state.blendStartTime = now
            } else if (!isAnimationActive && state.wasActive) {
                state.blendStart.copyFrom(state.lastFrame)
                state.blendStartTime = now
            }
            state.wasActive = isAnimationActive

            val elapsed: kotlin.Long = now - state.blendStartTime
            val blendDurationMs: kotlin.Long = 250

            if (elapsed < blendDurationMs) {
                val progress = elapsed.toFloat() / blendDurationMs
                val ease = (0.5 * (1.0 - kotlin.math.cos(java.lang.Math.PI * progress))).toFloat()
                state.applyBlend(model, ease)
            }
            state.lastFrame.copyFrom(model)
        }
    }
}