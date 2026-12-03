package nel.riposte.animation.mixin

import com.zigythebird.playeranimcore.animation.Animation
import com.zigythebird.playeranimcore.bones.PlayerAnimBone
import com.zigythebird.playeranimcore.enums.Axis
import com.zigythebird.playeranimcore.enums.TransformType
import nel.riposte.RipostePalPlayback
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.ModifyArgs
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
import team.unnamed.mocha.parser.ast.FloatExpression
import org.spongepowered.asm.mixin.injection.invoke.arg.Args
import kotlin.math.PI

@Mixin(value = [PlayerAnimBone::class], remap = false)
abstract class PalLegacyRotationMixin {
    @Inject(
        method = ["beginOrEndTickLerp(FFLjava/lang/Float;FLcom/zigythebird/playeranimcore/animation/Animation;Lcom/zigythebird/playeranimcore/enums/TransformType;Lcom/zigythebird/playeranimcore/enums/Axis;)F"],
        at = [At("HEAD")],
        cancellable = true,
    )
    private fun riposteKeepAuthoredOutro(
        basePose: Float,
        animatedPose: Float,
        transition: Float?,
        elapsed: Float,
        clip: Animation?,
        transform: TransformType,
        axis: Axis,
        cir: CallbackInfoReturnable<Float>,
    ) {
        if (clip == null || !RipostePalPlayback.owns(clip)) return
        val end = clip.data().getRaw("endTick") as? Float ?: return
        val bone = clip.getBone((this as Any as PlayerAnimBone).name) ?: return
        val keyframes = when (transform) {
            TransformType.ROTATION -> bone.rotationKeyFrames().getKeyFramesForAxis(axis)
            TransformType.POSITION -> bone.positionKeyFrames().getKeyFramesForAxis(axis)
            TransformType.SCALE -> bone.scaleKeyFrames().getKeyFramesForAxis(axis)
            TransformType.BEND -> bone.bendKeyFrames()
        }
        val sampleTick = end + elapsed
        var startTick = 0f
        for (frame in keyframes) {
            val nextTick = startTick + frame.length()
            if (nextTick > sampleTick && nextTick > end) {
                val from = (frame.startValue().singleOrNull() as? FloatExpression)?.value() ?: return
                val to = (frame.endValue().singleOrNull() as? FloatExpression)?.value() ?: return
                cir.returnValue = frame.easingType().apply(from, to, (sampleTick - startTick) / frame.length())
                return
            }
            startTick = nextTick
        }
    }

    @ModifyArgs(
        method = ["beginOrEndTickLerp(FFLjava/lang/Float;FLcom/zigythebird/playeranimcore/animation/Animation;Lcom/zigythebird/playeranimcore/enums/TransformType;Lcom/zigythebird/playeranimcore/enums/Axis;)F"],
        at = At(value = "INVOKE", target = "Lcom/zigythebird/playeranimcore/easing/EasingType;apply(FFF)F"),
    )
    private fun riposteWrapLegacyRotation(
        args: Args,
        from: Float,
        to: Float,
        transition: Float?,
        tick: Float,
        clip: Animation,
        transform: TransformType,
        axis: Axis,
    ) {
        if (transform != TransformType.ROTATION || !RipostePalPlayback.owns(clip)) return
        val start = args.get<Float>(0)
        val end = args.get<Float>(1)
        val halfTurn = PI.toFloat()
        val turn = 2f * halfTurn
        val delta = ((start - end + halfTurn) % turn + turn) % turn - halfTurn
        args.set(0, end + delta)
    }
}

@Mixin(value = [com.zigythebird.playeranim.animation.PlayerAnimationController::class], remap = false)
abstract class PalModelPoseMixin {
    @Inject(method = ["get3DTransformRaw"], at = [At("RETURN")])
    private fun riposteNormalizeLegacyPose(
        input: PlayerAnimBone,
        cir: CallbackInfoReturnable<PlayerAnimBone>,
    ) {
        val controller = this as Any as com.zigythebird.playeranim.animation.PlayerAnimationController
        val clip = controller.currentAnimation?.animation() ?: return
        if (!RipostePalPlayback.owns(clip) || !clip.data().isAnimationPlayerAnimatorFormat) return

        val bone = cir.returnValue
        bone.rotX = wrapRadians(bone.rotX)
        bone.rotY = wrapRadians(bone.rotY)
        bone.rotZ = wrapRadians(bone.rotZ)
    }

    private fun wrapRadians(angle: Float): Float {
        val turn = 2.0 * PI
        val shifted = (angle.toDouble() + PI) % turn
        return ((if (shifted < 0) shifted + turn else shifted) - PI).toFloat()
    }
}
