package nel.riposte.neoforge

import nel.riposte.ParryCooldown
import nel.riposte.ParryCooldownOverlay
import nel.riposte.ParryRequest
import nel.riposte.RiposteSettings
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.client.event.RenderGuiEvent
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import net.neoforged.neoforge.common.NeoForge
import com.mojang.blaze3d.platform.InputConstants

internal object RiposteNeoForgeClient {
    fun register(bus: IEventBus) {
        RiposteSettings.registerClient()
        bus.addListener<RegisterClientPayloadHandlersEvent> { event ->
            event.register(ParryCooldown.TYPE) { packet, _ -> ParryCooldownOverlay.update(packet) }
        }
        NeoForge.EVENT_BUS.addListener<RenderGuiEvent.Post> { event ->
            ParryCooldownOverlay.render(event.guiGraphics)
        }
        val category = KeyMapping.Category(Identifier.fromNamespaceAndPath("riposte", "keys"))
        val parry = KeyMapping("key.riposte.parry", InputConstants.KEY_R, category)
        bus.addListener<RegisterKeyMappingsEvent> { event ->
            event.registerCategory(category)
            event.register(parry)
        }
        NeoForge.EVENT_BUS.addListener<ClientTickEvent.Post> {
            val client = Minecraft.getInstance()
            if (client.player == null) ParryCooldownOverlay.reset()
            while (parry.consumeClick()) {
                if (client.player != null && client.gui.screen() == null) ClientPacketDistributor.sendToServer(ParryRequest)
            }
        }
    }
}
