package nel.riposte

import eu.pb4.trinkets.api.TrinketSlotAccess
import eu.pb4.trinkets.api.TrinketsApi
import eu.pb4.trinkets.api.callback.TrinketCallback
import eu.pb4.trinkets.api.component.TrinketDataComponents
import eu.pb4.trinkets.api.component.TrinketEquippable
import net.minecraft.ChatFormatting
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Rarity
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import java.util.function.Consumer

enum class Accessory(
    val path: String,
    private val rarity: Rarity,
    val slot: String,
    private val single: Boolean = false,
) {
    IRON_GUARD("iron_guard", Rarity.RARE, "riposte/parry"),
    LEATHER_SOCK("leather_sock", Rarity.RARE, "riposte/parry"),
    VOID_GUARD("void_guard", Rarity.EPIC, "riposte/parry"),
    COPPER_GUARD("copper_guard", Rarity.EPIC, "riposte/parry"),
    BLOODLUSTFUL_RING("bloodlustful_ring", Rarity.RARE, "hand/ring", single = true),
    HONORABLE_CAPE("honorable_cape", Rarity.RARE, "chest/cape"),
    NEURAL_LINK("neural_link", Rarity.RARE, "head/hat"),
    SHULKER_HEAD_PLATE("shulker_head_plate", Rarity.EPIC, "chest/charm", single = true);

    val id: Identifier = Identifier.fromNamespaceAndPath("riposte", path)
    val key: ResourceKey<Item> = ResourceKey.create(Registries.ITEM, id)

    fun create(): Item {
        val properties = Item.Properties().setId(key).stacksTo(1).rarity(rarity)
            .component(TrinketDataComponents.EQUIPMENT, TrinketEquippable.DEFAULT.withSlots(slot))
        val item = object : Item(properties) {
            override fun appendHoverText(
                stack: ItemStack, context: Item.TooltipContext, display: TooltipDisplay,
                tooltip: Consumer<Component>, flag: TooltipFlag,
            ) {
                super.appendHoverText(stack, context, display, tooltip, flag)
                tooltip.accept(Component.translatable("tooltip.riposte.slot." + slot.substringAfter('/')).withStyle(ChatFormatting.GOLD))
                if (single) tooltip.accept(Component.translatable("tooltip.riposte.warning.no_stack").withStyle(ChatFormatting.DARK_RED))
            }
        }
        if (single) {
            TrinketCallback.setCallback(item, object : TrinketCallback {
                override fun canEquip(stack: ItemStack, slot: TrinketSlotAccess, entity: LivingEntity): Boolean =
                    slot.cosmetic() || !TrinketsApi.getAttachment(entity).isEquipped(item)
            })
        }
        return item
    }
}
