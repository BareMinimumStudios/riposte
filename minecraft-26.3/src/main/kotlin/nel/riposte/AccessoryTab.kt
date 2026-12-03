package nel.riposte

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.item.CreativeModeTab

internal val accessoryTabId = Identifier.fromNamespaceAndPath("riposte", "accessories")

internal fun createAccessoryTab(builder: CreativeModeTab.Builder): CreativeModeTab =
    builder.title(Component.translatable("itemGroup.riposte"))
        .icon { BuiltInRegistries.ITEM.getOrThrow(Accessory.IRON_GUARD.key).value().defaultInstance }
        .displayItems { _, output ->
            for (accessory in Accessory.entries) {
                output.accept(BuiltInRegistries.ITEM.getOrThrow(accessory.key).value())
            }
        }
        .build()
