package nel.riposte.client.mixin

import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess
import nel.riposte.Riposte
import net.minecraft.client.network.AbstractClientPlayerEntity
import net.minecraft.client.render.VertexConsumerProvider
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer
import net.minecraft.client.util.math.MatrixStack
import net.minecraft.entity.LivingEntity
import net.minecraft.util.Identifier
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(ArmorFeatureRenderer::class)
class ArmorFeatureRendererMixin {
    @Inject(
        method = ["render"],
        at = [At("HEAD")]
    )
    private fun `riposte$syncArmorWithAnimation`(
        matrices: MatrixStack?,
        vertexConsumers: VertexConsumerProvider?,
        light: Int,
        entity: LivingEntity?,
        limbAngle: Float,
        limbDistance: Float,
        tickDelta: Float,
        animationProgress: Float,
        headYaw: Float,
        headPitch: Float,
        ci: CallbackInfo?
    ) {
        if (entity is AbstractClientPlayerEntity) {
            val animationContainer =
                PlayerAnimationAccess.getPlayerAssociatedData(entity)
                    .get(Identifier.of(Riposte.MOD_ID, "animation"))

            if (animationContainer != null && animationContainer.isActive()) {
            }
        }
    }
}