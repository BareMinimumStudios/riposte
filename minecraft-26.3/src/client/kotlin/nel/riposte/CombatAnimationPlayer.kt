package nel.riposte

import com.zigythebird.playeranim.animation.PlayerAnimResources
import com.zigythebird.playeranim.animation.PlayerAnimationController
import com.zigythebird.playeranim.api.PlayerAnimationAccess
import com.zigythebird.playeranim.api.PlayerAnimationFactory
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode
import com.zigythebird.playeranimcore.enums.PlayState
import net.minecraft.client.Minecraft
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.resources.Identifier

internal object CombatAnimationPlayer {
    private val layerId = Identifier.fromNamespaceAndPath("riposte", "combat")

    fun register() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(layerId, 1000) { player ->
            PlayerAnimationController(player) { _, _, _ -> PlayState.STOP }
        }
    }

    fun play(packet: CombatAnimation) {
        val client = Minecraft.getInstance()
        val player = client.level?.getEntity(packet.entityId) as? AbstractClientPlayer ?: return
        val controller = PlayerAnimationAccess.getPlayerAnimationLayer(player, layerId) as? PlayerAnimationController ?: return
        if (packet.clip == "finisher_stop") {
            controller.stopTriggeredAnimation()
            return
        }
        val id = Identifier.tryBuild("riposte", packet.clip) ?: return
        val clip = PlayerAnimResources.getAnimation(id) ?: return
        if (player === client.player) {
            controller.setFirstPersonModeHandler {
                if (RiposteSettings.client.firstPersonAnimations) RipostePalPlayback.firstPersonMode(it) else FirstPersonMode.NONE
            }
            controller.setFirstPersonConfiguration(FirstPersonConfiguration(true, true, true, true, true))
        }
        RipostePalPlayback.play(controller, clip)
    }
}
