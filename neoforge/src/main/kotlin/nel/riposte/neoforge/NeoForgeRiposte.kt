package nel.riposte.neoforge

import me.fzzyhmstrs.fzzy_config.api.ConfigApiJava
import nel.riposte.config.RiposteConfig
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.core.particles.SimpleParticleType
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.CreativeModeTabs
import net.minecraft.world.item.TooltipFlag
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent
import net.neoforged.neoforge.common.NeoForge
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
        tabs.register(bus)
        bus.addListener<BuildCreativeModeTabContentsEvent> { event ->
            if (event.tabKey == CreativeModeTabs.COMBAT) {
                accessories.forEach { event.accept(it.get()) }
            }
        }
        sounds.register(bus)
        particles.register(bus)
        NeoForge.EVENT_BUS.addListener(NeoForgeLoot::addAccessoryDrops)
        NeoForgeParry(config).register(bus)
        if (FMLEnvironment.dist == Dist.CLIENT) NeoForgeParryClient.register(bus)
    }

    companion object {
        const val ID = "riposte"
        private lateinit var config: RiposteConfig
        internal fun allowsParryWhileUsingItem() = config.allowParryWhileUsingItem

        private val items = DeferredRegister.createItems(ID)
        private val tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID)
        private val particles = DeferredRegister.create(Registries.PARTICLE_TYPE, ID)
        internal val parryTrail = particles.register("parry_trail") { -> SimpleParticleType(false) }
        internal val parryTrailLight = particles.register("parry_trail_light") { -> SimpleParticleType(false) }
        private val sounds = DeferredRegister.create(Registries.SOUND_EVENT, ID)

        internal val weaponParry = registerSound("weapon_parry")
        internal val normalParry = registerSound("normal_parry")
        internal val kickCombo = registerSound("kick_combo")
        internal val lethalParry = registerSound("lethal_parry")
        internal val cooldownReady = registerSound("cooldown_charge_finish")
        internal val fistReady = registerSound("parry_fist_ready")
        internal val weaponReady = registerSound("parry_weapon_ready")
        internal val parryRoll = registerSound("parry_roll")

        init {
            registerSound("finisher_fist1")
            registerSound("finisher_fist2")
            registerSound("finisher_fist3")
        }

        private fun registerSound(name: String) =
            sounds.register(name) { -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ID, name)) }

        val ironGuard = accessory("iron_guard", Rarity.RARE, tooltip = {
            listOf(text("passive.projectile"), text("modifier.recharge_rate", config.accessories.ironGuard.rechargeRate))
        })
        val leatherSock = accessory("leather_sock", Rarity.RARE, tooltip = { listOf(text("passive.fall")) })
        val voidGuard = accessory("void_guard", Rarity.EPIC, tooltip = {
            listOf(text("passive.all"), text("passive.infinite_kb"), text("modifier.recharge_rate", config.accessories.voidGuard.rechargeRate))
        })
        val copperGuard = accessory("copper_guard", Rarity.EPIC, tooltip = {
            listOf(text("passive.projectile"), text("passive.fall"), text("passive.infinite_kb"), text("modifier.recharge_rate", config.accessories.copperGuard.rechargeRate))
        })
        val bloodlustfulRing = accessory("bloodlustful_ring", Rarity.RARE, unique = true, tooltip = {
            listOf(text("passive.bloodring_1", config.accessories.bloodlustfulRing.windowMultiplier))
        })
        val honorableCape = accessory("honorable_cape", Rarity.RARE, tooltip = {
            listOf(text("passive.charge_meter"), text("passive.damage_dealt", config.accessories.honorableCape.damageDealtMultiplier))
        })
        val neuralLink = accessory("neural_link", Rarity.RARE, tooltip = {
            listOf(text("modifier.recharge_rate_percent", ((config.accessories.neuralLink.rechargeMultiplier - 1) * 100).toInt()))
        })
        val shulkerHeadPlate = accessory("shulker_head_plate", Rarity.EPIC, unique = true,
            tooltip = { listOf(text("passive.head_slot", config.accessories.shulkerHeadPlate.slotBonus)) },
            bonusHeadSlots = { config.accessories.shulkerHeadPlate.slotBonus },
        )

        private val accessories = listOf(
            ironGuard, leatherSock, voidGuard, copperGuard, bloodlustfulRing, honorableCape, neuralLink, shulkerHeadPlate,
        )

        init {
            tabs.register("riposte") { ->
                CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.riposte"))
                    .icon { ItemStack(ironGuard.get()) }
                    .displayItems { _, output -> accessories.forEach { output.accept(it.get()) } }
                    .build()
            }
        }

        private fun text(key: String, vararg args: Any): Component =
            Component.translatable("tooltip.riposte.$key", *args).withStyle(ChatFormatting.GRAY)

        private fun accessory(
            id: String,
            rarity: Rarity,
            unique: Boolean = false,
            tooltip: () -> List<Component> = { emptyList() },
            bonusHeadSlots: () -> Int = { 0 },
        ) = items.registerItem(
            id,
            { settings -> AccessoryItem(settings, unique, tooltip, bonusHeadSlots) },
            Item.Properties().stacksTo(1).rarity(rarity),
        )
    }

    class AccessoryItem(
        settings: Properties,
        private val unique: Boolean,
        private val tooltip: () -> List<Component>,
        private val bonusHeadSlots: () -> Int,
    ) : Item(settings), ICurioItem {
        override fun appendHoverText(stack: ItemStack, context: TooltipContext, lines: MutableList<Component>, flags: TooltipFlag) {
            lines.addAll(tooltip())
            if (unique) lines.add(text("warning.no_stack"))
        }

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
