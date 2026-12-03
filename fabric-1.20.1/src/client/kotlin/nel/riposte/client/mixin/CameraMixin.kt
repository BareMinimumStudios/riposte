package nel.riposte.client.mixin

import dev.kosmx.playerAnim.api.TransformType
import dev.kosmx.playerAnim.core.util.Vec3f
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess
import nel.riposte.FinisherData
import nel.riposte.ParryCameraMotion
import nel.riposte.ParryData
import nel.riposte.Riposte
import nel.riposte.client.RiposteClient
import nel.riposte.sample
import net.minecraft.client.MinecraftClient
import net.minecraft.client.render.Camera
import net.minecraft.entity.Entity
import net.minecraft.util.Identifier
import net.minecraft.world.BlockView
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(Camera::class)
abstract class CameraMixin {
    @Shadow protected abstract fun moveBy(x: Double, y: Double, z: Double)
    @Shadow protected abstract fun setRotation(yaw: Float, pitch: Float)

    @Inject(method = ["update"], at = [At("TAIL")])
    private fun `riposte$applyCameraMotion`(
        area: BlockView, focusedEntity: Entity, thirdPerson: Boolean, inverseView: Boolean,
        tickDelta: Float, ci: CallbackInfo,
    ) {
        val player = MinecraftClient.getInstance().player ?: return
        if (focusedEntity !== player) return
        val camera = this as Any as Camera
        val config = RiposteClient.CLIENT_CONFIG
        val finisher = player as FinisherData
        val track = finisher.finisherVisuals?.camera
        val offset = if (track != null && finisher.isExecutingFinisher) {
            val head = if (!thirdPerson && track.trackHead && config.firstPersonAnimations) {
                PlayerAnimationAccess.getPlayerAssociatedData(player)
                    .get(Identifier(Riposte.MOD_ID, "animation"))
                    ?.takeIf { it.isActive }
                    ?.get3DTransform("head", TransformType.ROTATION, tickDelta, Vec3f(0f, 0f, 0f))
            } else null
            track.sample(
                (finisher.finisherTick - 1).coerceAtLeast(0) + tickDelta, !thirdPerson, config,
                Math.toDegrees(head?.x?.toDouble() ?: 0.0).toFloat(),
                Math.toDegrees(head?.y?.toDouble() ?: 0.0).toFloat(),
            )
        } else {
            ParryCameraMotion.sample(
                (player as ParryData).successfulParryTimestamp, System.currentTimeMillis(),
                RiposteClient.lastParryWasFall, config,
            )
        } ?: return
        moveBy(offset.z.toDouble(), offset.y.toDouble(), offset.x.toDouble())
        setRotation(camera.yaw + offset.yaw, camera.pitch + offset.pitch)
    }
}
