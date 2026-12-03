package nel.riposte.fabric

import nel.riposte.BetterCombatSwing
import nel.riposte.CombatAnimationPlayer
import nel.riposte.CombatAnimation
import nel.riposte.ExecuteFinisher
import nel.riposte.FinisherPromptOverlay
import nel.riposte.FinisherPrompt
import nel.riposte.ParryCooldown
import nel.riposte.ParryCooldownOverlay
import nel.riposte.ParryRequest
import nel.riposte.RiposteSettings
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.minecraft.client.KeyMapping
import net.minecraft.resources.Identifier
import com.mojang.blaze3d.platform.InputConstants

class RiposteFabricClient : ClientModInitializer {
    override fun onInitializeClient() {
        RiposteSettings.registerClient()
        CombatAnimationPlayer.register()
        ClientPlayNetworking.registerGlobalReceiver(CombatAnimation.TYPE) { packet, _ -> CombatAnimationPlayer.play(packet) }
        ClientPlayNetworking.registerGlobalReceiver(ParryCooldown.TYPE) { packet, _ -> ParryCooldownOverlay.update(packet) }
        ClientPlayNetworking.registerGlobalReceiver(FinisherPrompt.TYPE) { packet, _ -> FinisherPromptOverlay.targetId = packet.entityId }
        val category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("riposte", "keys"))
        val parry = KeyMappingHelper.registerKeyMapping(KeyMapping("key.riposte.parry", InputConstants.KEY_R, category))
        val finisher = KeyMappingHelper.registerKeyMapping(KeyMapping("key.riposte.finisher", InputConstants.KEY_H, category))
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("riposte", "combat_hud")) { graphics, tick ->
            ParryCooldownOverlay.render(graphics)
            FinisherPromptOverlay.render(graphics, tick.getGameTimeDeltaPartialTick(true), finisher)
        }
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            if (client.player == null) {
                CombatAnimationPlayer.reset()
                ParryCooldownOverlay.reset()
                FinisherPromptOverlay.targetId = -1
            }
            while (finisher.consumeClick()) {
                val target = FinisherPromptOverlay.targetId
                if (target >= 0 && client.player != null && client.gui.screen() == null && ClientPlayNetworking.canSend(ExecuteFinisher.TYPE)) {
                    ClientPlayNetworking.send(ExecuteFinisher(target))
                }
            }
            while (parry.consumeClick()) {
                if (!BetterCombatSwing.isActive(client) && client.player != null && client.gui.screen() == null && ClientPlayNetworking.canSend(ParryRequest.TYPE)) {
                    ClientPlayNetworking.send(ParryRequest)
                }
            }
        }
    }
}
