package nel.riposte.client.mixin

import nel.riposte.FinisherData
import nel.riposte.client.RiposteClient
import net.minecraft.client.MinecraftClient
import net.minecraft.client.Mouse
import net.minecraft.util.math.MathHelper
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Unique
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(Mouse::class)
class MouseMixin {
    // In 1.21.1, updateMouse accepts (double timeDelta)
    @Inject(
        method = ["updateMouse(D)V"],
        at = [At("HEAD")],
        cancellable = true
    )
    private fun `riposte$smoothCameraPan`(
        timeDelta: kotlin.Double,
        ci: CallbackInfo
    ) {
        val client = MinecraftClient.getInstance()
        if (client.player == null || client.world == null) return

        val fData: FinisherData = client.player as FinisherData
        val isExecuting: kotlin.Boolean = fData.isExecutingFinisher
        val now = java.lang.System.currentTimeMillis()
        var durationMs: kotlin.Float = RiposteClient.CLIENT_CONFIG.addons.finishers.cameraCenterPanningDurationMs.toFloat()
        if (durationMs <= 0) durationMs = 1f

        if (isExecuting && RiposteClient.CLIENT_CONFIG.addons.finishers.cameraLock) {
            ci.cancel()

            if (RiposteClient.finisherStartTime == 0L) {
                `riposte$hasInitializedTarget` = false
                return
            }

            val target = client.world!!.getEntityById(fData.finisherTargetId)
            if (target != null) {
                val tickDelta = client.getRenderTickCounter().getTickDelta(true)

                val targetX = MathHelper.lerp(tickDelta.toDouble(), target.prevX, target.getX())
                val targetY = MathHelper.lerp(
                    tickDelta.toDouble(),
                    target.prevY,
                    target.getY()
                ) + target.getEyeHeight(target.getPose())
                val targetZ = MathHelper.lerp(tickDelta.toDouble(), target.prevZ, target.getZ())

                val playerX = MathHelper.lerp(
                    tickDelta.toDouble(),
                    client.player!!.prevX,
                    client.player!!.getX()
                )
                val playerY = MathHelper.lerp(
                    tickDelta.toDouble(),
                    client.player!!.prevY,
                    client.player!!.getY()
                ) + client.player!!.getEyeHeight(client.player!!.getPose())
                val playerZ = MathHelper.lerp(
                    tickDelta.toDouble(),
                    client.player!!.prevZ,
                    client.player!!.getZ()
                )

                val dx = targetX - playerX
                val dy = targetY - playerY
                val dz = targetZ - playerZ
                val dh = kotlin.math.sqrt(dx * dx + dz * dz)

                val rawTargetYaw = java.lang.Math.toDegrees(kotlin.math.atan2(-dx, dz)).toFloat()
                val rawTargetPitch = java.lang.Math.toDegrees(kotlin.math.atan2(-dy, dh)).toFloat()

                if (!`riposte$hasInitializedTarget`) {
                    `riposte$smoothTargetYaw` = rawTargetYaw
                    `riposte$smoothTargetPitch` = rawTargetPitch
                    `riposte$hasInitializedTarget` = true
                } else {
                    `riposte$smoothTargetYaw` =
                        MathHelper.lerpAngleDegrees(
                            0.04f,
                            `riposte$smoothTargetYaw`,
                            rawTargetYaw
                        )
                    `riposte$smoothTargetPitch` =
                        MathHelper.lerpAngleDegrees(
                            0.04f,
                            `riposte$smoothTargetPitch`,
                            rawTargetPitch
                        )
                }

                val elapsed: kotlin.Long = now - RiposteClient.finisherStartTime
                val t = MathHelper.clamp(elapsed.toFloat() / durationMs, 0f, 1f)
                val ease = t * t * t * (t * (t * 6 - 15) + 10)

                val newYaw = MathHelper.lerpAngleDegrees(
                    ease,
                    RiposteClient.originalYaw,
                    `riposte$smoothTargetYaw`
                )
                val newPitch: kotlin.Float = MathHelper.lerp(
                    ease,
                    RiposteClient.originalPitch,
                    `riposte$smoothTargetPitch`
                )

                // FIXED: Setting player.setYaw and setPitch WITHOUT destroying prevYaw/prevPitch preserves smooth interpolation!
                client.player!!.setYaw(newYaw)
                client.player!!.setPitch(newPitch)
            }
        } else if (!isExecuting && RiposteClient.finisherEndTime > 0 && RiposteClient.CLIENT_CONFIG.addons.finishers.cameraLock) {
            `riposte$hasInitializedTarget` = false

            val elapsed: kotlin.Long = now - RiposteClient.finisherEndTime
            if (elapsed <= durationMs) {
                ci.cancel()

                val t = MathHelper.clamp(elapsed.toFloat() / durationMs, 0f, 1f)
                val ease = t * t * t * (t * (t * 6 - 15) + 10)

                val newYaw = MathHelper.lerpAngleDegrees(
                    ease,
                    RiposteClient.lockedYaw,
                    RiposteClient.originalYaw
                )
                val newPitch: kotlin.Float = MathHelper.lerp(
                    ease,
                    RiposteClient.lockedPitch,
                    RiposteClient.originalPitch
                )

                client.player!!.setYaw(newYaw)
                client.player!!.setPitch(newPitch)
            } else {
                RiposteClient.finisherEndTime = 0
            }
        } else {
            `riposte$hasInitializedTarget` = false
        }
    }

    @Unique
    private var `riposte$smoothTargetYaw` = 0f

    @Unique
    private var `riposte$smoothTargetPitch` = 0f

    @Unique
    private var `riposte$hasInitializedTarget` = false
}
