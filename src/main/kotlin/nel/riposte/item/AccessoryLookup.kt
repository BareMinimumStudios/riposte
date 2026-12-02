package nel.riposte.item

import dev.emi.trinkets.api.TrinketComponent
import dev.emi.trinkets.api.TrinketsApi
import net.minecraft.entity.LivingEntity
import net.minecraft.item.Item

interface EquippedAccessories {
    fun isEquipped(item: Item): Boolean
    fun countEquipped(item: Item): Int
}

object AccessoryLookup {
    @JvmStatic
    fun find(entity: LivingEntity): EquippedAccessories? =
        TrinketsApi.getTrinketComponent(entity).orElse(null)?.let(::TrinketsAccessories)

    private class TrinketsAccessories(private val component: TrinketComponent) : EquippedAccessories {
        override fun isEquipped(item: Item): Boolean = component.isEquipped(item)
        override fun countEquipped(item: Item): Int = component.getEquipped(item).size
    }
}
