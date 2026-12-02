package nel.riposte.neoforge

import me.fzzyhmstrs.fzzy_config.api.ConfigApiJava
import nel.riposte.config.RiposteConfig
import net.minecraft.resources.ResourceLocation
import net.minecraft.core.registries.Registries
import net.minecraft.sounds.SoundEvent
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Rarity
import net.neoforged.api.distmarker.Dist
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.registries.DeferredRegister
import top.theillusivec4.curios.api.CuriosApi
import top.theillusivec4.curios.api.SlotContext
import top.theillusivec4.curios.api.type.capability.ICurioItem

@Mod(NeoForgeRiposte.ID)
class NeoForgeRiposte(bus: IEventBus) {
    init {
        config = ConfigApiJava.registerAndLoadConfig(::RiposteConfig)
        items.register(bus)
        sounds.register(bus)
        NeoForgeParry(config).register(bus)
        if (FMLEnvironment.dist == Dist.CLIENT) NeoForgeParryClient.register(bus)
    }

    companion object {
        const val ID = "riposte"
        private lateinit var config: RiposteConfig
        private val items = DeferredRegister.createItems(ID)
        private val sounds = DeferredRegister.create(Registries.SOUND_EVENT, ID)

        init {
            for (name in listOf("finisher_fist1", "finisher_fist2", "finisher_fist3")) {
                val id = ResourceLocation.fromNamespaceAndPath(ID, name)
                sounds.register(name) { -> SoundEvent.createVariableRangeEvent(id) }
            }
        }

        val ironGuard = accessory("iron_guard", Rarity.RARE)
        val leatherSock = accessory("leather_sock", Rarity.RARE)
        val voidGuard = accessory("void_guard", Rarity.EPIC)
        val copperGuard = accessory("copper_guard", Rarity.EPIC)
        val bloodlustfulRing = accessory("bloodlustful_ring", Rarity.RARE, unique = true)
        val honorableCape = accessory("honorable_cape", Rarity.RARE)
        val neuralLink = accessory("neural_link", Rarity.RARE)
        val shulkerHeadPlate = accessory("shulker_head_plate", Rarity.EPIC, unique = true) { config.accessories.shulkerHeadPlate.slotBonus }

        private fun accessory(
            id: String,
            rarity: Rarity,
            unique: Boolean = false,
            bonusHeadSlots: () -> Int = { 0 },
        ) = items.registerItem(
            id,
            { settings -> AccessoryItem(settings, unique, bonusHeadSlots) },
            Item.Properties().stacksTo(1).rarity(rarity),
        )
    }

    class AccessoryItem(
        settings: Properties,
        private val unique: Boolean,
        private val bonusHeadSlots: () -> Int,
    ) : Item(settings), ICurioItem {
        override fun getAttributeModifiers(context: SlotContext, id: ResourceLocation, stack: ItemStack) =
            super<ICurioItem>.getAttributeModifiers(context, id, stack).also { modifiers ->
                val count = bonusHeadSlots()
                if (count > 0) {
                    CuriosApi.addSlotModifier(modifiers, "head", id, count.toDouble(), AttributeModifier.Operation.ADD_VALUE)
                }
            }

        override fun canEquip(context: SlotContext, stack: ItemStack): Boolean =
            !unique || CuriosApi.getCuriosInventory(context.entity())
                .map { inventory -> inventory.findFirstCurio(this).isEmpty }
                .orElse(true)
    }
}
