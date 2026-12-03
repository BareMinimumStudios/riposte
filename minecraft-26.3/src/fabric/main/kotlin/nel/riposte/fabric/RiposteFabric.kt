package nel.riposte.fabric

import nel.riposte.Accessory
import nel.riposte.RiposteSettings
import nel.riposte.registerAccessoryAttributes
import net.fabricmc.api.ModInitializer
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries

class RiposteFabric : ModInitializer {
    override fun onInitialize() {
        RiposteSettings.registerCommon()
        registerAccessoryAttributes()
        for (accessory in Accessory.entries) {
            Registry.register(BuiltInRegistries.ITEM, accessory.key, accessory.create())
        }
    }
}
