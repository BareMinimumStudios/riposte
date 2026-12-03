package nel.riposte.neoforge

import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.Item
import net.minecraft.world.level.storage.loot.BuiltInLootTables.*
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition
import net.neoforged.neoforge.event.LootTableLoadEvent
import java.util.function.Supplier

internal object NeoForgeLoot {
    private data class Drop(val name: String, val item: Supplier<out Item>, val chance: Float)

    private val drops = buildMap<ResourceKey<LootTable>, MutableList<Drop>> {
        fun add(drop: Drop, vararg chests: ResourceKey<LootTable>) {
            for (chest in chests) getOrPut(chest) { mutableListOf() }.add(drop)
        }

        add(Drop("iron_guard", NeoForgeRiposte.ironGuard, 0.15f),
            VILLAGE_WEAPONSMITH, VILLAGE_ARMORER, VILLAGE_TOOLSMITH, STRONGHOLD_CORRIDOR, RUINED_PORTAL)
        add(Drop("void_guard", NeoForgeRiposte.voidGuard, 0.005f), END_CITY_TREASURE)
        add(Drop("copper_guard", NeoForgeRiposte.copperGuard, 0.05f),
            STRONGHOLD_CORRIDOR, STRONGHOLD_CROSSING, END_CITY_TREASURE, ANCIENT_CITY)
        add(Drop("neural_link", NeoForgeRiposte.neuralLink, 0.08f), ANCIENT_CITY)
        add(Drop("shulker_head_plate", NeoForgeRiposte.shulkerHeadPlate, 0.05f), END_CITY_TREASURE)

        val treasure = arrayOf(SIMPLE_DUNGEON, ABANDONED_MINESHAFT, DESERT_PYRAMID, JUNGLE_TEMPLE,
            BURIED_TREASURE, SHIPWRECK_TREASURE, ANCIENT_CITY, END_CITY_TREASURE, BASTION_TREASURE, STRONGHOLD_CORRIDOR)
        add(Drop("bloodlustful_ring", NeoForgeRiposte.bloodlustfulRing, 0.03f), *treasure)
        add(Drop("honorable_cape", NeoForgeRiposte.honorableCape, 0.03f), *treasure)
    }.mapKeys { (key, _) -> key.location() }

    fun addAccessoryDrops(event: LootTableLoadEvent) {
        for (drop in drops[event.name].orEmpty()) {
            event.table.addPool(LootPool.lootPool()
                .name("riposte_${drop.name}")
                .`when`(LootItemRandomChanceCondition.randomChance(drop.chance))
                .add(LootItem.lootTableItem(drop.item.get()))
                .build())
        }
    }
}
