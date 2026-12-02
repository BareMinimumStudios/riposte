package nel.riposte

import nel.riposte.config.RiposteConfig

class Riposte : ModInitializer {
    override fun onInitialize() {
        Riposte.Companion.CONFIG = registerAndLoadConfig(java.util.function.Supplier { RiposteConfig() })

        RipostePayloads.registerAll()

        ResourceManagerHelper.get(net.minecraft.resource.ResourceType.SERVER_DATA)
            .registerReloadListener(FinisherLoader())

        net.minecraft.registry.Registry.register<net.minecraft.particle.ParticleType<*>?, net.minecraft.particle.SimpleParticleType?>(
            net.minecraft.registry.Registries.PARTICLE_TYPE,
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "parry_trail"),
            Riposte.Companion.PARRY_TRAIL
        )
        net.minecraft.registry.Registry.register<net.minecraft.particle.ParticleType<*>?, net.minecraft.particle.SimpleParticleType?>(
            net.minecraft.registry.Registries.PARTICLE_TYPE,
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "parry_trail_light"),
            Riposte.Companion.PARRY_TRAIL_LIGHT
        )

        net.minecraft.registry.Registry.register<net.minecraft.sound.SoundEvent?, net.minecraft.sound.SoundEvent?>(
            net.minecraft.registry.Registries.SOUND_EVENT,
            Riposte.Companion.WEAPON_PARRY_ID,
            Riposte.Companion.WEAPON_PARRY_SOUND
        )
        net.minecraft.registry.Registry.register<net.minecraft.sound.SoundEvent?, net.minecraft.sound.SoundEvent?>(
            net.minecraft.registry.Registries.SOUND_EVENT,
            Riposte.Companion.NORMAL_PARRY_ID,
            Riposte.Companion.NORMAL_PARRY_SOUND
        )
        net.minecraft.registry.Registry.register<net.minecraft.sound.SoundEvent?, net.minecraft.sound.SoundEvent?>(
            net.minecraft.registry.Registries.SOUND_EVENT,
            Riposte.Companion.KICK_COMBO_ID,
            Riposte.Companion.KICK_COMBO_SOUND
        )
        net.minecraft.registry.Registry.register<net.minecraft.sound.SoundEvent?, net.minecraft.sound.SoundEvent?>(
            net.minecraft.registry.Registries.SOUND_EVENT,
            Riposte.Companion.LETHAL_PARRY_ID,
            Riposte.Companion.LETHAL_PARRY_SOUND
        )
        net.minecraft.registry.Registry.register<net.minecraft.sound.SoundEvent?, net.minecraft.sound.SoundEvent?>(
            net.minecraft.registry.Registries.SOUND_EVENT,
            Riposte.Companion.PARRY_FIST_READY_ID,
            Riposte.Companion.PARRY_FIST_READY_SOUND
        )
        net.minecraft.registry.Registry.register<net.minecraft.sound.SoundEvent?, net.minecraft.sound.SoundEvent?>(
            net.minecraft.registry.Registries.SOUND_EVENT,
            Riposte.Companion.PARRY_WEAPON_READY_ID,
            Riposte.Companion.PARRY_WEAPON_READY_SOUND
        )
        net.minecraft.registry.Registry.register<net.minecraft.sound.SoundEvent?, net.minecraft.sound.SoundEvent?>(
            net.minecraft.registry.Registries.SOUND_EVENT,
            Riposte.Companion.PARRY_ROLL_ID,
            Riposte.Companion.PARRY_ROLL_SOUND
        )

        net.minecraft.registry.Registry.register<net.minecraft.sound.SoundEvent?, net.minecraft.sound.SoundEvent?>(
            net.minecraft.registry.Registries.SOUND_EVENT,
            Riposte.Companion.FINISHER_FIST1_ID,
            Riposte.Companion.FINISHER_FIST1_SOUND
        )
        net.minecraft.registry.Registry.register<net.minecraft.sound.SoundEvent?, net.minecraft.sound.SoundEvent?>(
            net.minecraft.registry.Registries.SOUND_EVENT,
            Riposte.Companion.FINISHER_FIST2_ID,
            Riposte.Companion.FINISHER_FIST2_SOUND
        )
        net.minecraft.registry.Registry.register<net.minecraft.sound.SoundEvent?, net.minecraft.sound.SoundEvent?>(
            net.minecraft.registry.Registries.SOUND_EVENT,
            Riposte.Companion.FINISHER_FIST3_ID,
            Riposte.Companion.FINISHER_FIST3_SOUND
        )

        net.minecraft.registry.Registry.register<net.minecraft.item.Item?, net.minecraft.item.Item?>(
            net.minecraft.registry.Registries.ITEM,
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "iron_guard"),
            Riposte.Companion.IRON_GUARD
        )
        net.minecraft.registry.Registry.register<net.minecraft.item.Item?, net.minecraft.item.Item?>(
            net.minecraft.registry.Registries.ITEM,
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "leather_sock"),
            Riposte.Companion.LEATHER_SOCK
        )
        net.minecraft.registry.Registry.register<net.minecraft.item.Item?, net.minecraft.item.Item?>(
            net.minecraft.registry.Registries.ITEM,
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "void_guard"),
            Riposte.Companion.VOID_GUARD
        )
        net.minecraft.registry.Registry.register<net.minecraft.item.Item?, net.minecraft.item.Item?>(
            net.minecraft.registry.Registries.ITEM,
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "copper_guard"),
            Riposte.Companion.COPPER_GUARD
        )
        net.minecraft.registry.Registry.register<net.minecraft.item.Item?, net.minecraft.item.Item?>(
            net.minecraft.registry.Registries.ITEM,
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "bloodlustful_ring"),
            Riposte.Companion.BLOODLUSTFUL_RING
        )
        net.minecraft.registry.Registry.register<net.minecraft.item.Item?, net.minecraft.item.Item?>(
            net.minecraft.registry.Registries.ITEM,
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "honorable_cape"),
            Riposte.Companion.HONORABLE_CAPE
        )
        net.minecraft.registry.Registry.register<net.minecraft.item.Item?, net.minecraft.item.Item?>(
            net.minecraft.registry.Registries.ITEM,
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "neural_link"),
            Riposte.Companion.NEURAL_LINK
        )
        net.minecraft.registry.Registry.register<net.minecraft.item.Item?, net.minecraft.item.Item?>(
            net.minecraft.registry.Registries.ITEM,
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "shulker_head_plate"),
            Riposte.Companion.SHULKER_HEAD_PLATE
        )

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT)
            .register(ModifyEntries { entries: FabricItemGroupEntries? ->
                entries.add(Riposte.Companion.IRON_GUARD)
                entries.add(Riposte.Companion.LEATHER_SOCK)
                entries.add(Riposte.Companion.VOID_GUARD)
                entries.add(Riposte.Companion.COPPER_GUARD)
                entries.add(Riposte.Companion.BLOODLUSTFUL_RING)
                entries.add(Riposte.Companion.HONORABLE_CAPE)
                entries.add(Riposte.Companion.NEURAL_LINK)
                entries.add(Riposte.Companion.SHULKER_HEAD_PLATE)
            })

        ServerPlayNetworking.registerGlobalReceiver<CustomPayload?>(
            RipostePayloads.ParrySyncPayload.ID,
            ServerPlayNetworking.PlayPayloadHandler { payload: CustomPayload?, context: ServerPlayNetworking.Context? ->
                context.server().execute(java.lang.Runnable {
                    val player: ServerPlayerEntity? = context.player()
                    if (player is ParryData) {
                        val currentCooldown: kotlin.Int =
                            player.getCalculatedCooldown(Riposte.Companion.CONFIG.parryCooldownMs)
                        if (player.canParry(currentCooldown)) {
                            player.setParryTimestamp(java.lang.System.currentTimeMillis())

                            val stack: net.minecraft.item.ItemStack = player.getMainHandStack()
                            val item = stack.getItem()
                            val isWeapon =
                                item is net.minecraft.item.SwordItem || item is MiningToolItem || item is net.minecraft.item.TridentItem

                            val randomPitch: kotlin.Float = 1.0f + (player.getWorld().random.nextFloat() - 0.5f) * 0.6f
                            val soundToPlay: net.minecraft.sound.SoundEvent =
                                if (isWeapon) Riposte.Companion.PARRY_WEAPON_READY_SOUND else Riposte.Companion.PARRY_FIST_READY_SOUND

                            player.getWorld().playSound(
                                null,
                                player.getBlockPos(),
                                soundToPlay,
                                SoundCategory.PLAYERS,
                                0.25f,
                                randomPitch
                            )
                        }
                    }
                })
            })

        ServerPlayNetworking.registerGlobalReceiver<CustomPayload?>(
            RipostePayloads.ExecuteFinisherPayload.ID,
            ServerPlayNetworking.PlayPayloadHandler { payload: CustomPayload?, context: ServerPlayNetworking.Context? ->
                val targetId: kotlin.Int = payload.targetId()
                context.server().execute(java.lang.Runnable {
                    val player: ServerPlayerEntity? = context.player()
                    if (Riposte.Companion.CONFIG.addons.finishers.enableFinishers && player is FinisherData) {
                        if (player.isExecutingFinisher()) return@execute

                        val targetRaw: net.minecraft.entity.Entity? = player.getWorld().getEntityById(targetId)
                        if (targetRaw !is net.minecraft.entity.LivingEntity) return@execute
                        if (!FinisherEligibility.canTarget(player, targetRaw)) return@execute

                        val stack: net.minecraft.item.ItemStack = player.getMainHandStack()
                        val hasWeapon =
                            stack.getItem() is net.minecraft.item.SwordItem || stack.getItem() is MiningToolItem || stack.getItem() is net.minecraft.item.TridentItem

                        val def: FinisherDefinition? = FinisherLoader.getValidFinisher(targetRaw, hasWeapon)
                        if (def == null) return@execute

                        var canExecute = false

                        if (Riposte.Companion.CONFIG.addons.finishers.finisherMode === RiposteConfig.FinisherMode.GAUGE_METER) {
                            if (player.getFinisherGauge(targetId) >= FinisherEligibility.REQUIRED_GAUGE) {
                                player.consumeFinisherGauge(targetId, 100f)
                                canExecute = true
                            }
                        } else {
                            if (player.getParryCount(targetId) >= Riposte.Companion.CONFIG.addons.finishers.finisherParryCountMax) {
                                player.clearParryCount(targetId)
                                canExecute = true
                            }
                        }

                        if (canExecute) {
                            if (player is ServerPlayerEntity) {
                                ServerPlayNetworking.send(
                                    player,
                                    SyncFinisherGaugePayload(
                                        targetId,
                                        player.getFinisherGauge(targetId),
                                        player.getParryCount(targetId)
                                    )
                                )
                            }
                            player.startFinisher(targetId, def.id)
                        }
                    }
                })
            })

        net.fabricmc.fabric.api.loot.v3.LootTableEvents.MODIFY.register(net.fabricmc.fabric.api.loot.v3.LootTableEvents.Modify { key: net.minecraft.registry.RegistryKey<net.minecraft.loot.LootTable?>?, tableBuilder: net.minecraft.loot.LootTable.Builder?, source: net.fabricmc.fabric.api.loot.v3.LootTableSource?, registries: WrapperLookup? ->
            if (key == LootTables.VILLAGE_WEAPONSMITH_CHEST || key == LootTables.VILLAGE_ARMORER_CHEST ||
                key == LootTables.VILLAGE_TOOLSMITH_CHEST || key == LootTables.STRONGHOLD_CORRIDOR_CHEST ||
                key == LootTables.RUINED_PORTAL_CHEST
            ) {
                tableBuilder.pool(
                    net.minecraft.loot.LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                        .conditionally(RandomChanceLootCondition.builder(0.15f))
                        .with(ItemEntry.builder(Riposte.Companion.IRON_GUARD)).build()
                )
            }
            if (key == LootTables.END_CITY_TREASURE_CHEST) {
                tableBuilder.pool(
                    net.minecraft.loot.LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                        .conditionally(RandomChanceLootCondition.builder(0.005f))
                        .with(ItemEntry.builder(Riposte.Companion.VOID_GUARD)).build()
                )
            }

            if (key == LootTables.STRONGHOLD_CORRIDOR_CHEST || key == LootTables.STRONGHOLD_CROSSING_CHEST ||
                key == LootTables.END_CITY_TREASURE_CHEST || key == LootTables.ANCIENT_CITY_CHEST
            ) {
                tableBuilder.pool(
                    net.minecraft.loot.LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                        .conditionally(RandomChanceLootCondition.builder(0.05f))
                        .with(ItemEntry.builder(Riposte.Companion.COPPER_GUARD)).build()
                )
            }

            if (key == LootTables.ANCIENT_CITY_CHEST) {
                tableBuilder.pool(
                    net.minecraft.loot.LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                        .conditionally(RandomChanceLootCondition.builder(0.08f))
                        .with(ItemEntry.builder(Riposte.Companion.NEURAL_LINK)).build()
                )
            }

            if (key == LootTables.END_CITY_TREASURE_CHEST) {
                tableBuilder.pool(
                    net.minecraft.loot.LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                        .conditionally(RandomChanceLootCondition.builder(0.05f))
                        .with(ItemEntry.builder(Riposte.Companion.SHULKER_HEAD_PLATE)).build()
                )
            }

            val genericTreasureChests =
                java.util.List.of<net.minecraft.registry.RegistryKey<net.minecraft.loot.LootTable?>?>(
                    LootTables.SIMPLE_DUNGEON_CHEST, LootTables.ABANDONED_MINESHAFT_CHEST,
                    LootTables.DESERT_PYRAMID_CHEST, LootTables.JUNGLE_TEMPLE_CHEST,
                    LootTables.BURIED_TREASURE_CHEST, LootTables.SHIPWRECK_TREASURE_CHEST,
                    LootTables.ANCIENT_CITY_CHEST, LootTables.END_CITY_TREASURE_CHEST,
                    LootTables.BASTION_TREASURE_CHEST, LootTables.STRONGHOLD_CORRIDOR_CHEST
                )
            for (tableKey in genericTreasureChests) {
                if (key == tableKey) {
                    tableBuilder.pool(
                        net.minecraft.loot.LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                            .conditionally(RandomChanceLootCondition.builder(0.03f))
                            .with(ItemEntry.builder(Riposte.Companion.BLOODLUSTFUL_RING)).build()
                    )

                    tableBuilder.pool(
                        net.minecraft.loot.LootPool.builder().rolls(ConstantLootNumberProvider.create(1f))
                            .conditionally(RandomChanceLootCondition.builder(0.03f))
                            .with(ItemEntry.builder(Riposte.Companion.HONORABLE_CAPE)).build()
                    )
                }
            }
        })
    }

    companion object {
        const val MOD_ID: kotlin.String = "riposte"
        val LOGGER: org.slf4j.Logger? = org.slf4j.LoggerFactory.getLogger(Riposte.Companion.MOD_ID)

        var CONFIG: RiposteConfig? = null

        val PARRY_TRAIL: net.minecraft.particle.SimpleParticleType = FabricParticleTypes.simple()
        val PARRY_TRAIL_LIGHT: net.minecraft.particle.SimpleParticleType = FabricParticleTypes.simple()

        val WEAPON_PARRY_ID: net.minecraft.util.Identifier =
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "weapon_parry")
        val WEAPON_PARRY_SOUND: net.minecraft.sound.SoundEvent =
            net.minecraft.sound.SoundEvent.of(Riposte.Companion.WEAPON_PARRY_ID)

        val NORMAL_PARRY_ID: net.minecraft.util.Identifier =
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "normal_parry")
        val NORMAL_PARRY_SOUND: net.minecraft.sound.SoundEvent =
            net.minecraft.sound.SoundEvent.of(Riposte.Companion.NORMAL_PARRY_ID)

        val KICK_COMBO_ID: net.minecraft.util.Identifier =
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "kick_combo")
        val KICK_COMBO_SOUND: net.minecraft.sound.SoundEvent =
            net.minecraft.sound.SoundEvent.of(Riposte.Companion.KICK_COMBO_ID)

        val LETHAL_PARRY_ID: net.minecraft.util.Identifier =
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "lethal_parry")
        val LETHAL_PARRY_SOUND: net.minecraft.sound.SoundEvent =
            net.minecraft.sound.SoundEvent.of(Riposte.Companion.LETHAL_PARRY_ID)

        val PARRY_FIST_READY_ID: net.minecraft.util.Identifier =
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "parry_fist_ready")
        val PARRY_FIST_READY_SOUND: net.minecraft.sound.SoundEvent =
            net.minecraft.sound.SoundEvent.of(Riposte.Companion.PARRY_FIST_READY_ID)

        val PARRY_WEAPON_READY_ID: net.minecraft.util.Identifier =
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "parry_weapon_ready")
        val PARRY_WEAPON_READY_SOUND: net.minecraft.sound.SoundEvent =
            net.minecraft.sound.SoundEvent.of(Riposte.Companion.PARRY_WEAPON_READY_ID)

        val PARRY_ROLL_ID: net.minecraft.util.Identifier =
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "parry_roll")
        val PARRY_ROLL_SOUND: net.minecraft.sound.SoundEvent =
            net.minecraft.sound.SoundEvent.of(Riposte.Companion.PARRY_ROLL_ID)

        val FINISHER_FIST1_ID: net.minecraft.util.Identifier =
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "finisher_fist1")
        val FINISHER_FIST1_SOUND: net.minecraft.sound.SoundEvent =
            net.minecraft.sound.SoundEvent.of(Riposte.Companion.FINISHER_FIST1_ID)

        val FINISHER_FIST2_ID: net.minecraft.util.Identifier =
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "finisher_fist2")
        val FINISHER_FIST2_SOUND: net.minecraft.sound.SoundEvent =
            net.minecraft.sound.SoundEvent.of(Riposte.Companion.FINISHER_FIST2_ID)

        val FINISHER_FIST3_ID: net.minecraft.util.Identifier =
            net.minecraft.util.Identifier.of(Riposte.Companion.MOD_ID, "finisher_fist3")
        val FINISHER_FIST3_SOUND: net.minecraft.sound.SoundEvent =
            net.minecraft.sound.SoundEvent.of(Riposte.Companion.FINISHER_FIST3_ID)

        val IRON_GUARD: net.minecraft.item.Item = object : RiposteAccessoryItem(
            net.minecraft.item.Item.Settings().maxCount(1).rarity(net.minecraft.util.Rarity.RARE),
            "parry",
            null
        ) {
            public override fun appendTooltip(
                stack: net.minecraft.item.ItemStack?,
                context: net.minecraft.item.Item.TooltipContext?,
                tooltip: kotlin.collections.MutableList<net.minecraft.text.Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    net.minecraft.text.Text.translatable("tooltip.riposte.passive.projectile")
                        .formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.modifier.recharge_rate",
                        Riposte.Companion.CONFIG.accessories.ironGuard.rechargeRate
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.modifier.knockback",
                        Riposte.Companion.CONFIG.accessories.ironGuard.knockbackMultiplier
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.modifier.invuln_time",
                        Riposte.Companion.CONFIG.accessories.ironGuard.invulnTimeTicks / 20.0f
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
            }
        }

        val LEATHER_SOCK: net.minecraft.item.Item = object : RiposteAccessoryItem(
            net.minecraft.item.Item.Settings().maxCount(1).rarity(net.minecraft.util.Rarity.RARE),
            "parry",
            null
        ) {
            public override fun appendTooltip(
                stack: net.minecraft.item.ItemStack?,
                context: net.minecraft.item.Item.TooltipContext?,
                tooltip: kotlin.collections.MutableList<net.minecraft.text.Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    net.minecraft.text.Text.translatable("tooltip.riposte.passive.fall")
                        .formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.modifier.speed_on_fall_parry",
                        (Riposte.Companion.CONFIG.accessories.leatherSocks.speedMultiplier * 100) as kotlin.Int,
                        Riposte.Companion.CONFIG.accessories.leatherSocks.speedDurationTicks / 20.0f
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
            }
        }

        val VOID_GUARD: net.minecraft.item.Item = object : RiposteAccessoryItem(
            net.minecraft.item.Item.Settings().maxCount(1).rarity(net.minecraft.util.Rarity.EPIC),
            "parry",
            null
        ) {
            public override fun appendTooltip(
                stack: net.minecraft.item.ItemStack?,
                context: net.minecraft.item.Item.TooltipContext?,
                tooltip: kotlin.collections.MutableList<net.minecraft.text.Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    net.minecraft.text.Text.translatable("tooltip.riposte.passive.all")
                        .formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable("tooltip.riposte.passive.infinite_kb")
                        .formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.modifier.recharge_rate",
                        Riposte.Companion.CONFIG.accessories.voidGuard.rechargeRate
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.modifier.invuln_time",
                        Riposte.Companion.CONFIG.accessories.voidGuard.invulnTimeTicks / 20.0f
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
            }
        }

        val COPPER_GUARD: net.minecraft.item.Item = object : RiposteAccessoryItem(
            net.minecraft.item.Item.Settings().maxCount(1).rarity(net.minecraft.util.Rarity.EPIC),
            "parry",
            null
        ) {
            public override fun appendTooltip(
                stack: net.minecraft.item.ItemStack?,
                context: net.minecraft.item.Item.TooltipContext?,
                tooltip: kotlin.collections.MutableList<net.minecraft.text.Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    net.minecraft.text.Text.translatable("tooltip.riposte.passive.projectile")
                        .formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable("tooltip.riposte.passive.fall")
                        .formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable("tooltip.riposte.passive.infinite_kb")
                        .formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.modifier.recharge_rate",
                        Riposte.Companion.CONFIG.accessories.copperGuard.rechargeRate
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.modifier.invuln_time",
                        Riposte.Companion.CONFIG.accessories.copperGuard.invulnTimeTicks / 20.0f
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
            }
        }

        val BLOODLUSTFUL_RING: net.minecraft.item.Item = object : RiposteAccessoryItem(
            net.minecraft.item.Item.Settings().maxCount(1).rarity(net.minecraft.util.Rarity.RARE),
            "ring",
            null
        ) {
            public override fun appendTooltip(
                stack: net.minecraft.item.ItemStack?,
                context: net.minecraft.item.Item.TooltipContext?,
                tooltip: kotlin.collections.MutableList<net.minecraft.text.Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.passive.bloodring_1",
                        Riposte.Companion.CONFIG.accessories.bloodlustfulRing.windowMultiplier
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.modifier.kick_damage",
                        Riposte.Companion.CONFIG.accessories.bloodlustfulRing.kickDamageMultiplier
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.debuff.damage_taken",
                        Riposte.Companion.CONFIG.accessories.bloodlustfulRing.damageTakenMultiplier
                    ).formatted(net.minecraft.util.Formatting.DARK_RED)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable("tooltip.riposte.warning.no_stack")
                        .formatted(net.minecraft.util.Formatting.DARK_RED)
                )
            }
        }

        val HONORABLE_CAPE: net.minecraft.item.Item = object : RiposteAccessoryItem(
            net.minecraft.item.Item.Settings().maxCount(1).rarity(net.minecraft.util.Rarity.RARE),
            "cape",
            null
        ) {
            public override fun appendTooltip(
                stack: net.minecraft.item.ItemStack?,
                context: net.minecraft.item.Item.TooltipContext?,
                tooltip: kotlin.collections.MutableList<net.minecraft.text.Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    net.minecraft.text.Text.translatable("tooltip.riposte.passive.charge_meter")
                        .formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.passive.damage_dealt",
                        Riposte.Companion.CONFIG.accessories.honorableCape.damageDealtMultiplier
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
            }
        }

        val NEURAL_LINK: net.minecraft.item.Item = object : RiposteAccessoryItem(
            net.minecraft.item.Item.Settings().maxCount(1).rarity(net.minecraft.util.Rarity.RARE),
            "hat",
            null
        ) {
            public override fun appendTooltip(
                stack: net.minecraft.item.ItemStack?,
                context: net.minecraft.item.Item.TooltipContext?,
                tooltip: kotlin.collections.MutableList<net.minecraft.text.Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.modifier.recharge_rate_percent",
                        ((Riposte.Companion.CONFIG.accessories.neuralLink.rechargeMultiplier - 1.0) * 100) as kotlin.Int
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.modifier.auto_fall_parry",
                        (Riposte.Companion.CONFIG.accessories.neuralLink.autoParryChance * 100) as kotlin.Int
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
            }
        }

        val SHULKER_HEAD_PLATE: net.minecraft.item.Item = object : RiposteAccessoryItem(
            net.minecraft.item.Item.Settings().maxCount(1).rarity(net.minecraft.util.Rarity.EPIC),
            "charm",
            "head/hat"
        ) {
            protected val bonusSlotCount: Int
                get() = Riposte.Companion.CONFIG.accessories.shulkerHeadPlate.slotBonus

            public override fun appendTooltip(
                stack: net.minecraft.item.ItemStack?,
                context: net.minecraft.item.Item.TooltipContext?,
                tooltip: kotlin.collections.MutableList<net.minecraft.text.Text?>,
                type: TooltipType?
            ) {
                super.appendTooltip(stack, context, tooltip, type)
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.passive.head_slot",
                        Riposte.Companion.CONFIG.accessories.shulkerHeadPlate.slotBonus
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable(
                        "tooltip.riposte.modifier.attack_speed_on_kick_combo",
                        (Riposte.Companion.CONFIG.accessories.shulkerHeadPlate.attackSpeedBoost * 100) as kotlin.Int,
                        Riposte.Companion.CONFIG.accessories.shulkerHeadPlate.attackSpeedDurationTicks / 20.0f
                    ).formatted(net.minecraft.util.Formatting.BLUE)
                )
                tooltip.add(
                    net.minecraft.text.Text.translatable("tooltip.riposte.warning.no_stack")
                        .formatted(net.minecraft.util.Formatting.DARK_RED)
                )
            }
        }
    }
}