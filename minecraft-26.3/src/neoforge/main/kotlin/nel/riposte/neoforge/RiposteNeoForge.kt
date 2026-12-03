package nel.riposte.neoforge

import nel.riposte.Accessory
import net.minecraft.core.registries.Registries
import net.minecraft.world.item.Item
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Supplier

@Mod("riposte")
class RiposteNeoForge(bus: IEventBus) {
    init {
        val register = DeferredRegister.create(Registries.ITEM, "riposte")
        for (accessory in Accessory.entries) {
            register.register<Item>(accessory.path, Supplier(accessory::create))
        }
        register.register(bus)
    }
}
