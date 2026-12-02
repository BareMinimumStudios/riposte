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
import me.fzzyhmstrs.fzzy_config.api.ConfigApiJava
import me.fzzyhmstrs.fzzy_config.api.RegisterType
import nel.riposte.client.config.RiposteClientConfig
import net.minecraft.client.KeyMapping
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.renderer.PostChain
import net.minecraft.client.Minecraft
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.resources.ResourceLocation
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent
import net.neoforged.neoforge.client.event.ViewportEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.network.PacketDistributor
import org.lwjgl.glfw.GLFW

internal object NeoForgeParryClient {
    private val parryKey = KeyMapping("key.riposte.parry", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.riposte.keys")
    private lateinit var config: RiposteClientConfig
    private val finisherKey = KeyMapping("key.riposte.finisher", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.riposte.keys")
    private val promptTexture = ResourceLocation.fromNamespaceAndPath("riposte", "textures/gui/finisher_prompt.png")
    private val outlineId = ResourceLocation.fromNamespaceAndPath("riposte", "shaders/post/lethal_parry.json")
    private var promptId = -1
    private var flashUntil = 0L
    private var recoilUntil = 0L
    private var outlineUntil = 0L
    private var outline: PostChain? = null
    private val layerId = ResourceLocation.fromNamespaceAndPath("riposte", "animation")

    fun register(bus: IEventBus) {
        config = ConfigApiJava.registerAndLoadConfig(::RiposteClientConfig, RegisterType.CLIENT)
        bus.addListener<RegisterKeyMappingsEvent> {
            it.register(parryKey)
            it.register(finisherKey)
        }
        bus.addListener<RegisterGuiLayersEvent> {
            it.registerAboveAll(ResourceLocation.fromNamespaceAndPath("riposte", "combat_hud")) { graphics, _ ->
                drawHud(graphics)
            }
        }
        NeoForge.EVENT_BUS.addListener<ViewportEvent.ComputeCameraAngles> {
            val remaining = (recoilUntil - now()).coerceIn(0L, 250L)
            if (config.cameraRecoil && remaining > 0) {
                it.pitch += config.recoilIntensity * remaining / 2500f
            }
        }
        NeoForge.EVENT_BUS.addListener<ClientTickEvent.Post> {
            val client = Minecraft.getInstance()
            if (client.level == null || client.player == null) {
                promptId = -1
                flashUntil = 0L
                recoilUntil = 0L
                clearOutline(client)
            }
            if (outline != null && (!config.lethalParryShader || now() >= outlineUntil)) clearOutline(client)
            while (finisherKey.consumeClick()) {
                if (promptId >= 0 && client.connection?.hasChannel(ExecuteFinisher.TYPE) == true) {
                    PacketDistributor.sendToServer(ExecuteFinisher(promptId))
                }
            }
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

    fun firstPersonAnimation(player: AbstractClientPlayer): IAnimation? {
        if (!config.firstPersonAnimations) return null
        return PlayerAnimationAccess.getPlayerAssociatedData(player).get(layerId)?.takeIf { it.isActive }
    }

    fun setPrompt(packet: FinisherPrompt) {
        promptId = packet.entityId
    }

    private fun drawHud(graphics: GuiGraphics) {
        val client = Minecraft.getInstance()
        if (client.player == null) return
        if (config.screenFlash && flashUntil > now()) {
            val color = if (config.screenFlashType == RiposteClientConfig.FlashType.WHITE) 0x55FFFFFF else 0x55000000
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), color)
        }
        if (promptId < 0 || client.level?.getEntity(promptId)?.isAlive != true) return
        val x = graphics.guiWidth() / 2
        val y = graphics.guiHeight() / 2 + 20
        graphics.blit(promptTexture, x - 8, y - 8, 0f, 0f, 16, 16, 16, 16)
        graphics.drawCenteredString(client.font, finisherKey.translatedKeyMessage, x, y - 4, 0xFFFFFF)
    }

    private fun clearOutline(client: Minecraft) {
        if (outline != null && client.gameRenderer.currentEffect() === outline) {
            client.gameRenderer.shutdownEffect()
        }
        outline = null
    }

    private fun startOutline(client: Minecraft) {
        if (!config.lethalParryShader) return
        val renderer = client.gameRenderer
        if (renderer.currentEffect() == null) {
            renderer.loadEffect(outlineId)
            outline = renderer.currentEffect()
        }
        outlineUntil = now() + config.lethalShaderDurationMs.coerceAtLeast(0)
    }

    private fun now(): Long = System.nanoTime() / 1_000_000

    fun animate(packet: ParryAnimation) {
        val client = Minecraft.getInstance()
        val player = client.level?.getEntity(packet.entityId) as? AbstractClientPlayer ?: return
        if (player === client.player) {
            when (packet.key) {
                "lethal_outline" -> { startOutline(client); return }
                "finisher_flash" -> { flashUntil = now() + config.screenFlashDurationMs; return }
                "finisher_camera_recoil", "finisher_camera_shake", "finisher_camera_move" -> {
                    recoilUntil = now() + 250L
                    return
                }
            }
        }
        val id = ResourceLocation.tryBuild("riposte", packet.key) ?: return
        val animation = PlayerAnimationRegistry.getAnimation(id) as? KeyframeAnimation ?: return
        @Suppress("UNCHECKED_CAST")
        val layer = PlayerAnimationAccess.getPlayerAssociatedData(player).get(layerId) as? ModifierLayer<IAnimation> ?: return
        val playback = KeyframeAnimationPlayer(animation)
        if (player === client.player && config.firstPersonAnimations) {
            playback.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
            playback.setFirstPersonConfiguration(FirstPersonConfiguration(true, true, true, true))
        }
        layer.setAnimation(playback)
    }
}
