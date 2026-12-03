package nel.riposte.neoforge

import nel.riposte.BetterCombatSwing
import nel.riposte.canCameraParry
import nel.riposte.client.config.RiposteClientConfig.ExecutionMode
import nel.riposte.CombatAnimationPlayer
import nel.riposte.CombatAnimation
import nel.riposte.ExecuteFinisher
import nel.riposte.FinisherPromptOverlay
import nel.riposte.FinisherPrompt
import nel.riposte.ParryCooldown
import nel.riposte.ParryCooldownOverlay
import nel.riposte.ParryRequest
import nel.riposte.ParryParticles
import nel.riposte.ParryTrailParticle
import nel.riposte.RiposteSettings
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import net.minecraft.world.InteractionHand
import net.minecraft.world.phys.EntityHitResult
import net.neoforged.neoforge.client.event.InputEvent
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent
import net.neoforged.neoforge.client.event.RenderGuiEvent
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent
import com.mojang.blaze3d.platform.InputConstants

internal object RiposteNeoForgeClient {
    fun register(bus: IEventBus) {
        RiposteSettings.registerClient()
        bus.addListener<RegisterParticleProvidersEvent> { event ->
            event.registerSpriteSet(ParryParticles.heavy) { sprites -> ParryTrailParticle.provider(sprites, true) }
            event.registerSpriteSet(ParryParticles.light) { sprites -> ParryTrailParticle.provider(sprites, false) }
        }
        bus.addListener<FMLClientSetupEvent> { event -> event.enqueueWork(CombatAnimationPlayer::register) }
        bus.addListener<RegisterClientPayloadHandlersEvent> { event ->
            event.register(CombatAnimation.TYPE) { packet, _ -> CombatAnimationPlayer.play(packet) }
            event.register(FinisherPrompt.TYPE) { packet, _ -> FinisherPromptOverlay.targetId = packet.entityId }
            event.register(ParryCooldown.TYPE) { packet, _ -> ParryCooldownOverlay.update(packet) }
        }
        val category = KeyMapping.Category(Identifier.fromNamespaceAndPath("riposte", "keys"))
        val parry = KeyMapping("key.riposte.parry", InputConstants.KEY_R, category)
        val finisher = KeyMapping("key.riposte.finisher", InputConstants.KEY_H, category)
        NeoForge.EVENT_BUS.addListener<RenderGuiEvent.Post> { event ->
            CombatAnimationPlayer.renderFlash(event.guiGraphics)
            ParryCooldownOverlay.render(event.guiGraphics)
            FinisherPromptOverlay.render(event.guiGraphics, event.partialTick.getGameTimeDeltaPartialTick(true), finisher)
        }
        bus.addListener<RegisterKeyMappingsEvent> { event ->
            event.registerCategory(category)
            event.register(parry)
            event.register(finisher)
        }
        NeoForge.EVENT_BUS.addListener<InputEvent.InteractionKeyMappingTriggered> { event ->
            if (!event.isUseItem || event.hand != InteractionHand.MAIN_HAND) return@addListener
            val client = Minecraft.getInstance()
            val hit = client.hitResult as? EntityHitResult ?: return@addListener
            if (canCameraParry(client, hit.entity)) {
                ClientPacketDistributor.sendToServer(ParryRequest)
                event.isCanceled = true
                event.setSwingHand(false)
            }
        }
        NeoForge.EVENT_BUS.addListener<ClientTickEvent.Post> {
            val client = Minecraft.getInstance()
            if (client.player == null) {
                CombatAnimationPlayer.reset()
                ParryCooldownOverlay.reset()
                FinisherPromptOverlay.targetId = -1
            }
            while (finisher.consumeClick()) {
                val target = FinisherPromptOverlay.targetId
                if (target >= 0 && client.player != null && client.gui.screen() == null) {
                    ClientPacketDistributor.sendToServer(ExecuteFinisher(target))
                }
            }
            while (parry.consumeClick()) {
                if (RiposteSettings.client.parryActivation == ExecutionMode.KEYBIND && !BetterCombatSwing.isActive(client) && client.player != null && client.gui.screen() == null) ClientPacketDistributor.sendToServer(ParryRequest)
            }
        }
    }
}
