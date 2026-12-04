package nel.riposte

import com.zigythebird.playeranim.animation.PlayerAnimResources
import com.zigythebird.playeranim.animation.PlayerAnimationController
import com.zigythebird.playeranim.api.PlayerAnimationAccess
import com.zigythebird.playeranim.api.PlayerAnimationFactory
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode
import com.zigythebird.playeranimcore.enums.PlayState
import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier
import com.zigythebird.playeranimcore.math.Vec3f
import java.util.Optional
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.resources.Identifier

internal object CombatAnimationPlayer {
    private val look = FinisherLook()
    private var track: FinisherCameraTrack? = null
    private var flashAt: Long? = null
    private var parryAt: Long? = null
    private var fallParry = false

    private val layerId = Identifier.fromNamespaceAndPath("riposte", "combat")

    fun register() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(layerId, 1000) { player ->
            PlayerAnimationController(player) { _, _, _ -> PlayState.STOP }.also { controller ->
                controller.addModifierLast(AdjustmentModifier { bone, data ->
                    if (data?.isFirstPersonPass == true && bone == "body" && controller.isFirstPersonFollowsCamera) {
                        Optional.of(AdjustmentModifier.PartModifier(Vec3f.ZERO, Vec3f(0f, 1.75f, -7f)))
                    } else Optional.empty()
                })
            }
        }
    }

    fun play(packet: CombatAnimation) {
        val client = Minecraft.getInstance()
        val player = client.level?.getEntity(packet.entityId) as? AbstractClientPlayer ?: return
        if (packet.clip == "finisher_flash") {
            if (player === client.player) flashAt = now()
            return
        }
        if (packet.clip == "lethal_outline") {
            if (player === client.player) LethalParryOutline.start()
            return
        }
        if (packet.clip == ParryAnimations.FALL || packet.clip in ParryAnimations.ground) {
            ParryParticleEffects.show(player, packet.clip, packet.heavy)
        }
        val controller = PlayerAnimationAccess.getPlayerAnimationLayer(player, layerId) as? PlayerAnimationController ?: return
        if (packet.clip == "finisher_stop") {
            if (player === client.player) {
                look.finish(player, now())
                track = null
            }
            controller.stopTriggeredAnimation()
            return
        }
        val id = Identifier.tryBuild("riposte", packet.clip) ?: return
        val clip = PlayerAnimResources.getAnimation(id) ?: return
        if (player === client.player) {
            track = packet.cameraTrack
            packet.cameraTrack?.takeIf { packet.targetId >= 0 }?.let {
                look.start(player, packet.targetId, it.duration, now())
            }
            if (packet.clip == ParryAnimations.FALL || packet.clip in ParryAnimations.ground) {
                parryAt = now()
                fallParry = packet.clip == ParryAnimations.FALL
                if (!fallParry) flashAt = parryAt
            }
            if (packet.clip == "weapon_kick_hit" || packet.clip == "kick_hit") {
                flashAt = now()
            }
            controller.setFirstPersonModeHandler {
                if (RiposteSettings.client.firstPersonAnimations) RipostePalPlayback.firstPersonMode(it) else FirstPersonMode.NONE
            }
            controller.setFirstPersonConfigurationHandler {
                val arms = RiposteSettings.client.showParryArms || !packet.clip.startsWith("parry_weapon")
                FirstPersonConfiguration(arms, arms, true, true, arms)
            }
        }
        RipostePalPlayback.configureParryView(controller, packet.clip)
        RipostePalPlayback.play(controller, clip)
    }

    fun isFinishing(): Boolean = track != null

    fun reset() {
        LethalParryOutline.clear()
        look.clear()
        track = null
        parryAt = null
        flashAt = null
    }

    fun renderFlash(graphics: GuiGraphicsExtractor) {
        val start = flashAt ?: return
        val client = Minecraft.getInstance()
        if (client.player == null || client.gui.hud.isHidden) return
        val color = CombatFlash.color(now() - start, RiposteSettings.client) ?: return
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), color)
    }

    fun fovOffset(): Float? =
        parryAt?.let { ParryCameraMotion.fovOffset(now() - it, RiposteSettings.client)?.toFloat() }

    fun updateLook(player: AbstractClientPlayer, partialTick: Float) {
        val config = RiposteSettings.client.addons.finishers
        look.update(player, config.cameraLock, config.cameraCenterPanningDurationMs, now(), partialTick)
    }

    fun cameraOffset(player: AbstractClientPlayer, partialTick: Float, firstPerson: Boolean): FinisherCameraOffset? {
        val config = RiposteSettings.client
        val track = track
        if (track != null) {
            val controller = PlayerAnimationAccess.getPlayerAnimationLayer(player, layerId) as? PlayerAnimationController
                ?: return null
            val tick = RipostePalPlayback.equipmentAnimationAge(controller, partialTick) ?: return null
            val head = if (firstPerson && track.trackHead) controller.getBone("head") else null
            return track.sample(tick, firstPerson, config, Math.toDegrees(head?.rotation?.x?.toDouble() ?: 0.0).toFloat(),
                Math.toDegrees(head?.rotation?.y?.toDouble() ?: 0.0).toFloat())
        }
        return parryAt?.let { ParryCameraMotion.sample(it, now(), fallParry, config) }
    }

    private fun now(): Long = System.nanoTime() / 1_000_000
}
