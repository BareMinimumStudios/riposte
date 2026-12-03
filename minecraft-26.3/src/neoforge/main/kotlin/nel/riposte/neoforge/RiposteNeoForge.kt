package nel.riposte.neoforge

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
import net.neoforged.api.distmarker.Dist
import net.neoforged.fml.loading.FMLEnvironment
import net.minecraft.core.registries.Registries
import net.minecraft.core.particles.SimpleParticleType
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.Item
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.LootTableLoadEvent
import net.neoforged.neoforge.event.AddServerReloadListenersEvent
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.RegisterEvent
import java.util.function.Supplier

@Mod("riposte")
class RiposteNeoForge(bus: IEventBus) {
    init {
        RiposteSettings.registerCommon()
        NeoForge.EVENT_BUS.addListener<LootTableLoadEvent> { event ->
            AccessoryLoot.addPools(event.key) { pool, name -> event.table.addPool(pool.name(name).build()) }
        }
        NeoForge.EVENT_BUS.addListener<AddServerReloadListenersEvent> { event ->
            event.addListener(ServerFinishers.reloadId, ServerFinishers.reloader)
        }
        NeoForge.EVENT_BUS.addListener<LivingIncomingDamageEvent> { event ->
            val entity = event.entity
            if (ServerFinishers.blocksDamage(entity, event.source.entity) ||
                entity is ServerPlayer && ServerParry.preventsDamage(entity, event.source, event.amount)
            ) event.isCanceled = true
        }
        NeoForge.EVENT_BUS.addListener<LivingDamageEvent.Post> { event ->
            ServerParry.onDamageDealt(event.entity, event.source, event.inflictedDamage)
        }
        NeoForge.EVENT_BUS.addListener<PlayerTickEvent.Post> { event ->
            (event.entity as? ServerPlayer)?.let(ServerParry::tick)
        }
        ServerParry.sendAnimation = { player, packet -> PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, packet) }
        ServerFinishers.sendPrompt = { player, packet -> PacketDistributor.sendToPlayer(player, packet) }
        ServerParry.sendCooldown = { player, packet -> PacketDistributor.sendToPlayer(player, packet) }
        bus.addListener<RegisterPayloadHandlersEvent> { event ->
            val registrar = event.registrar("6")
            registrar.playToClient(CombatAnimation.TYPE, CombatAnimation.CODEC)
            registrar.playToClient(FinisherPrompt.TYPE, FinisherPrompt.CODEC)
            registrar.playToServer(ExecuteFinisher.TYPE, ExecuteFinisher.CODEC) { packet, context ->
                (context.player() as? ServerPlayer)?.let { ServerFinishers.execute(it, packet.entityId) }
            }
            registrar.playToClient(ParryCooldown.TYPE, ParryCooldown.CODEC)
            registrar.playToServer(ParryRequest.TYPE, ParryRequest.CODEC) { _, context ->
                (context.player() as? ServerPlayer)?.let(ServerParry::begin)
            }
        }
        if (FMLEnvironment.getDist() == Dist.CLIENT) RiposteNeoForgeClient.register(bus)
        bus.addListener<RegisterEvent> { event ->
            if (event.registryKey == Registries.ATTRIBUTE) registerAccessoryAttributes()
        }
        val register = DeferredRegister.create(Registries.ITEM, "riposte")
        for (accessory in Accessory.entries) {
            register.register<Item>(accessory.path, Supplier(accessory::create))
        }
        register.register(bus)

        val sounds = DeferredRegister.create(Registries.SOUND_EVENT, "riposte")
        for (entry in RiposteSound.entries) sounds.register<SoundEvent>(entry.id.path, Supplier { entry.sound })
        sounds.register(bus)

        val particles = DeferredRegister.create(Registries.PARTICLE_TYPE, "riposte")
        for ((id, type) in ParryParticles.entries) particles.register<SimpleParticleType>(id.path, Supplier { type })
        particles.register(bus)

        val tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, accessoryTabId.namespace)
        tabs.register<CreativeModeTab>(accessoryTabId.path, Supplier { createAccessoryTab(CreativeModeTab.builder()) })
        tabs.register(bus)
    }
}
