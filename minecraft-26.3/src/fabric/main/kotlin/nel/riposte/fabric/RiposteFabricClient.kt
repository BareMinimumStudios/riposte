package nel.riposte.fabric

import nel.riposte.ParryRequest
import nel.riposte.RiposteSettings
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.KeyMapping
import net.minecraft.resources.Identifier
import com.mojang.blaze3d.platform.InputConstants

class RiposteFabricClient : ClientModInitializer {
    override fun onInitializeClient() {
        RiposteSettings.registerClient()
        val category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("riposte", "keys"))
        val parry = KeyMappingHelper.registerKeyMapping(KeyMapping("key.riposte.parry", InputConstants.KEY_R, category))
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            while (parry.consumeClick()) {
                if (client.player != null && client.gui.screen() == null && ClientPlayNetworking.canSend(ParryRequest.TYPE)) {
                    ClientPlayNetworking.send(ParryRequest)
                }
            }
        }
    }
}
