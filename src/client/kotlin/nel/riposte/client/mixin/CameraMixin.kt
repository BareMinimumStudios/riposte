package nel.riposte.client.mixin

import dev.kosmx.playerAnim.api.TransformType
import dev.kosmx.playerAnim.core.util.Vec3f
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess
import java.util.Random
import kotlin.math.pow
import kotlin.math.min
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.cos
import nel.riposte.Riposte
import nel.riposte.FinisherData
import nel.riposte.FinisherDefinition
import nel.riposte.FinisherLoader
import nel.riposte.ParryData
import nel.riposte.client.RiposteClient
import net.minecraft.client.MinecraftClient
import net.minecraft.client.network.AbstractClientPlayerEntity
import net.minecraft.client.render.Camera
import net.minecraft.entity.Entity
import net.minecraft.util.Identifier
import net.minecraft.util.math.MathHelper
import net.minecraft.world.BlockView
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.Unique
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(Camera::class)
abstract class CameraMixin {
    @Shadow
    protected abstract fun moveBy(x: Float, y: Float, z: Float)

    @Shadow
    protected abstract fun setRotation(yaw: Float, pitch: Float)

    @Shadow
    private val pitch = 0f

    @Shadow
    private val yaw = 0f

    @Unique
    private var `riposte$finisherShake` = 0.0f

    @Unique
    private var `riposte$finisherPitch` = 0.0f

    @Unique
    private var `riposte$finisherYaw` = 0.0f

    @Unique
    private var `riposte$finisherMoveX` = 0.0f

    @Unique
    private var `riposte$finisherMoveY` = 0.0f

    @Unique
    private var `riposte$finisherMoveZ` = 0.0f

    @Unique
    private var `riposte$smoothAnimPitch` = 0.0f

    @Unique
    private var `riposte$smoothAnimYaw` = 0.0f

