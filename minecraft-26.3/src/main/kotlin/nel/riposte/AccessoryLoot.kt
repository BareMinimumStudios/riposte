package nel.riposte

import net.minecraft.resources.ResourceKey
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.storage.loot.BuiltInLootTables.*
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition

internal object AccessoryLoot {
    private data class Drop(val accessory: Accessory, val chance: Float)

    private val drops = buildMap<ResourceKey<LootTable>, MutableList<Drop>> {
        fun add(drop: Drop, vararg chests: ResourceKey<LootTable>) {
            for (chest in chests) getOrPut(chest) { mutableListOf() }.add(drop)
        }

        add(Drop(Accessory.IRON_GUARD, 0.15f),
            VILLAGE_WEAPONSMITH, VILLAGE_ARMORER, VILLAGE_TOOLSMITH, STRONGHOLD_CORRIDOR, RUINED_PORTAL)
        add(Drop(Accessory.VOID_GUARD, 0.005f), END_CITY_TREASURE)
        add(Drop(Accessory.COPPER_GUARD, 0.05f),
            STRONGHOLD_CORRIDOR, STRONGHOLD_CROSSING, END_CITY_TREASURE, ANCIENT_CITY)
        add(Drop(Accessory.NEURAL_LINK, 0.08f), ANCIENT_CITY)
        add(Drop(Accessory.SHULKER_HEAD_PLATE, 0.05f), END_CITY_TREASURE)

        val treasure = arrayOf(SIMPLE_DUNGEON, ABANDONED_MINESHAFT, DESERT_PYRAMID, JUNGLE_TEMPLE,
            BURIED_TREASURE, SHIPWRECK_TREASURE, ANCIENT_CITY, END_CITY_TREASURE, BASTION_TREASURE, STRONGHOLD_CORRIDOR)
        add(Drop(Accessory.BLOODLUSTFUL_RING, 0.03f), *treasure)
        add(Drop(Accessory.HONORABLE_CAPE, 0.03f), *treasure)
    }

    fun addPools(key: ResourceKey<LootTable>, addPool: (LootPool.Builder, String) -> Unit) {
        for ((accessory, chance) in drops[key].orEmpty()) {
            val pool = LootPool.lootPool()
                .`when`(LootItemRandomChanceCondition.randomChance(chance))
                .add(LootItem.lootTableItem(BuiltInRegistries.ITEM.getOrThrow(accessory.key).value()))
            addPool(pool, "riposte_${accessory.path}")
        }
    }
}
