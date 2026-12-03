package nel.riposte

import me.fzzyhmstrs.fzzy_config.api.ConfigApiJava
import nel.riposte.config.RiposteConfig
import nel.riposte.item.RiposteAccessoryItem
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents
import net.fabricmc.fabric.api.loot.v2.LootTableEvents
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes
import net.fabricmc.fabric.api.resource.ResourceManagerHelper
import net.minecraft.entity.LivingEntity
import net.minecraft.item.Item
import net.minecraft.client.item.TooltipContext
import net.minecraft.item.ItemGroups
import net.minecraft.item.ItemStack
import net.minecraft.item.MiningToolItem
import net.minecraft.item.SwordItem
import net.minecraft.item.TridentItem
import net.minecraft.loot.LootPool
import net.minecraft.loot.LootTables
import net.minecraft.loot.condition.RandomChanceLootCondition
import net.minecraft.loot.entry.ItemEntry
import net.minecraft.loot.provider.number.ConstantLootNumberProvider
import net.minecraft.particle.DefaultParticleType
import net.minecraft.registry.Registries
import net.minecraft.registry.Registry
import net.minecraft.resource.ResourceType
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import net.minecraft.text.Text
import net.minecraft.util.Formatting
import net.minecraft.util.Identifier
import net.minecraft.util.Rarity
import net.minecraft.world.World
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class Riposte : ModInitializer {
    override fun onInitialize() {
        CONFIG = ConfigApiJava.registerAndLoadConfig(::RiposteConfig)
        ResourceManagerHelper.get(ResourceType.SERVER_DATA).registerReloadListener(FinisherLoader())
        Registry.register(Registries.PARTICLE_TYPE, Identifier(MOD_ID, "parry_trail"), PARRY_TRAIL)
        Registry.register(Registries.PARTICLE_TYPE, Identifier(MOD_ID, "parry_trail_light"), PARRY_TRAIL_LIGHT)

        for (event in listOf(
            WEAPON_PARRY_SOUND, NORMAL_PARRY_SOUND, KICK_COMBO_SOUND, LETHAL_PARRY_SOUND,
            PARRY_FIST_READY_SOUND, PARRY_WEAPON_READY_SOUND, PARRY_ROLL_SOUND,
            FINISHER_FIST1_SOUND, FINISHER_FIST2_SOUND, FINISHER_FIST3_SOUND,
        )) {
            Registry.register(Registries.SOUND_EVENT, event.id, event)
        }

        val items = linkedMapOf(
            "iron_guard" to IRON_GUARD,
            "leather_sock" to LEATHER_SOCK,
            "void_guard" to VOID_GUARD,
            "copper_guard" to COPPER_GUARD,
            "bloodlustful_ring" to BLOODLUSTFUL_RING,
            "honorable_cape" to HONORABLE_CAPE,
            "neural_link" to NEURAL_LINK,
            "shulker_head_plate" to SHULKER_HEAD_PLATE,
        )
        for ((path, item) in items) {
            Registry.register(Registries.ITEM, Identifier(MOD_ID, path), item)
        }
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register { entries ->
            items.values.forEach { entries.add(it) }
        }

        registerHandlers()
        registerLoot()
    }

    private fun registerHandlers() {
        ServerPlayNetworking.registerGlobalReceiver(PARRY_SYNC_PACKET) { server, player, _, buf, _ ->
            if (buf.isReadable) return@registerGlobalReceiver
            server.execute {
                val state = player as? ParryData ?: return@execute
                if (!player.isAlive || player.isSpectator || !state.canParry(state.getCalculatedCooldown(CONFIG.parryCooldownMs))) {
                    return@execute
                }
                state.parryTimestamp = System.currentTimeMillis()
                val pitch = 1f + (player.world.random.nextFloat() - 0.5f) * 0.6f
                val sound = if (isWeapon(player.mainHandStack)) PARRY_WEAPON_READY_SOUND else PARRY_FIST_READY_SOUND
                player.world.playSound(null, player.blockPos, sound, SoundCategory.PLAYERS, 0.25f, pitch)
            }
        }
        ServerPlayNetworking.registerGlobalReceiver(EXECUTE_FINISHER_PACKET) { server, player, _, buf, _ ->
            if (buf.readableBytes() != Int.SIZE_BYTES) return@registerGlobalReceiver
            val targetId = buf.readInt()
            server.execute {
                val options = CONFIG.addons.finishers
                val state = player as? FinisherData ?: return@execute
                if (!options.enableFinishers || state.isExecutingFinisher) return@execute
                val target = player.world.getEntityById(targetId) as? LivingEntity ?: return@execute
                if (!FinisherEligibility.canTarget(player, target)) return@execute
                val definition = FinisherLoader.getValidFinisher(target, isWeapon(player.mainHandStack)) ?: return@execute
                val finisherId = definition.id ?: return@execute

                if (options.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
                    if (state.getFinisherGauge(targetId) < FinisherEligibility.REQUIRED_GAUGE) return@execute
                    state.consumeFinisherGauge(targetId, FinisherEligibility.REQUIRED_GAUGE)
                } else {
                    if (state.getParryCount(targetId) < options.finisherParryCountMax) return@execute
                    state.clearParryCount(targetId)
                }
                val sync = PacketByteBufs.create()
                sync.writeInt(targetId)
                sync.writeFloat(state.getFinisherGauge(targetId))
                sync.writeInt(state.getParryCount(targetId))
                ServerPlayNetworking.send(player, SYNC_FINISHER_GAUGE_PACKET, sync)
                state.startFinisher(targetId, finisherId)
            }
        }
    }

    private fun registerLoot() {
        val ironChests = setOf(
            LootTables.VILLAGE_WEAPONSMITH_CHEST, LootTables.VILLAGE_ARMORER_CHEST, LootTables.VILLAGE_TOOLSMITH_CHEST,
            LootTables.STRONGHOLD_CORRIDOR_CHEST, LootTables.RUINED_PORTAL_CHEST,
        )
        val copperChests = setOf(
            LootTables.STRONGHOLD_CORRIDOR_CHEST, LootTables.STRONGHOLD_CROSSING_CHEST,
            LootTables.END_CITY_TREASURE_CHEST, LootTables.ANCIENT_CITY_CHEST,
        )
        val treasureChests = setOf(
            LootTables.SIMPLE_DUNGEON_CHEST, LootTables.ABANDONED_MINESHAFT_CHEST,
            LootTables.DESERT_PYRAMID_CHEST, LootTables.JUNGLE_TEMPLE_CHEST,
            LootTables.BURIED_TREASURE_CHEST, LootTables.SHIPWRECK_TREASURE_CHEST,
            LootTables.ANCIENT_CITY_CHEST, LootTables.END_CITY_TREASURE_CHEST,
            LootTables.BASTION_TREASURE_CHEST, LootTables.STRONGHOLD_CORRIDOR_CHEST,
        )
        LootTableEvents.MODIFY.register { _, _, key, table, _ ->
            if (key in ironChests) table.pool(accessoryLoot(IRON_GUARD, 0.15f))
            if (key == LootTables.END_CITY_TREASURE_CHEST) table.pool(accessoryLoot(VOID_GUARD, 0.005f))
            if (key in copperChests) table.pool(accessoryLoot(COPPER_GUARD, 0.05f))
            if (key == LootTables.ANCIENT_CITY_CHEST) table.pool(accessoryLoot(NEURAL_LINK, 0.08f))
            if (key == LootTables.END_CITY_TREASURE_CHEST) table.pool(accessoryLoot(SHULKER_HEAD_PLATE, 0.05f))
            if (key in treasureChests) {
                table.pool(accessoryLoot(BLOODLUSTFUL_RING, 0.03f))
                table.pool(accessoryLoot(HONORABLE_CAPE, 0.03f))
            }
        }
    }

    private fun accessoryLoot(item: Item, chance: Float): LootPool = LootPool.builder()
        .rolls(ConstantLootNumberProvider.create(1f))
        .conditionally(RandomChanceLootCondition.builder(chance))
        .with(ItemEntry.builder(item))
        .build()

    private fun isWeapon(stack: ItemStack): Boolean {
        val item = stack.item
        return item is SwordItem || item is MiningToolItem || item is TridentItem
    }

    companion object {
        const val MOD_ID: String = "riposte"
        @JvmField val LOGGER: Logger = LoggerFactory.getLogger(MOD_ID)

        @JvmField var CONFIG: RiposteConfig = RiposteConfig()

        @JvmField val PARRY_SYNC_PACKET = Identifier(MOD_ID, "parry_sync")
        @JvmField val PARRY_SUCCESS_PACKET = Identifier(MOD_ID, "parry_success")
        @JvmField val COMBO_SUCCESS_PACKET = Identifier(MOD_ID, "combo_success")
        @JvmField val PARRY_VFX_PACKET = Identifier(MOD_ID, "parry_vfx")
        @JvmField val FALL_PARRY_VFX_PACKET = Identifier(MOD_ID, "fall_parry_vfx")
        @JvmField val LETHAL_VFX_PACKET = Identifier(MOD_ID, "lethal_vfx")
        @JvmField val EXECUTE_FINISHER_PACKET = Identifier(MOD_ID, "execute_finisher")
        @JvmField val START_FINISHER_ANIM_PACKET = Identifier(MOD_ID, "start_finisher_anim")
        @JvmField val STOP_FINISHER_ANIM_PACKET = Identifier(MOD_ID, "stop_finisher_anim")
        @JvmField val SYNC_FINISHER_GAUGE_PACKET = Identifier(MOD_ID, "sync_finisher_gauge")

        @JvmField val PARRY_TRAIL: DefaultParticleType = FabricParticleTypes.simple()
        @JvmField val PARRY_TRAIL_LIGHT: DefaultParticleType = FabricParticleTypes.simple()

        @JvmField val WEAPON_PARRY_ID: Identifier =
            Identifier(MOD_ID, "weapon_parry")
        @JvmField val WEAPON_PARRY_SOUND: SoundEvent =
            SoundEvent.of(WEAPON_PARRY_ID)

        @JvmField val NORMAL_PARRY_ID: Identifier =
            Identifier(MOD_ID, "normal_parry")
        @JvmField val NORMAL_PARRY_SOUND: SoundEvent =
            SoundEvent.of(NORMAL_PARRY_ID)

        @JvmField val KICK_COMBO_ID: Identifier =
            Identifier(MOD_ID, "kick_combo")
        @JvmField val KICK_COMBO_SOUND: SoundEvent =
            SoundEvent.of(KICK_COMBO_ID)

        @JvmField val LETHAL_PARRY_ID: Identifier =
            Identifier(MOD_ID, "lethal_parry")
        @JvmField val LETHAL_PARRY_SOUND: SoundEvent =
            SoundEvent.of(LETHAL_PARRY_ID)

        @JvmField val PARRY_FIST_READY_ID: Identifier =
            Identifier(MOD_ID, "parry_fist_ready")
        @JvmField val PARRY_FIST_READY_SOUND: SoundEvent =
            SoundEvent.of(PARRY_FIST_READY_ID)

        @JvmField val PARRY_WEAPON_READY_ID: Identifier =
            Identifier(MOD_ID, "parry_weapon_ready")
        @JvmField val PARRY_WEAPON_READY_SOUND: SoundEvent =
            SoundEvent.of(PARRY_WEAPON_READY_ID)

        @JvmField val PARRY_ROLL_ID: Identifier =
            Identifier(MOD_ID, "parry_roll")
        @JvmField val PARRY_ROLL_SOUND: SoundEvent =
            SoundEvent.of(PARRY_ROLL_ID)

        @JvmField val FINISHER_FIST1_ID: Identifier =
            Identifier(MOD_ID, "finisher_fist1")
        @JvmField val FINISHER_FIST1_SOUND: SoundEvent =
            SoundEvent.of(FINISHER_FIST1_ID)

        @JvmField val FINISHER_FIST2_ID: Identifier =
            Identifier(MOD_ID, "finisher_fist2")
        @JvmField val FINISHER_FIST2_SOUND: SoundEvent =
            SoundEvent.of(FINISHER_FIST2_ID)

        @JvmField val FINISHER_FIST3_ID: Identifier =
            Identifier(MOD_ID, "finisher_fist3")
        @JvmField val FINISHER_FIST3_SOUND: SoundEvent =
            SoundEvent.of(FINISHER_FIST3_ID)

        @JvmField val IRON_GUARD: Item = object : RiposteAccessoryItem(
            Item.Settings().maxCount(1).rarity(Rarity.RARE),
            "parry",
            null
        ) {
            override fun appendTooltip(
                stack: ItemStack?,
                world: World?,
                tooltip: MutableList<Text?>,
                context: TooltipContext?
            ) {
                super.appendTooltip(stack, world, tooltip, context)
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
            override fun appendTooltip(
                stack: ItemStack?,
                world: World?,
                tooltip: MutableList<Text?>,
                context: TooltipContext?
            ) {
                super.appendTooltip(stack, world, tooltip, context)
                tooltip.add(
                    Text.translatable("tooltip.riposte.passive.fall")
                        .formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.speed_on_fall_parry",
                        (CONFIG.accessories.leatherSocks.speedMultiplier * 100).toInt(),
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
            override fun appendTooltip(
                stack: ItemStack?,
                world: World?,
                tooltip: MutableList<Text?>,
                context: TooltipContext?
            ) {
                super.appendTooltip(stack, world, tooltip, context)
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
            override fun appendTooltip(
                stack: ItemStack?,
                world: World?,
                tooltip: MutableList<Text?>,
                context: TooltipContext?
            ) {
                super.appendTooltip(stack, world, tooltip, context)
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
            override fun appendTooltip(
                stack: ItemStack?,
                world: World?,
                tooltip: MutableList<Text?>,
                context: TooltipContext?
            ) {
                super.appendTooltip(stack, world, tooltip, context)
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
            override fun appendTooltip(
                stack: ItemStack?,
                world: World?,
                tooltip: MutableList<Text?>,
                context: TooltipContext?
            ) {
                super.appendTooltip(stack, world, tooltip, context)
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
            override fun appendTooltip(
                stack: ItemStack?,
                world: World?,
                tooltip: MutableList<Text?>,
                context: TooltipContext?
            ) {
                super.appendTooltip(stack, world, tooltip, context)
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.recharge_rate_percent",
                        ((CONFIG.accessories.neuralLink.rechargeMultiplier - 1.0) * 100).toInt()
                    ).formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.auto_fall_parry",
                        (CONFIG.accessories.neuralLink.autoParryChance * 100).toInt()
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

            override fun appendTooltip(
                stack: ItemStack?,
                world: World?,
                tooltip: MutableList<Text?>,
                context: TooltipContext?
            ) {
                super.appendTooltip(stack, world, tooltip, context)
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.passive.head_slot",
                        CONFIG.accessories.shulkerHeadPlate.slotBonus
                    ).formatted(Formatting.BLUE)
                )
                tooltip.add(
                    Text.translatable(
                        "tooltip.riposte.modifier.attack_speed_on_kick_combo",
                        (CONFIG.accessories.shulkerHeadPlate.attackSpeedBoost * 100).toInt(),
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