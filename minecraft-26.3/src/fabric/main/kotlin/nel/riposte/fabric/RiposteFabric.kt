package nel.riposte.fabric

import nel.riposte.Accessory
import net.fabricmc.api.ModInitializer
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries

class RiposteFabric : ModInitializer {
    override fun onInitialize() {
        for (accessory in Accessory.entries) {
            Registry.register(BuiltInRegistries.ITEM, accessory.key, accessory.create())
        }
    }
}
