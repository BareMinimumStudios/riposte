package nel.riposte

import java.util.List
import me.fzzyhmstrs.fzzy_config.api.ConfigApiJava
import nel.riposte.config.RiposteConfig
import nel.riposte.item.RiposteAccessoryItem
import nel.riposte.network.RipostePayloads
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents
import net.fabricmc.fabric.api.loot.v3.LootTableEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes
import net.fabricmc.fabric.api.resource.ResourceManagerHelper
import net.minecraft.entity.LivingEntity
import net.minecraft.item.Item
import net.minecraft.item.Item.TooltipContext
import net.minecraft.item.ItemGroups
import net.minecraft.item.ItemStack
import net.minecraft.item.MiningToolItem
import net.minecraft.item.SwordItem
import net.minecraft.item.TridentItem
import net.minecraft.item.tooltip.TooltipType
import net.minecraft.loot.LootPool
import net.minecraft.loot.LootTables
import net.minecraft.loot.condition.RandomChanceLootCondition
import net.minecraft.loot.entry.ItemEntry
import net.minecraft.loot.provider.number.ConstantLootNumberProvider
import net.minecraft.particle.SimpleParticleType
import net.minecraft.registry.Registries
import net.minecraft.registry.Registry
import net.minecraft.registry.RegistryKey
import net.minecraft.resource.ResourceType
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import net.minecraft.text.Text
import net.minecraft.util.Formatting
import net.minecraft.util.Identifier
import net.minecraft.util.Rarity
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class Riposte : ModInitializer {
    override fun onInitialize() {
        CONFIG = ConfigApiJava.registerAndLoadConfig(::RiposteConfig)

        RipostePayloads.registerAll()

        ResourceManagerHelper.get(ResourceType.SERVER_DATA)
            .registerReloadListener(FinisherLoader())

        Registry.register(
            Registries.PARTICLE_TYPE,
            Identifier.of(MOD_ID, "parry_trail"),
            PARRY_TRAIL
        )
        Registry.register(
            Registries.PARTICLE_TYPE,
            Identifier.of(MOD_ID, "parry_trail_light"),
            PARRY_TRAIL_LIGHT
        )

        Registry.register(
            Registries.SOUND_EVENT,
            WEAPON_PARRY_ID,
            WEAPON_PARRY_SOUND
        )
        Registry.register(
            Registries.SOUND_EVENT,
            NORMAL_PARRY_ID,
            NORMAL_PARRY_SOUND
        )
        Registry.register(
            Registries.SOUND_EVENT,
            KICK_COMBO_ID,
            KICK_COMBO_SOUND
        )
        Registry.register(
            Registries.SOUND_EVENT,
            LETHAL_PARRY_ID,
            LETHAL_PARRY_SOUND
        )
        Registry.register(
            Registries.SOUND_EVENT,
            PARRY_FIST_READY_ID,
            PARRY_FIST_READY_SOUND
        )
        Registry.register(
            Registries.SOUND_EVENT,
            PARRY_WEAPON_READY_ID,
            PARRY_WEAPON_READY_SOUND
        )
        Registry.register(
            Registries.SOUND_EVENT,
            PARRY_ROLL_ID,
            PARRY_ROLL_SOUND
        )

        Registry.register(
            Registries.SOUND_EVENT,
            FINISHER_FIST1_ID,
            FINISHER_FIST1_SOUND
        )
        Registry.register(
            Registries.SOUND_EVENT,
            FINISHER_FIST2_ID,
            FINISHER_FIST2_SOUND
        )
        Registry.register(
            Registries.SOUND_EVENT,
            FINISHER_FIST3_ID,
            FINISHER_FIST3_SOUND
        )

        Registry.register(
            Registries.ITEM,
            Identifier.of(MOD_ID, "iron_guard"),
            IRON_GUARD
        )
        Registry.register(
            Registries.ITEM,
            Identifier.of(MOD_ID, "leather_sock"),
            LEATHER_SOCK
        )
        Registry.register(
            Registries.ITEM,
            Identifier.of(MOD_ID, "void_guard"),
            VOID_GUARD
        )
        Registry.register(
            Registries.ITEM,
            Identifier.of(MOD_ID, "copper_guard"),
            COPPER_GUARD
        )
        Registry.register(
            Registries.ITEM,
            Identifier.of(MOD_ID, "bloodlustful_ring"),
            BLOODLUSTFUL_RING
        )
        Registry.register(
            Registries.ITEM,
            Identifier.of(MOD_ID, "honorable_cape"),
            HONORABLE_CAPE
        )
        Registry.register(
            Registries.ITEM,
            Identifier.of(MOD_ID, "neural_link"),
            NEURAL_LINK
        )
        Registry.register(
            Registries.ITEM,
            Identifier.of(MOD_ID, "shulker_head_plate"),
            SHULKER_HEAD_PLATE
        )

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT)
            .register { entries ->
                entries.add(IRON_GUARD)
                entries.add(LEATHER_SOCK)
                entries.add(VOID_GUARD)
                entries.add(COPPER_GUARD)
                entries.add(BLOODLUSTFUL_RING)
                entries.add(HONORABLE_CAPE)
                entries.add(NEURAL_LINK)
                entries.add(SHULKER_HEAD_PLATE)
            }

        ServerPlayNetworking.registerGlobalReceiver(RipostePayloads.ParrySyncPayload.ID) { _, context ->
            context.server().execute {
                val player = context.player()
                if (player !is ParryData || !player.canParry(player.getCalculatedCooldown(CONFIG.parryCooldownMs))) {
                    return@execute
                }

                player.parryTimestamp = System.currentTimeMillis()
                val sound = if (isWeapon(player.mainHandStack)) PARRY_WEAPON_READY_SOUND else PARRY_FIST_READY_SOUND
                val pitch = 1.0f + (player.world.random.nextFloat() - 0.5f) * 0.6f
                player.world.playSound(null, player.blockPos, sound, SoundCategory.PLAYERS, 0.25f, pitch)
            }
        }

        ServerPlayNetworking.registerGlobalReceiver(RipostePayloads.ExecuteFinisherPayload.ID) { payload, context ->
            context.server().execute {
                val player = context.player()
                val config = CONFIG.addons.finishers
                if (!config.enableFinishers || player !is FinisherData || player.isExecutingFinisher) return@execute

                val id = payload.targetId
                val target = player.world.getEntityById(id) as? LivingEntity ?: return@execute
                if (!FinisherEligibility.canTarget(player, target)) return@execute

                val definition = FinisherLoader.getValidFinisher(target, isWeapon(player.mainHandStack)) ?: return@execute
                if (config.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
                    if (player.getFinisherGauge(id) < FinisherEligibility.REQUIRED_GAUGE) return@execute
                    player.consumeFinisherGauge(id, FinisherEligibility.REQUIRED_GAUGE)
                } else {
                    if (player.getParryCount(id) < config.finisherParryCountMax) return@execute
                    player.clearParryCount(id)
                }

                ServerPlayNetworking.send(player, RipostePayloads.SyncFinisherGaugePayload(
                    id, player.getFinisherGauge(id), player.getParryCount(id)
                ))
                player.startFinisher(id, definition.id)
            }
        }

        LootTableEvents.MODIFY.register { key, tableBuilder, _, _ ->
            if (key == LootTables.VILLAGE_WEAPONSMITH_CHEST || key == LootTables.VILLAGE_ARMORER_CHEST ||
                key == LootTables.VILLAGE_TOOLSMITH_CHEST || key == LootTables.STRONGHOLD_CORRIDOR_CHEST ||
                key == LootTables.RUINED_PORTAL_CHEST
            ) {
                tableBuilder.pool(
                    LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                        .conditionally(RandomChanceLootCondition.builder(0.15f))
                        .with(ItemEntry.builder(IRON_GUARD)).build()
                )
            }
            if (key == LootTables.END_CITY_TREASURE_CHEST) {
                tableBuilder.pool(
                    LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                        .conditionally(RandomChanceLootCondition.builder(0.005f))
                        .with(ItemEntry.builder(VOID_GUARD)).build()
                )
            }

            if (key == LootTables.STRONGHOLD_CORRIDOR_CHEST || key == LootTables.STRONGHOLD_CROSSING_CHEST ||
                key == LootTables.END_CITY_TREASURE_CHEST || key == LootTables.ANCIENT_CITY_CHEST
            ) {
                tableBuilder.pool(
                    LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                        .conditionally(RandomChanceLootCondition.builder(0.05f))
                        .with(ItemEntry.builder(COPPER_GUARD)).build()
                )
            }

            if (key == LootTables.ANCIENT_CITY_CHEST) {
                tableBuilder.pool(
                    LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                        .conditionally(RandomChanceLootCondition.builder(0.08f))
                        .with(ItemEntry.builder(NEURAL_LINK)).build()
                )
            }

            if (key == LootTables.END_CITY_TREASURE_CHEST) {
                tableBuilder.pool(
                    LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                        .conditionally(RandomChanceLootCondition.builder(0.05f))
                        .with(ItemEntry.builder(SHULKER_HEAD_PLATE)).build()
                )
            }

            val genericTreasureChests =
                List.of<RegistryKey<net.minecraft.loot.LootTable?>?>(
                    LootTables.SIMPLE_DUNGEON_CHEST, LootTables.ABANDONED_MINESHAFT_CHEST,
                    LootTables.DESERT_PYRAMID_CHEST, LootTables.JUNGLE_TEMPLE_CHEST,
                    LootTables.BURIED_TREASURE_CHEST, LootTables.SHIPWRECK_TREASURE_CHEST,
                    LootTables.ANCIENT_CITY_CHEST, LootTables.END_CITY_TREASURE_CHEST,
                    LootTables.BASTION_TREASURE_CHEST, LootTables.STRONGHOLD_CORRIDOR_CHEST
                )
            for (tableKey in genericTreasureChests) {
                if (key == tableKey) {
                    tableBuilder.pool(
                        LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                            .conditionally(RandomChanceLootCondition.builder(0.03f))
                            .with(ItemEntry.builder(BLOODLUSTFUL_RING)).build()
                    )

                    tableBuilder.pool(
                        LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                            .conditionally(RandomChanceLootCondition.builder(0.03f))
                            .with(ItemEntry.builder(HONORABLE_CAPE)).build()
                    )
                }
            }
        }
    }

    private fun isWeapon(stack: ItemStack): Boolean {
        val item = stack.item
        return item is SwordItem || item is MiningToolItem || item is TridentItem
    }

    companion object {
        const val MOD_ID: String = "riposte"
        @JvmField val LOGGER: Logger = LoggerFactory.getLogger(MOD_ID)

        @JvmField var CONFIG: RiposteConfig = RiposteConfig()

        @JvmField val PARRY_TRAIL: SimpleParticleType = FabricParticleTypes.simple()
        @JvmField val PARRY_TRAIL_LIGHT: SimpleParticleType = FabricParticleTypes.simple()

        @JvmField val WEAPON_PARRY_ID: Identifier =
            Identifier.of(MOD_ID, "weapon_parry")
        @JvmField val WEAPON_PARRY_SOUND: SoundEvent =
            SoundEvent.of(WEAPON_PARRY_ID)

        @JvmField val NORMAL_PARRY_ID: Identifier =
            Identifier.of(MOD_ID, "normal_parry")
        @JvmField val NORMAL_PARRY_SOUND: SoundEvent =
            SoundEvent.of(NORMAL_PARRY_ID)

        @JvmField val KICK_COMBO_ID: Identifier =
            Identifier.of(MOD_ID, "kick_combo")
        @JvmField val KICK_COMBO_SOUND: SoundEvent =
            SoundEvent.of(KICK_COMBO_ID)

        @JvmField val LETHAL_PARRY_ID: Identifier =
            Identifier.of(MOD_ID, "lethal_parry")
        @JvmField val LETHAL_PARRY_SOUND: SoundEvent =
            SoundEvent.of(LETHAL_PARRY_ID)

        @JvmField val PARRY_FIST_READY_ID: Identifier =
            Identifier.of(MOD_ID, "parry_fist_ready")
        @JvmField val PARRY_FIST_READY_SOUND: SoundEvent =
            SoundEvent.of(PARRY_FIST_READY_ID)

        @JvmField val PARRY_WEAPON_READY_ID: Identifier =
            Identifier.of(MOD_ID, "parry_weapon_ready")
        @JvmField val PARRY_WEAPON_READY_SOUND: SoundEvent =
            SoundEvent.of(PARRY_WEAPON_READY_ID)

        @JvmField val PARRY_ROLL_ID: Identifier =
            Identifier.of(MOD_ID, "parry_roll")
        @JvmField val PARRY_ROLL_SOUND: SoundEvent =
            SoundEvent.of(PARRY_ROLL_ID)

        @JvmField val FINISHER_FIST1_ID: Identifier =
            Identifier.of(MOD_ID, "finisher_fist1")
        @JvmField val FINISHER_FIST1_SOUND: SoundEvent =
            SoundEvent.of(FINISHER_FIST1_ID)

        @JvmField val FINISHER_FIST2_ID: Identifier =
            Identifier.of(MOD_ID, "finisher_fist2")
        @JvmField val FINISHER_FIST2_SOUND: SoundEvent =
            SoundEvent.of(FINISHER_FIST2_ID)

        @JvmField val FINISHER_FIST3_ID: Identifier =
            Identifier.of(MOD_ID, "finisher_fist3")
        @JvmField val FINISHER_FIST3_SOUND: SoundEvent =
            SoundEvent.of(FINISHER_FIST3_ID)

        @JvmField val IRON_GUARD: Item = object : RiposteAccessoryItem(
            Item.Settings().maxCount(1).rarity(Rarity.RARE),
            "parry",
            null
        ) {
            public override fun appendTooltip(
                stack: ItemStack?,
                context: TooltipContext?,
                tooltip: MutableList<Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    Text.translatable("tooltip.riposte.passive.projectile")
                        .formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.recharge_rate",
                        CONFIG.accessories.ironGuard.rechargeRate
                    ).formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.knockback",
                        CONFIG.accessories.ironGuard.knockbackMultiplier
                    ).formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.invuln_time",
                        CONFIG.accessories.ironGuard.invulnTimeTicks / 20.0f
                    ).formatted(Formatting.BLUE)
                )
            }
        }

        @JvmField val LEATHER_SOCK: Item = object : RiposteAccessoryItem(
            Item.Settings().maxCount(1).rarity(Rarity.RARE),
            "parry",
            null
        ) {
            public override fun appendTooltip(
                stack: ItemStack?,
                context: TooltipContext?,
                tooltip: MutableList<Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    Text.translatable("tooltip.riposte.passive.fall")
                        .formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.speed_on_fall_parry",
                        (CONFIG.accessories.leatherSocks.speedMultiplier * 100) as kotlin.Int,
                        CONFIG.accessories.leatherSocks.speedDurationTicks / 20.0f
                    ).formatted(Formatting.BLUE)
                )
            }
        }

        @JvmField val VOID_GUARD: Item = object : RiposteAccessoryItem(
            Item.Settings().maxCount(1).rarity(Rarity.EPIC),
            "parry",
            null
        ) {
            public override fun appendTooltip(
                stack: ItemStack?,
                context: TooltipContext?,
                tooltip: MutableList<Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    Text.translatable("tooltip.riposte.passive.all")
                        .formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable("tooltip.riposte.passive.infinite_kb")
                        .formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.recharge_rate",
                        CONFIG.accessories.voidGuard.rechargeRate
                    ).formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.invuln_time",
                        CONFIG.accessories.voidGuard.invulnTimeTicks / 20.0f
                    ).formatted(Formatting.BLUE)
                )
            }
        }

        @JvmField val COPPER_GUARD: Item = object : RiposteAccessoryItem(
            Item.Settings().maxCount(1).rarity(Rarity.EPIC),
            "parry",
            null
        ) {
            public override fun appendTooltip(
                stack: ItemStack?,
                context: TooltipContext?,
                tooltip: MutableList<Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    Text.translatable("tooltip.riposte.passive.projectile")
                        .formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable("tooltip.riposte.passive.fall")
                        .formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable("tooltip.riposte.passive.infinite_kb")
                        .formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.recharge_rate",
                        CONFIG.accessories.copperGuard.rechargeRate
                    ).formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.invuln_time",
                        CONFIG.accessories.copperGuard.invulnTimeTicks / 20.0f
                    ).formatted(Formatting.BLUE)
                )
            }
        }

        @JvmField val BLOODLUSTFUL_RING: Item = object : RiposteAccessoryItem(
            Item.Settings().maxCount(1).rarity(Rarity.RARE),
            "ring",
            null
        ) {
            public override fun appendTooltip(
                stack: ItemStack?,
                context: TooltipContext?,
                tooltip: MutableList<Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.passive.bloodring_1",
                        CONFIG.accessories.bloodlustfulRing.windowMultiplier
                    ).formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.kick_damage",
                        CONFIG.accessories.bloodlustfulRing.kickDamageMultiplier
                    ).formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.debuff.damage_taken",
                        CONFIG.accessories.bloodlustfulRing.damageTakenMultiplier
                    ).formatted(Formatting.DARK_RED)
                )
                tooltip.add(
                    Text.translatable("tooltip.riposte.warning.no_stack")
                        .formatted(Formatting.DARK_RED)
                )
            }
        }

        @JvmField val HONORABLE_CAPE: Item = object : RiposteAccessoryItem(
            Item.Settings().maxCount(1).rarity(Rarity.RARE),
            "cape",
            null
        ) {
            public override fun appendTooltip(
                stack: ItemStack?,
                context: TooltipContext?,
                tooltip: MutableList<Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    Text.translatable("tooltip.riposte.passive.charge_meter")
                        .formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.passive.damage_dealt",
                        CONFIG.accessories.honorableCape.damageDealtMultiplier
                    ).formatted(Formatting.BLUE)
                )
            }
        }

        @JvmField val NEURAL_LINK: Item = object : RiposteAccessoryItem(
            Item.Settings().maxCount(1).rarity(Rarity.RARE),
            "hat",
            null
        ) {
            public override fun appendTooltip(
                stack: ItemStack?,
                context: TooltipContext?,
                tooltip: MutableList<Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.recharge_rate_percent",
                        ((CONFIG.accessories.neuralLink.rechargeMultiplier - 1.0) * 100) as kotlin.Int
                    ).formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.auto_fall_parry",
                        (CONFIG.accessories.neuralLink.autoParryChance * 100) as kotlin.Int
                    ).formatted(Formatting.BLUE)
                )
            }
        }

        @JvmField val SHULKER_HEAD_PLATE: Item = object : RiposteAccessoryItem(
            Item.Settings().maxCount(1).rarity(Rarity.EPIC),
            "charm",
            "head/hat"
        ) {
            override val bonusSlotCount: Int
                get() = CONFIG.accessories.shulkerHeadPlate.slotBonus

            public override fun appendTooltip(
                stack: ItemStack?,
                context: TooltipContext?,
                tooltip: MutableList<Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.passive.head_slot",
                        CONFIG.accessories.shulkerHeadPlate.slotBonus
                    ).formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.attack_speed_on_kick_combo",
                        (CONFIG.accessories.shulkerHeadPlate.attackSpeedBoost * 100) as kotlin.Int,
                        CONFIG.accessories.shulkerHeadPlate.attackSpeedDurationTicks / 20.0f
                    ).formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable("tooltip.riposte.warning.no_stack")
                        .formatted(Formatting.DARK_RED)
                )
            }
        }
    }
}