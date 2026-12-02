package nel.riposte.neoforge

import com.mojang.blaze3d.platform.InputConstants
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode
import dev.kosmx.playerAnim.api.layered.IAnimation
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer
import dev.kosmx.playerAnim.api.layered.ModifierLayer
import dev.kosmx.playerAnim.core.data.KeyframeAnimation
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.resources.ResourceLocation
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.network.PacketDistributor
import org.lwjgl.glfw.GLFW

internal object NeoForgeParryClient {
    private val parryKey = KeyMapping("key.riposte.parry", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.riposte.keys")
    private val layerId = ResourceLocation.fromNamespaceAndPath("riposte", "animation")

    fun register(bus: IEventBus) {
        bus.addListener<RegisterKeyMappingsEvent> { it.register(parryKey) }
        NeoForge.EVENT_BUS.addListener<ClientTickEvent.Post> {
            val client = Minecraft.getInstance()
            while (parryKey.consumeClick()) {
                val connection = client.connection ?: continue
                if (connection.hasChannel(ParryRequest.TYPE)) PacketDistributor.sendToServer(ParryRequest)
            }
        }
        PlayerAnimationAccess.REGISTER_ANIMATION_EVENT.register { player, stack ->
            val layer = ModifierLayer<IAnimation>()
            stack.addAnimLayer(1000, layer)
            PlayerAnimationAccess.getPlayerAssociatedData(player).set(layerId, layer)
        }
    }

    fun animate(packet: ParryAnimation) {
        val client = Minecraft.getInstance()
        val player = client.level?.getEntity(packet.entityId) as? AbstractClientPlayer ?: return
        val id = ResourceLocation.tryBuild("riposte", packet.key) ?: return
        val animation = PlayerAnimationRegistry.getAnimation(id) as? KeyframeAnimation ?: return
        @Suppress("UNCHECKED_CAST")
        val layer = PlayerAnimationAccess.getPlayerAssociatedData(player).get(layerId) as? ModifierLayer<IAnimation> ?: return
        val playback = KeyframeAnimationPlayer(animation)
        if (player === client.player) {
            playback.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
            playback.setFirstPersonConfiguration(FirstPersonConfiguration(true, true, true, true))
        }
        layer.setAnimation(playback)
    }
}
