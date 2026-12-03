package nel.riposte.fabric

import nel.riposte.RiposteSettings
import net.fabricmc.api.ClientModInitializer

class RiposteFabricClient : ClientModInitializer {
    override fun onInitializeClient() = RiposteSettings.registerClient()
}