    @Inject(method = ["update"], at = [At("TAIL")])
    private fun `riposte$applyEssenceOfParryCamera`(
        area: BlockView?,
        focusedEntity: Entity?,
        thirdPerson: Boolean,
        inverseView: Boolean,
        tickDelta: Float,
        ci: CallbackInfo?
    ) {
        val client = MinecraftClient.getInstance()
        if (client.player == null) return

        val data: ParryData = client.player as ParryData
        val timeSinceParry: Long = System.currentTimeMillis() - data.successfulParryTimestamp

        val timeSinceFinisherRecoil = System.currentTimeMillis() - RiposteClient.finisherRecoilTimestamp
        val timeSince = min(timeSinceParry, timeSinceFinisherRecoil)

        var finalPitchOffset = 0f
        var finalYawOffset = 0f

        var forwardMove = 0f
        var upMove = 0f
        var rightMove = 0f

        if (RiposteClient.CLIENT_CONFIG.cameraRecoil && timeSince < RiposteClient.CLIENT_CONFIG.recoilDurationMs) {
            val progress: Float = timeSince.toFloat() / RiposteClient.CLIENT_CONFIG.recoilDurationMs
            val ease = (1.0 - progress).pow(3.0).toFloat()

            if (RiposteClient.lastParryWasFall && timeSince == timeSinceParry) {
                finalPitchOffset += RiposteClient.CLIENT_CONFIG.recoilIntensity * ease
            } else {
                val rand =
                    Random(if (timeSince == timeSinceParry) data.successfulParryTimestamp else RiposteClient.finisherRecoilTimestamp)
                val angle = rand.nextDouble() * Math.PI * 2.0

                val yawDir = cos(angle).toFloat()
                val pitchDir = sin(angle).toFloat()

                finalYawOffset += yawDir * RiposteClient.CLIENT_CONFIG.recoilIntensity * ease
                finalPitchOffset += pitchDir * RiposteClient.CLIENT_CONFIG.recoilIntensity * ease
            }
        }

        if (RiposteClient.CLIENT_CONFIG.cameraShake && timeSince < 250 && !RiposteClient.lastParryWasFall) {
            val progress = timeSince.toFloat() / 250f
            val fade = max(0.0f, 1.0f - progress)

            val noiseX = (sin(timeSince * 0.1) * cos(timeSince * 0.05)).toFloat()
            val noiseY = (cos(timeSince * 0.13) * sin(timeSince * 0.07)).toFloat()

            finalPitchOffset += noiseX * RiposteClient.CLIENT_CONFIG.shakeIntensity * fade * 3.0f
            finalYawOffset += noiseY * RiposteClient.CLIENT_CONFIG.shakeIntensity * fade * 3.0f

            rightMove = noiseX * RiposteClient.CLIENT_CONFIG.cameraWalkAmplitude * fade
            upMove = noiseY * RiposteClient.CLIENT_CONFIG.cameraWalkAmplitude * fade

            forwardMove = -RiposteClient.CLIENT_CONFIG.cameraPushback * fade
        }

        if (RiposteClient.CLIENT_CONFIG.parryFallCameraFlow && RiposteClient.lastParryWasFall && timeSince == timeSinceParry && timeSince < 1000) {
            val progress = timeSince.toFloat() / 1000f
            val ease = (1.0 - progress).pow(3.0).toFloat()
            upMove -= 0.75f * ease
        }

        if (!thirdPerson && focusedEntity is AbstractClientPlayerEntity) {
            val fData: FinisherData = focusedEntity as FinisherData
            if (fData.isExecutingFinisher) {
                val def: FinisherDefinition? = FinisherLoader.getFinisherById(fData.activeFinisherId)

                if (def != null && !def.disable_head_tracking) {
                    val animationContainer = PlayerAnimationAccess.getPlayerAssociatedData(focusedEntity)
                        .get(Identifier.of(Riposte.MOD_ID, "animation"))
                    if (animationContainer != null && animationContainer.isActive()) {
                        val headRot = animationContainer.get3DTransform(
                            "head",
                            TransformType.ROTATION,
                            tickDelta,
                            Vec3f(0f, 0f, 0f)
                        )

                        val targetAnimPitch = Math.toDegrees(headRot.getX().toDouble()).toFloat()
                        val targetAnimYaw = Math.toDegrees(headRot.getY().toDouble()).toFloat()

                        this.`riposte$smoothAnimPitch` =
                            MathHelper.lerpAngleDegrees(0.08f, this.`riposte$smoothAnimPitch`, targetAnimPitch)
                        this.`riposte$smoothAnimYaw` =
                            MathHelper.lerpAngleDegrees(0.08f, this.`riposte$smoothAnimYaw`, targetAnimYaw)

                        finalPitchOffset += this.`riposte$smoothAnimPitch`
                        finalYawOffset += this.`riposte$smoothAnimYaw`
                    }
                }

                if (def != null && def.timeline != null) {
                    for (event in def.timeline) {
                        if (event.tick == fData.finisherTick) {
                            if ("camera_shake" == event.action) this.`riposte$finisherShake` += event.amount
                            if ("camera_pitch" == event.action) this.`riposte$finisherPitch` += event.amount
                            if ("camera_yaw" == event.action) this.`riposte$finisherYaw` += event.amount
                            if ("camera_move" == event.action) {
                                this.`riposte$finisherMoveX` += event.x_offset
                                this.`riposte$finisherMoveY` += event.y_offset
                                this.`riposte$finisherMoveZ` += event.z_offset
                            }
                        }
                    }
                }

                if (this.`riposte$finisherShake` > 0) {
                    finalYawOffset += (Math.random() - 0.5).toFloat() * this.`riposte$finisherShake`
                    finalPitchOffset += (Math.random() - 0.5).toFloat() * this.`riposte$finisherShake`
                    this.`riposte$finisherShake` *= 0.8f
                }

                finalPitchOffset += this.`riposte$finisherPitch`
                finalYawOffset += this.`riposte$finisherYaw`
                this.`riposte$finisherPitch` *= 0.9f
                this.`riposte$finisherYaw` *= 0.9f

                rightMove += this.`riposte$finisherMoveX`
                upMove += this.`riposte$finisherMoveY`
                forwardMove += this.`riposte$finisherMoveZ`

                this.`riposte$finisherMoveX` *= 0.85f
                this.`riposte$finisherMoveY` *= 0.85f
                this.`riposte$finisherMoveZ` *= 0.85f
            } else {
                this.`riposte$smoothAnimPitch` = 0f
                this.`riposte$smoothAnimYaw` = 0f
                this.`riposte$finisherShake` = 0f
                this.`riposte$finisherPitch` = 0f
                this.`riposte$finisherYaw` = 0f
                this.`riposte$finisherMoveX` = 0f
                this.`riposte$finisherMoveY` = 0f
                this.`riposte$finisherMoveZ` = 0f
            }
        }

        this.moveBy(forwardMove, upMove, rightMove)
        this.setRotation((this as Any as Camera).yaw + finalYawOffset, (this as Any as Camera).pitch + finalPitchOffset)
    }
}