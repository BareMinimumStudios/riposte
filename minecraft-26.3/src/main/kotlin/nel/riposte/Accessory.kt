package nel.riposte

import eu.pb4.trinkets.api.SlotAttributes
import eu.pb4.trinkets.api.TrinketSlotAccess
import eu.pb4.trinkets.api.TrinketsApi
import eu.pb4.trinkets.api.callback.TrinketCallback
import eu.pb4.trinkets.api.component.TrinketDataComponents
import eu.pb4.trinkets.api.component.TrinketEquippable
import net.minecraft.ChatFormatting
import net.minecraft.core.Holder
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.Attribute
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Rarity
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import java.util.function.BiConsumer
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
            @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
            override fun appendHoverText(
                stack: ItemStack, context: Item.TooltipContext, display: TooltipDisplay,
                tooltip: Consumer<Component>, flag: TooltipFlag,
            ) {
                super.appendHoverText(stack, context, display, tooltip, flag)
                tooltip.accept(Component.translatable("tooltip.riposte.slot." + slot.substringAfter('/')).withStyle(ChatFormatting.GOLD))
                appendAccessoryTooltip(tooltip)
            }
        }
        if (single) {
            TrinketCallback.setCallback(item, object : TrinketCallback {
                override fun canEquip(stack: ItemStack, slot: TrinketSlotAccess, entity: LivingEntity): Boolean =
                    slot.cosmetic() || !TrinketsApi.getAttachment(entity).isEquipped(item)

                override fun forEachTrinketModifier(
                    stack: ItemStack, slot: TrinketSlotAccess, entity: LivingEntity, id: Identifier,
                    consumer: BiConsumer<Holder<Attribute>, AttributeModifier>,
                ) {
                    if (this@Accessory != SHULKER_HEAD_PLATE || slot.cosmetic()) return
                    val bonus = RiposteSettings.main.accessories.shulkerHeadPlate.slotBonus
                    if (bonus > 0) {
                        consumer.accept(extraHatSlot, AttributeModifier(id, bonus.toDouble(), AttributeModifier.Operation.ADD_VALUE))
                    }
                }
            })
        }
        return item
    }

    private fun appendAccessoryTooltip(tooltip: Consumer<Component>) {
        val config = RiposteSettings.main.accessories
        when (this) {
            IRON_GUARD -> {
                tooltip.line("passive.projectile")
                tooltip.line("modifier.recharge_rate", config.ironGuard.rechargeRate)
                tooltip.line("modifier.knockback", config.ironGuard.knockbackMultiplier)
                tooltip.line("modifier.invuln_time", config.ironGuard.invulnTimeTicks / 20f)
            }
            LEATHER_SOCK -> {
                tooltip.line("passive.fall")
                tooltip.line("modifier.speed_on_fall_parry", (config.leatherSocks.speedMultiplier * 100).toInt(), config.leatherSocks.speedDurationTicks / 20f)
            }
            VOID_GUARD -> {
                tooltip.line("passive.all")
                tooltip.line("passive.infinite_kb")
                tooltip.line("modifier.recharge_rate", config.voidGuard.rechargeRate)
                tooltip.line("modifier.invuln_time", config.voidGuard.invulnTimeTicks / 20f)
            }
            COPPER_GUARD -> {
                tooltip.line("passive.projectile")
                tooltip.line("passive.fall")
                tooltip.line("passive.infinite_kb")
                tooltip.line("modifier.recharge_rate", config.copperGuard.rechargeRate)
                tooltip.line("modifier.invuln_time", config.copperGuard.invulnTimeTicks / 20f)
            }
            BLOODLUSTFUL_RING -> {
                tooltip.line("passive.bloodring_1", config.bloodlustfulRing.windowMultiplier)
                tooltip.line("modifier.kick_damage", config.bloodlustfulRing.kickDamageMultiplier)
                tooltip.accept(Component.translatable("tooltip.riposte.debuff.damage_taken", config.bloodlustfulRing.damageTakenMultiplier).withStyle(ChatFormatting.DARK_RED))
            }
            HONORABLE_CAPE -> {
                tooltip.line("passive.charge_meter")
                tooltip.line("passive.damage_dealt", config.honorableCape.damageDealtMultiplier)
            }
            NEURAL_LINK -> {
                tooltip.line("modifier.recharge_rate_percent", ((config.neuralLink.rechargeMultiplier - 1) * 100).toInt())
                tooltip.line("modifier.auto_fall_parry", (config.neuralLink.autoParryChance * 100).toInt())
            }
            SHULKER_HEAD_PLATE -> {
                tooltip.line("passive.head_slot", config.shulkerHeadPlate.slotBonus)
                tooltip.line("modifier.attack_speed_on_kick_combo", (config.shulkerHeadPlate.attackSpeedBoost * 100).toInt(), config.shulkerHeadPlate.attackSpeedDurationTicks / 20f)
            }
        }
        if (single) {
            tooltip.accept(Component.translatable("tooltip.riposte.warning.no_stack").withStyle(ChatFormatting.DARK_RED))
        }
    }
}

private lateinit var extraHatSlot: Holder<Attribute>

internal fun registerAccessoryAttributes() {
    extraHatSlot = SlotAttributes.createAttributeForSlot("head/hat")
}

private fun Consumer<Component>.line(key: String, vararg args: Any) {
    accept(Component.translatable("tooltip.riposte.$key", *args).withStyle(ChatFormatting.BLUE))
}
