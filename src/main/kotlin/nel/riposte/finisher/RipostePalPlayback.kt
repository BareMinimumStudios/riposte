package nel.riposte

import com.zigythebird.playeranimcore.animation.Animation
import com.zigythebird.playeranimcore.animation.AnimationController
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode
import java.util.WeakHashMap

object RipostePalPlayback {
    private val clips = WeakHashMap<Animation, Unit>()

    fun play(controller: AnimationController, clip: Animation) {
        clips[clip] = Unit
        controller.triggerAnimation(clip)
    }

    fun owns(clip: Animation): Boolean = clips.containsKey(clip)

    fun firstPersonMode(controller: AnimationController): FirstPersonMode {
        val clip = controller.currentAnimation?.animation()
        if (clip != null && controller.animationTicks >= clip.length() &&
            !clip.loopType().shouldPlayAgain(controller, clip)
        ) return FirstPersonMode.NONE
        return FirstPersonMode.THIRD_PERSON_MODEL
    }
}
