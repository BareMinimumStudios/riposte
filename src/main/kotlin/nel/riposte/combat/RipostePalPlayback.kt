package nel.riposte

import com.zigythebird.playeranimcore.animation.Animation
import com.zigythebird.playeranimcore.animation.AnimationController
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode
import java.util.WeakHashMap

object RipostePalPlayback {
    private val clips = WeakHashMap<Animation, Boolean>()

    fun play(controller: AnimationController, clip: Animation, clipName: String) {
        clips[clip] = ParryAnimations.hidesFirstPersonHands(clipName)
        controller.triggerAnimation(clip)
    }

    fun owns(clip: Animation): Boolean = clips.containsKey(clip)

    // Use the clip clock for vanilla equipment bobbing during Riposte playback.
    // Entity age can differ between loaders even when the sampled clip pose matches.
    fun equipmentAnimationAge(controller: AnimationController, partialTick: Float): Float? {
        val clip = controller.currentAnimation?.animation() ?: return null
        if (!controller.isActive || !owns(clip)) return null
        return controller.animationTicks - (controller.animationData?.partialTick ?: 0f) + partialTick
    }

    fun hidesFirstPersonHands(controller: AnimationController): Boolean {
        val clip = controller.currentAnimation?.animation() ?: return false
        return clips[clip] == true && controller.isActive && firstPersonMode(controller) != FirstPersonMode.NONE
    }

    fun firstPersonMode(controller: AnimationController): FirstPersonMode {
        val clip = controller.currentAnimation?.animation()
        if (clip != null && controller.animationTicks >= clip.length() &&
            !clip.loopType().shouldPlayAgain(controller, clip)
        ) return FirstPersonMode.NONE
        return FirstPersonMode.THIRD_PERSON_MODEL
    }
}
