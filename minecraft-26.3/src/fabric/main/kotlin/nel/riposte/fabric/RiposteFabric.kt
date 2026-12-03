package nel.riposte.fabric

import nel.riposte.Accessory
import nel.riposte.AccessoryLoot
import nel.riposte.CombatAnimation
import nel.riposte.ExecuteFinisher
import nel.riposte.FinisherPrompt
import nel.riposte.ParryCooldown
import nel.riposte.ParryRequest
import nel.riposte.ParryParticles
import nel.riposte.RiposteSettings
import nel.riposte.RiposteSound
import nel.riposte.ServerFinishers
import nel.riposte.ServerParry
import nel.riposte.accessoryTabId
import nel.riposte.createAccessoryTab
import nel.riposte.registerAccessoryAttributes
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.loot.v3.LootTableEvents
import net.fabricmc.fabric.api.resource.v1.ResourceLoader
import net.minecraft.server.packs.PackType
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab
import net.minecraft.server.level.ServerPlayer
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries

class RiposteFabric : ModInitializer {
    override fun onInitialize() {
        RiposteSettings.registerCommon()
        LootTableEvents.MODIFY.register { key, table, _, _ ->
            AccessoryLoot.addPools(key) { pool, _ -> table.withPool(pool) }
        }
        ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(ServerFinishers.reloadId, ServerFinishers.reloader)
        ServerLivingEntityEvents.ALLOW_DAMAGE.register { entity, source, amount ->
            !ServerFinishers.blocksDamage(entity, source.entity) &&
                (entity !is ServerPlayer || !ServerParry.preventsDamage(entity, source, amount))
        }
        ServerLivingEntityEvents.AFTER_DAMAGE.register { entity, source, _, amount, _ ->
            ServerParry.onDamageDealt(entity, source, amount)
        }
        // Fabric's AFTER_DAMAGE event skips lethal damage.
        ServerLivingEntityEvents.ALLOW_DEATH.register { entity, source, amount ->
            ServerParry.onDamageDealt(entity, source, amount)
            true
        }
        ServerTickEvents.END_SERVER_TICK.register { server ->
            server.playerList.players.forEach(ServerParry::tick)
        }
        PayloadTypeRegistry.clientboundPlay().register(FinisherPrompt.TYPE, FinisherPrompt.CODEC)
        PayloadTypeRegistry.serverboundPlay().register(ExecuteFinisher.TYPE, ExecuteFinisher.CODEC)
        PayloadTypeRegistry.clientboundPlay().register(CombatAnimation.TYPE, CombatAnimation.CODEC)
        ServerParry.sendAnimation = { player, packet ->
            for (watcher in net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(player)) {
                if (watcher !== player && ServerPlayNetworking.canSend(watcher, CombatAnimation.TYPE)) ServerPlayNetworking.send(watcher, packet)
            }
            ServerPlayNetworking.send(player, packet)
        }
        ServerFinishers.sendPrompt = ServerPlayNetworking::send
        ServerPlayNetworking.registerGlobalReceiver(ExecuteFinisher.TYPE) { packet, context ->
            ServerFinishers.execute(context.player(), packet.entityId)
        }
        PayloadTypeRegistry.clientboundPlay().register(ParryCooldown.TYPE, ParryCooldown.CODEC)
        ServerParry.sendCooldown = ServerPlayNetworking::send
        PayloadTypeRegistry.serverboundPlay().register(ParryRequest.TYPE, ParryRequest.CODEC)
        ServerPlayNetworking.registerGlobalReceiver(ParryRequest.TYPE) { _, context ->
            ServerParry.begin(context.player())
        }
        registerAccessoryAttributes()
        for (entry in RiposteSound.entries) Registry.register(BuiltInRegistries.SOUND_EVENT, entry.id, entry.sound)
        for ((id, type) in ParryParticles.entries) Registry.register(BuiltInRegistries.PARTICLE_TYPE, id, type)
        for (accessory in Accessory.entries) {
            Registry.register(BuiltInRegistries.ITEM, accessory.key, accessory.create())
        }
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, accessoryTabId, createAccessoryTab(FabricCreativeModeTab.builder()))
    }
}
