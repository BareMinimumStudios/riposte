package nel.riposte.neoforge

import com.mojang.blaze3d.platform.InputConstants
import dev.kosmx.playerAnim.api.TransformType
import dev.kosmx.playerAnim.core.util.Vec3f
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
import nel.riposte.FinisherCameraTrack
import nel.riposte.FinisherCameraOffset
import nel.riposte.client.config.RiposteClientConfig
import net.minecraft.client.KeyMapping
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.RenderType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.util.Mth
import net.minecraft.client.renderer.PostChain
import net.minecraft.client.Minecraft
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.resources.ResourceLocation
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent
import net.neoforged.neoforge.client.event.RenderLevelStageEvent
import net.neoforged.neoforge.client.event.ViewportEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.network.PacketDistributor
import org.lwjgl.glfw.GLFW
import org.joml.Vector3f
import kotlin.math.sin
import kotlin.math.cos

internal object NeoForgeParryClient {
    private val parryKey = KeyMapping("key.riposte.parry", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.riposte.keys")
    private lateinit var config: RiposteClientConfig
    private val finisherKey = KeyMapping("key.riposte.finisher", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.riposte.keys")
    private val promptTexture = ResourceLocation.fromNamespaceAndPath("riposte", "textures/gui/finisher_prompt.png")
    private val outlineId = ResourceLocation.fromNamespaceAndPath("riposte", "shaders/post/lethal_parry.json")
    private var promptId = -1
    private var flashUntil = 0L
    private var recoilAt: Long? = null
    private var parryAt: Long? = null
    private var fallParry = false
    private var finisherCameraTrack: FinisherCameraTrack? = null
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
        NeoForge.EVENT_BUS.addListener(::drawFinisherPrompt)
        NeoForge.EVENT_BUS.addListener(::applyCameraAngles)
        NeoForge.EVENT_BUS.addListener<ViewportEvent.ComputeFov> { event ->
            if (!config.fovChange || !event.usedConfiguredFov() || event.camera.entity !== Minecraft.getInstance().player) {
                return@addListener
            }
            val start = parryAt ?: return@addListener
            val elapsed = now() - start
            val duration = config.fovDurationMs
            if (elapsed !in 0L until duration.toLong()) return@addListener
            val strength = if (elapsed <= 40L) sin(elapsed / 40.0 * (Math.PI / 2))
                else (1.0 - (elapsed - 40.0) / (duration - 40.0)).let { it * it * it }
            event.fov += config.fovZoom * strength
        }
        NeoForge.EVENT_BUS.addListener<ClientTickEvent.Post> {
            val client = Minecraft.getInstance()
            if (client.level == null || client.player == null) {
                promptId = -1
                flashUntil = 0L
                recoilAt = null
                parryAt = null
                fallParry = false
                finisherCameraTrack = null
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

    private fun applyCameraAngles(event: ViewportEvent.ComputeCameraAngles) {
        val client = Minecraft.getInstance()
        val player = client.player ?: return
        if (event.camera.entity !== player) return

        val offset = finisherCameraOffset(player, event.partialTick.toFloat(), !event.camera.isDetached)
        if (offset != null) {
            event.pitch += offset.pitch
            event.yaw += offset.yaw
            return
        }

        val recoil = fade(recoilAt, config.recoilDurationMs)
        if (config.cameraRecoil && recoil > 0f) {
            val angle = if (fallParry) Math.PI / 2 else java.util.Random(recoilAt ?: 0L).nextDouble() * Math.PI * 2
            val strength = config.recoilIntensity * recoil * recoil * recoil
            event.pitch += sin(angle).toFloat() * strength
            event.yaw += cos(angle).toFloat() * strength
        }
        if (config.cameraShake) {
            val noise = recoilNoise()
            event.pitch += noise.x * config.shakeIntensity * noise.z * 3f
            event.yaw += noise.y * config.shakeIntensity * noise.z * 3f
        }
    }

    private fun finisherCameraOffset(player: AbstractClientPlayer, partialTick: Float, firstPerson: Boolean): FinisherCameraOffset? {
        val track = finisherCameraTrack ?: return null
        val data = PlayerAnimationAccess.getPlayerAssociatedData(player).get(layerId) as? ModifierLayer<*> ?: return null
        val playback = data.animation as? KeyframeAnimationPlayer ?: return null
        if (!playback.isActive) return null
        val head = if (firstPerson && track.trackHead) {
            playback.get3DTransform("head", TransformType.ROTATION, partialTick, Vec3f(0f, 0f, 0f))
        } else null
        return track.sample(playback.currentTick + partialTick, firstPerson, config,
            Math.toDegrees(head?.x?.toDouble() ?: 0.0).toFloat(),
            Math.toDegrees(head?.y?.toDouble() ?: 0.0).toFloat())
    }

    fun cameraMovement(firstPerson: Boolean, partialTick: Float): Vector3f? {
        val player = Minecraft.getInstance().player
        val offset = player?.let { finisherCameraOffset(it, partialTick, firstPerson) }
        if (offset != null) return Vector3f(offset.x, offset.y, offset.z)

        val fall = if (config.parryFallCameraFlow && fallParry) fade(parryAt, 1000) else 0f
        val noise = if (config.cameraShake) recoilNoise() else Vector3f()
        if (fall <= 0f && noise.z <= 0f) return null
        return Vector3f(
            noise.x * config.cameraWalkAmplitude * noise.z,
            noise.y * config.cameraWalkAmplitude * noise.z - 0.75f * fall * fall * fall,
            -config.cameraPushback * noise.z,
        )
    }

    private fun recoilNoise(): Vector3f {
        val start = recoilAt ?: return Vector3f()
        val elapsed = now() - start
        if (fallParry || elapsed !in 0L until 250L) return Vector3f()
        val x = (sin(elapsed * 0.1) * cos(elapsed * 0.05)).toFloat()
        val y = (cos(elapsed * 0.13) * sin(elapsed * 0.07)).toFloat()
        return Vector3f(x, y, fade(start, 250))
    }

    private fun fade(start: Long?, duration: Int): Float =
        if (start == null || duration <= 0) 0f
        else (1f - (now() - start).toFloat() / duration).coerceIn(0f, 1f)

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
    }

    private fun drawFinisherPrompt(event: RenderLevelStageEvent) {
        if (event.stage != RenderLevelStageEvent.Stage.AFTER_ENTITIES || promptId < 0) return
        val client = Minecraft.getInstance()
        val target = client.level?.getEntity(promptId) as? LivingEntity ?: return
        if (!target.isAlive || client.player == null || client.options.hideGui) return

        val partial = event.partialTick.getGameTimeDeltaPartialTick(true)
        val camera = event.camera
        val x = Mth.lerp(partial.toDouble(), target.xOld, target.x) - camera.position.x
        val y = Mth.lerp(partial.toDouble(), target.yOld, target.y) - camera.position.y + target.bbHeight * 0.55
        val z = Mth.lerp(partial.toDouble(), target.zOld, target.z) - camera.position.z
        val pose = event.poseStack
        pose.pushPose()
        try {
            pose.translate(x, y, z)
            pose.mulPose(camera.rotation())
            val scale = config.addons.finishers.contextualButtonPromptSize.takeIf { it > 0.001f } ?: 0.025f
            pose.scale(-scale, -scale, scale)
            val matrix = pose.last().pose()
            val buffers = client.renderBuffers().bufferSource()
            val layer = RenderType.textSeeThrough(promptTexture)
            val icon = buffers.getBuffer(layer)
            val light = 0xF000F0
            icon.addVertex(matrix, -16f, -16f, 0f).setColor(-1).setUv(0f, 0f).setLight(light)
            icon.addVertex(matrix, -16f, 16f, 0f).setColor(-1).setUv(0f, 1f).setLight(light)
            icon.addVertex(matrix, 16f, 16f, 0f).setColor(-1).setUv(1f, 1f).setLight(light)
            icon.addVertex(matrix, 16f, -16f, 0f).setColor(-1).setUv(1f, 0f).setLight(light)
            buffers.endBatch(layer)

            val key = finisherKey.translatedKeyMessage
            val textScale = config.addons.finishers.contextualButtonPromptTextScale.coerceIn(0.1f, 4f)
            pose.scale(textScale, textScale, 1f)
            client.font.drawInBatch(key, -client.font.width(key) / 2f, -4f, -1, true,
                pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0, light)
        } finally {
            pose.popPose()
        }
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

            }
        }
        if (player === client.player) {
            when (packet.key) {
                "parry_weapon", "parry_fist", "parry_fall_damage" -> {
                    val time = now()
                    parryAt = time
                    recoilAt = time
                    fallParry = packet.key == "parry_fall_damage"
                    if (!fallParry) flashUntil = time + config.screenFlashDurationMs
                }
                "weapon_kick_hit", "kick_hit" -> {
                    flashUntil = now() + config.screenFlashDurationMs
                    fallParry = false
                }
            }
        }
        val id = ResourceLocation.tryBuild("riposte", packet.key) ?: return
        val animation = PlayerAnimationRegistry.getAnimation(id) as? KeyframeAnimation ?: return
        @Suppress("UNCHECKED_CAST")
        val layer = PlayerAnimationAccess.getPlayerAssociatedData(player).get(layerId) as? ModifierLayer<IAnimation> ?: return
        if (player === client.player) finisherCameraTrack = packet.cameraTrack
        val playback = KeyframeAnimationPlayer(animation)
        if (player === client.player && config.firstPersonAnimations) {
            playback.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
            playback.setFirstPersonConfiguration(FirstPersonConfiguration(true, true, true, true))
        }
        layer.setAnimation(playback)
    }
}
