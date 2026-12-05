package nel.riposte.neoforge

import com.zigythebird.playeranim.animation.PlayerAnimResources
import com.zigythebird.playeranim.animation.PlayerAnimationController
import com.zigythebird.playeranim.api.PlayerAnimationAccess
import com.zigythebird.playeranim.api.PlayerAnimationFactory
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode
import com.zigythebird.playeranimcore.enums.PlayState
import nel.riposte.BetterCombatSwing
import nel.riposte.ParryAnimations
import nel.riposte.RipostePalPlayback
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent
import com.mojang.blaze3d.platform.InputConstants
import me.fzzyhmstrs.fzzy_config.api.ConfigApiJava
import me.fzzyhmstrs.fzzy_config.api.RegisterType
import nel.riposte.CombatFlash
import nel.riposte.CooldownHud
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import nel.riposte.FinisherCameraTrack
import nel.riposte.ParryCameraMotion
import nel.riposte.FinisherCameraOffset
import nel.riposte.client.config.RiposteClientConfig
import net.minecraft.client.KeyMapping
import net.minecraft.core.particles.ParticleTypes
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.RenderType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.util.Mth
import net.minecraft.client.Minecraft
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.resources.ResourceLocation
import net.neoforged.bus.api.IEventBus
import net.minecraft.world.InteractionHand
import net.minecraft.world.phys.EntityHitResult
import net.neoforged.neoforge.client.event.InputEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent
import net.neoforged.neoforge.client.event.RenderFrameEvent
import net.neoforged.neoforge.client.event.RenderLevelStageEvent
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
    private val parryIconFull = guiTexture("cooldown_parry")
    private val parryIconEmpty = guiTexture("cooldown_parry_empty")
    private val parryIconCharging = guiTexture("cooldown_parry_charging")

    private var cooldownStartedAt: Long? = null
    private var cooldownDuration = 0L
    private var wasCharging = false
    private var promptId = -1
    private var flashAt: Long? = null
    private var parryAt: Long? = null
    private var fallParry = false
    private val finisherLook = FinisherLook()
    private var finisherCameraTrack: FinisherCameraTrack? = null
    private val finisherEndTicks = java.util.WeakHashMap<AbstractClientPlayer, Int>()
    private var outlineUntil = 0L
    private val layerId = ResourceLocation.fromNamespaceAndPath("riposte", "animation")

    fun register(bus: IEventBus) {
        config = ConfigApiJava.registerAndLoadConfig(::RiposteClientConfig, RegisterType.CLIENT)
        bus.addListener<RegisterKeyMappingsEvent> {
            it.register(parryKey)
            it.register(finisherKey)
        }
        bus.addListener<RegisterParticleProvidersEvent> { event ->
            event.registerSpriteSet(NeoForgeRiposte.parryTrail.get(), NeoForgeTrailParticle::HeavyFactory)
            event.registerSpriteSet(NeoForgeRiposte.parryTrailLight.get(), NeoForgeTrailParticle::LightFactory)
        }
        bus.addListener<RegisterGuiLayersEvent> {
            it.registerAboveAll(ResourceLocation.fromNamespaceAndPath("riposte", "combat_hud")) { graphics, _ ->
                drawHud(graphics)
            }
        }
        NeoForge.EVENT_BUS.addListener(::drawFinisherPrompt)
        NeoForge.EVENT_BUS.addListener<RenderFrameEvent.Pre> { updateOutline(Minecraft.getInstance()) }
        NeoForge.EVENT_BUS.addListener<InputEvent.InteractionKeyMappingTriggered> { event ->
            if (!event.isUseItem || event.hand != InteractionHand.MAIN_HAND ||
                config.parryActivation != RiposteClientConfig.ExecutionMode.CAMERA
            ) return@addListener
            val client = Minecraft.getInstance()
            val target = (client.hitResult as? EntityHitResult)?.entity as? LivingEntity ?: return@addListener
            if (target.isAlive && requestParry(client)) {
                event.isCanceled = true
                event.setSwingHand(false)
            }
        }
        NeoForge.EVENT_BUS.addListener<ViewportEvent.ComputeFov> { event ->
            if (event.camera.entity !== Minecraft.getInstance().player) {
                return@addListener
            }
            val start = parryAt ?: return@addListener
            val offset = ParryCameraMotion.fovOffset(now() - start, config) ?: return@addListener
            event.fov += offset
        }
        NeoForge.EVENT_BUS.addListener<ClientTickEvent.Post> {
            val client = Minecraft.getInstance()
            if (client.level == null || client.player == null) {
                cooldownStartedAt = null
                wasCharging = false
                promptId = -1
                flashAt = null
                parryAt = null
                fallParry = false
                finisherLook.clear()
                finisherCameraTrack = null
                finisherEndTicks.clear()
                clearOutline(client)
            }
            updateOutline(client)
            while (finisherKey.consumeClick()) {
                if (promptId >= 0 && client.connection?.hasChannel(ExecuteFinisher.TYPE) == true) {
                    PacketDistributor.sendToServer(ExecuteFinisher(promptId))
                }
            }
            while (parryKey.consumeClick()) {
                if (config.parryActivation == RiposteClientConfig.ExecutionMode.KEYBIND) requestParry(client)
            }
        }
        bus.addListener<FMLClientSetupEvent> { event ->
            event.enqueueWork {
                PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(layerId, 1000) { player ->
                    PlayerAnimationController(player) { _, _, _ -> PlayState.STOP }
                }
            }
        }
    }

    private fun finisherCameraOffset(player: AbstractClientPlayer, partialTick: Float, firstPerson: Boolean): FinisherCameraOffset? {
        val track = finisherCameraTrack ?: return null
        val playback = activeAnimation(player) ?: return null
        val head = if (firstPerson && track.trackHead) {
            playback.getBone("head")
        } else null
        return track.sample(playback.animationTicks - (playback.animationData?.partialTick ?: 0f) + partialTick, firstPerson, config,
            Math.toDegrees(head?.rotX?.toDouble() ?: 0.0).toFloat(),
            Math.toDegrees(head?.rotY?.toDouble() ?: 0.0).toFloat())
    }

    fun cameraOffset(player: AbstractClientPlayer, partialTick: Float, firstPerson: Boolean): FinisherCameraOffset? {
        finisherCameraOffset(player, partialTick, firstPerson)?.let { return it }

        val start = parryAt ?: return null
        return ParryCameraMotion.sample(start, now(), fallParry, config)
    }

    fun shouldAlignFacing(player: AbstractClientPlayer): Boolean {
        val endTick = finisherEndTicks[player]
        if (endTick != null) {
            if (player.tickCount < endTick) return true
            finisherEndTicks.remove(player)
        }
        return activeAnimation(player) != null
    }

    private fun controller(player: AbstractClientPlayer): PlayerAnimationController? =
        PlayerAnimationAccess.getPlayerAnimationLayer(player, layerId) as? PlayerAnimationController

    fun activeAnimation(player: AbstractClientPlayer): PlayerAnimationController? =
        controller(player)?.takeIf { it.isActive }

    fun firstPersonAnimation(player: AbstractClientPlayer): PlayerAnimationController? =
        if (config.firstPersonAnimations) activeAnimation(player) else null

    fun setPrompt(packet: FinisherPrompt) {
        promptId = packet.entityId
    }

    private fun requestParry(client: Minecraft): Boolean {
        if (BetterCombatSwing.isActive(client)) return false
        val player = client.player ?: return false
        if (!player.isAlive || player.isSpectator || player.isUsingItem && !NeoForgeRiposte.allowsParryWhileUsingItem()) return false
        if (finisherCameraTrack != null && activeAnimation(player) != null) return false
        val started = cooldownStartedAt
        if (started != null && now() - started < cooldownDuration) return false
        if (client.connection?.hasChannel(ParryRequest.TYPE) != true) return false
        PacketDistributor.sendToServer(ParryRequest)
        return true
    }

    fun startCooldown(duration: Long, elapsed: Long) {
        cooldownStartedAt = now() - elapsed
        cooldownDuration = duration
    }

    private fun guiTexture(name: String) = ResourceLocation.fromNamespaceAndPath("riposte", "textures/gui/$name.png")

    private fun drawHud(graphics: GuiGraphics) {
        val client = Minecraft.getInstance()
        val player = client.player ?: return
        if (client.options.hideGui) {
            wasCharging = false
            return
        }
        val time = now()
        val flash = flashAt
        if (!fallParry && flash != null) CombatFlash.color(time - flash, config)?.let { color ->
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), color)
        }

        val elapsed = cooldownStartedAt?.let { time - it } ?: Long.MAX_VALUE
        val icon = CooldownHud.icon(config, graphics.guiWidth(), graphics.guiHeight(), elapsed, cooldownDuration)
        if (icon == null) {
            wasCharging = false
            return
        }
        val pose = graphics.pose()
        pose.pushPose()
        try {
            pose.translate(icon.x.toDouble(), icon.y.toDouble(), 0.0)
            pose.scale(config.iconScale, config.iconScale, 1f)
            if (icon.ready) {
                graphics.blit(parryIconFull, -8, -8, 0f, 0f, 16, 16, 16, 16)
                if (wasCharging && config.playCooldownSound) {
                    client.soundManager.play(SimpleSoundInstance.forUI(NeoForgeRiposte.cooldownReady.get(), 0.7f + player.random.nextFloat() * 0.6f, 1f))
                }
                wasCharging = false
            } else {
                wasCharging = true
                graphics.blit(parryIconEmpty, -8, -8, 0f, 0f, 16, 16, 16, 16)
                val fill = icon.fill
                if (fill > 0) graphics.blit(parryIconCharging, -8, 8 - fill, 0f, (16 - fill).toFloat(), 16, fill, 16, 16)
            }
        } finally {
            pose.popPose()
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

    private fun startOutline(client: Minecraft) {
        val duration = config.lethalShaderDurationMs
        if (!config.lethalParryShader || duration <= 0 || client.level == null) return
        val effect = client.gameRenderer.currentEffect()
        if (effect != null && effect.name != outlineId.toString()) return
        outlineUntil = now() + duration
        if (effect == null) client.gameRenderer.loadEffect(outlineId)
    }

    private fun updateOutline(client: Minecraft) {
        if (client.player == null || !config.lethalParryShader || now() >= outlineUntil) {
            clearOutline(client)
        }
    }

    private fun clearOutline(client: Minecraft) {
        val effect = client.gameRenderer.currentEffect()
        if (effect?.name == outlineId.toString()) client.gameRenderer.shutdownEffect()
        outlineUntil = 0L
    }

    fun showParryParticles(packet: ParryVisuals) {
        val level = Minecraft.getInstance().level ?: return
        val settings = config.particles
        val (x, y, z) = packet.position.let { Triple(it.x, it.y, it.z) }
        if (packet.fall) {
            if (!settings.parryFallParticle) return
            repeat(36) { index ->
                val angle = index * (Math.PI * 2 / 36.0)
                val dx = kotlin.math.cos(angle)
                val dz = kotlin.math.sin(angle)
                level.addParticle(ParticleTypes.CLOUD, x + dx * 1.5, y + 0.2, z + dz * 1.5, dx * 0.2, 0.1, dz * 0.2)
                level.addParticle(ParticleTypes.POOF, x + dx * 1.5, y + 0.2, z + dz * 1.5, dx * 0.2, 0.1, dz * 0.2)
            }
            return
        }
        val random = level.random
        if (settings.particleNormal) repeat(settings.normalParticleCount.coerceAtLeast(0)) {
            val velocity = settings.normalParticleVelocity
            level.addParticle(ParticleTypes.FIREWORK, x, y, z,
                random.nextGaussian() * velocity, random.nextGaussian() * velocity, random.nextGaussian() * velocity)
        }
        if (packet.weapon && settings.particleHeavy) {
            val trail = if (packet.heavy) NeoForgeRiposte.parryTrail.get() else NeoForgeRiposte.parryTrailLight.get()
            repeat(settings.heavyParticleCount.coerceAtLeast(0)) {
                val velocity = settings.heavyParticleVelocity
                level.addParticle(trail, x, y, z, (random.nextDouble() - 0.5) * velocity,
                    (random.nextDouble() - 0.5) * velocity, (random.nextDouble() - 0.5) * velocity)
            }
        }
    }

    fun updateFinisherLook(): Boolean {
        val client = Minecraft.getInstance()
        val player = client.player ?: return false
        val settings = config.addons.finishers
        return finisherLook.update(player, settings.cameraLock, settings.cameraCenterPanningDurationMs, now(),
            client.timer.getGameTimeDeltaPartialTick(true))
    }

    private fun now(): Long = System.nanoTime() / 1_000_000

    fun animate(packet: ParryAnimation) {
        val client = Minecraft.getInstance()
        val player = client.level?.getEntity(packet.entityId) as? AbstractClientPlayer ?: return
        if (player === client.player) {
            when (packet.key) {
                "lethal_outline" -> { startOutline(client); return }
                "finisher_flash" -> { flashAt = now(); return }
                "finisher_stop" -> {
                    finisherLook.finish(player, now())
                    return
                }

            }
        }
        if (player === client.player) {
            when (packet.key) {
                ParryAnimations.FALL, in ParryAnimations.ground -> {
                    val time = now()
                    parryAt = time
                    fallParry = packet.key == ParryAnimations.FALL
                    if (!fallParry) flashAt = time
                }
                "weapon_kick_hit", "kick_hit" -> {
                    flashAt = now()
                    fallParry = false
                }
            }
        }
        val id = ResourceLocation.tryBuild("riposte", packet.key) ?: return
        val animation = PlayerAnimResources.getAnimation(id) ?: return
        val playback = controller(player) ?: return
        packet.cameraTrack?.let { finisherEndTicks[player] = player.tickCount + it.duration }
        if (player === client.player) {
            finisherCameraTrack = packet.cameraTrack
            packet.cameraTrack?.takeIf { packet.targetId >= 0 }?.let {
                finisherLook.start(player, packet.targetId, it.duration, now())
            }
        }
        if (player === client.player) {
            playback.setFirstPersonModeHandler { controller ->
                if (config.firstPersonAnimations) RipostePalPlayback.firstPersonMode(controller) else FirstPersonMode.NONE
            }
            playback.setFirstPersonConfigurationHandler {
                val arms = config.showParryArms || !packet.key.startsWith("parry_weapon")
                FirstPersonConfiguration(arms, arms, true, true)
            }
        }
        RipostePalPlayback.configureParryView(playback, packet.key)
        RipostePalPlayback.play(playback, animation)
    }
}
