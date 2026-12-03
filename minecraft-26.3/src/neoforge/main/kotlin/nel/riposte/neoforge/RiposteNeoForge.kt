package nel.riposte.neoforge

import nel.riposte.Accessory
import nel.riposte.RiposteSettings
import nel.riposte.accessoryTabId
import nel.riposte.createAccessoryTab
import nel.riposte.registerAccessoryAttributes
import net.neoforged.api.distmarker.Dist
import net.neoforged.fml.loading.FMLEnvironment
import net.minecraft.core.registries.Registries
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.Item
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.RegisterEvent
import java.util.function.Supplier

@Mod("riposte")
class RiposteNeoForge(bus: IEventBus) {
    init {
        RiposteSettings.registerCommon()
        if (FMLEnvironment.getDist() == Dist.CLIENT) RiposteSettings.registerClient()
        bus.addListener<RegisterEvent> { event ->
            if (event.registryKey == Registries.ATTRIBUTE) registerAccessoryAttributes()
        }
        val register = DeferredRegister.create(Registries.ITEM, "riposte")
        for (accessory in Accessory.entries) {
            register.register<Item>(accessory.path, Supplier(accessory::create))
        }
        register.register(bus)

        val tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, accessoryTabId.namespace)
        tabs.register<CreativeModeTab>(accessoryTabId.path, Supplier { createAccessoryTab(CreativeModeTab.builder()) })
        tabs.register(bus)
    }
}
