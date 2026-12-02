package nel.riposte.item

import com.google.common.collect.Multimap
import dev.emi.trinkets.api.SlotAttributes
import dev.emi.trinkets.api.SlotReference
import dev.emi.trinkets.api.TrinketItem
import dev.emi.trinkets.api.TrinketsApi
import nel.riposte.Riposte
import net.minecraft.entity.LivingEntity
import net.minecraft.entity.attribute.EntityAttribute
import net.minecraft.entity.attribute.EntityAttributeModifier
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.item.ItemStack
import net.minecraft.item.tooltip.TooltipType
import net.minecraft.registry.entry.RegistryEntry
import net.minecraft.text.Text
import net.minecraft.util.Formatting
import net.minecraft.util.Identifier

open class RiposteAccessoryItem(settings: Settings, private val targetSlot: String?, private val bonusSlot: String?) :
    TrinketItem(settings) {
    protected open val bonusSlotCount: Int
        get() = 1

    override fun canEquip(stack: ItemStack, slot: SlotReference, entity: LivingEntity?): Boolean {
        if (stack.isOf(Riposte.BLOODLUSTFUL_RING) || stack.isOf(Riposte.SHULKER_HEAD_PLATE)) {
            val comp = TrinketsApi.getTrinketComponent(entity).orElse(null)
            if (comp != null && comp.isEquipped(stack.getItem())) {
                return false
            }
        }

        val slotName = slot.inventory().getSlotType().getName()
        val groupName = slot.inventory().getSlotType().getGroup()
        if (this.targetSlot != null) {
            if (this.targetSlot == slotName || this.targetSlot == groupName + "/" + slotName) {
                return true
            }
        }
        return super.canEquip(stack, slot, entity)
    }

    override fun onUnequip(stack: ItemStack?, slot: SlotReference?, entity: LivingEntity?) {
        if (this.bonusSlot != null && entity is PlayerEntity && !entity.getWorld().isClient) {
            val comp = TrinketsApi.getTrinketComponent(entity).orElse(null)
            if (comp != null) {
                val groupSlot: Array<String?> =
                    this.bonusSlot.split("/".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
                if (groupSlot.size == 2) {
                    val group = comp.getInventory().get(groupSlot[0])
                    if (group != null) {
                        val inv = group.get(groupSlot[1])
                        if (inv != null && inv.size() > 1) {
                            val lastIdx = inv.size() - 1
                            val inBonus = inv.getStack(lastIdx)
                            if (!inBonus.isEmpty()) {
                                inv.setStack(lastIdx, ItemStack.EMPTY)
                                entity.getInventory().offerOrDrop(inBonus)
                            }
                        }
                    }
                }
            }
        }
        super.onUnequip(stack, slot, entity)
    }

    override fun getModifiers(
        stack: ItemStack?,
        slot: SlotReference?,
        entity: LivingEntity?,
        id: Identifier?
    ): Multimap<RegistryEntry<EntityAttribute?>?, EntityAttributeModifier?>? {
        val modifiers = super.getModifiers(stack, slot, entity, id)
        val bonusAmount = this.bonusSlotCount
        if (this.bonusSlot != null && !this.bonusSlot.isEmpty() && bonusAmount > 0) {
            SlotAttributes.addSlotModifier(
                modifiers,
                this.bonusSlot,
                id,
                bonusAmount.toDouble(),
                EntityAttributeModifier.Operation.ADD_VALUE
            )
        }

        return modifiers
    }

    override fun appendTooltip(
        stack: ItemStack?,
        context: TooltipContext?,
        tooltip: MutableList<Text?>,
        type: TooltipType?
    ) {
        tooltip.add(Text.empty())
        tooltip.add(Text.translatable("tooltip.riposte.slot." + this.targetSlot).formatted(Formatting.GOLD))
        super.appendTooltip(stack, context, tooltip, type)
    }
}