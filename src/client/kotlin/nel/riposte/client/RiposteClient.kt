package nel.riposte.client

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
import com.mojang.blaze3d.systems.RenderSystem
import dev.emi.trinkets.api.client.TrinketRenderer
import dev.emi.trinkets.api.client.TrinketRendererRegistry
import java.util.Locale
import java.util.Random
import java.util.concurrent.ConcurrentHashMap
import me.fzzyhmstrs.fzzy_config.api.ConfigApiJava
import me.fzzyhmstrs.fzzy_config.api.RegisterType
import nel.riposte.CombatFlash
import nel.riposte.CooldownHud
import nel.riposte.FinisherData
import nel.riposte.FinisherEligibility
import nel.riposte.ParryData
import nel.riposte.Riposte
import nel.riposte.client.compat.EMFCompat
import nel.riposte.client.compat.FPMCompat
import nel.riposte.client.config.RiposteClientConfig
import nel.riposte.client.mixin.GameRendererInvoker
import nel.riposte.client.particle.ParryTrailParticle
import nel.riposte.config.RiposteConfig
import nel.riposte.item.AccessoryLookup
import nel.riposte.network.RipostePayloads
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.fabricmc.fabric.api.event.player.UseEntityCallback
import net.fabricmc.fabric.api.resource.ResourceManagerHelper
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.network.AbstractClientPlayerEntity
import net.minecraft.client.option.KeyBinding
import net.minecraft.client.render.RenderLayer
import net.minecraft.client.render.VertexConsumer
import net.minecraft.client.sound.PositionedSoundInstance
import net.minecraft.client.util.InputUtil
import net.minecraft.entity.LivingEntity
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.item.MiningToolItem
import net.minecraft.item.SwordItem
import net.minecraft.item.TridentItem
import net.minecraft.particle.ParticleTypes
import net.minecraft.resource.ResourceManager
import net.minecraft.resource.ResourceType
import net.minecraft.sound.SoundEvent
import net.minecraft.util.ActionResult
import net.minecraft.util.Hand
import net.minecraft.util.Identifier
import net.minecraft.util.math.MathHelper
import org.joml.Matrix4f
import org.lwjgl.glfw.GLFW

class RiposteClient : ClientModInitializer {
    private lateinit var parryKey: KeyBinding
    private lateinit var finisherKey: KeyBinding
    private var finisherPromptTarget: LivingEntity? = null
    private var outlineUntil = 0L
    private var wasCharging = false

    override fun onInitializeClient() {
        if (FabricLoader.getInstance().isModLoaded("entity_model_features")) EMFCompat.init()
        CLIENT_CONFIG = ConfigApiJava.registerAndLoadConfig(::RiposteClientConfig, RegisterType.CLIENT)
        ParticleFactoryRegistry.getInstance().register(Riposte.PARRY_TRAIL, ParryTrailParticle::HeavyFactory)
        ParticleFactoryRegistry.getInstance().register(Riposte.PARRY_TRAIL_LIGHT, ParryTrailParticle::LightFactory)
        parryKey = bindKey("parry", GLFW.GLFW_KEY_R)
        finisherKey = bindKey("finisher", GLFW.GLFW_KEY_H)

        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(id("animation"), 1000) { player ->
            PlayerAnimationController(player) { _, _, _ -> PlayState.STOP }
        }

        val emptyRenderer = TrinketRenderer { _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
        for (item in listOf(Riposte.IRON_GUARD, Riposte.LEATHER_SOCK, Riposte.VOID_GUARD, Riposte.COPPER_GUARD,
            Riposte.BLOODLUSTFUL_RING, Riposte.HONORABLE_CAPE, Riposte.NEURAL_LINK, Riposte.SHULKER_HEAD_PLATE)) {
            TrinketRendererRegistry.registerRenderer(item, emptyRenderer)
        }

        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(object : SimpleSynchronousResourceReloadListener {
            override fun getFabricId() = id("icon_padding_calculator")
            override fun reload(manager: ResourceManager) {
                keyTextures.clear()
            }
        })
        registerPackets()
        ClientTickEvents.START_CLIENT_TICK.register(::startTick)
        ClientTickEvents.END_CLIENT_TICK.register(::endTick)
        ClientPlayConnectionEvents.DISCONNECT.register { _, client ->
            clearLethalOutline(client)
            finisherPromptTarget = null
        }
        UseEntityCallback.EVENT.register { _, world, hand, _, _ ->
            if (world.isClient && hand == Hand.MAIN_HAND &&
                CLIENT_CONFIG.parryActivation == RiposteClientConfig.ExecutionMode.CAMERA &&
                attemptParry(MinecraftClient.getInstance())
            ) ActionResult.SUCCESS else ActionResult.PASS
        }
        WorldRenderEvents.START.register { updateOutline(MinecraftClient.getInstance()) }
        WorldRenderEvents.AFTER_ENTITIES.register(::drawPrompt)
        HudRenderCallback.EVENT.register { graphics, _ -> drawHud(graphics) }
    }

    private fun bindKey(key: String, code: Int): KeyBinding = KeyBindingHelper.registerKeyBinding(
        KeyBinding("key.riposte." + key, InputUtil.Type.KEYSYM, code, "category.riposte.keys"),
    )

    private fun registerPackets() {
        ClientPlayNetworking.registerGlobalReceiver(RipostePayloads.FallParryVfxPayload.ID) { packet, context ->
            context.client().execute { fallParticles(context.client(), packet) }
        }
        ClientPlayNetworking.registerGlobalReceiver(RipostePayloads.ParryVfxPayload.ID) { packet, context ->
            context.client().execute { parryParticles(context.client(), packet) }
        }
        ClientPlayNetworking.registerGlobalReceiver(RipostePayloads.LethalVfxPayload.ID) { _, context ->
            context.client().execute { startLethalOutline(context.client()) }
        }
        ClientPlayNetworking.registerGlobalReceiver(RipostePayloads.SyncFinisherGaugePayload.ID) { packet, context ->
            context.client().execute {
                val data = context.client().player as? FinisherData ?: return@execute
                data.setFinisherGauge(packet.targetId, packet.gauge)
                data.setParryCount(packet.targetId, packet.parryCount)
            }
        }
        ClientPlayNetworking.registerGlobalReceiver(RipostePayloads.ParrySuccessPayload.ID) { packet, context ->
            context.client().execute { onParrySuccess(context.client(), packet) }
        }
        ClientPlayNetworking.registerGlobalReceiver(RipostePayloads.ComboSuccessPayload.ID) { _, context ->
            context.client().execute {
                val player = context.client().player ?: return@execute
                (player as ParryData).successfulComboTimestamp = System.currentTimeMillis()
                lastParryWasFall = false
                playFirstPersonAnimation(player, if (hasWeapon(player)) "weapon_kick_hit" else "kick_hit")
            }
        }
        ClientPlayNetworking.registerGlobalReceiver(RipostePayloads.StartFinisherAnimPayload.ID) { packet, context ->
            context.client().execute { onFinisherStart(context.client(), packet) }
        }
        ClientPlayNetworking.registerGlobalReceiver(RipostePayloads.FinisherFlashPayload.ID) { _, context ->
            context.client().execute { finisherFlashTimestamp = System.currentTimeMillis() }
        }
    }

    private fun fallParticles(client: MinecraftClient, packet: RipostePayloads.FallParryVfxPayload) {
        val world = client.world ?: return
        if (!CLIENT_CONFIG.particles.parryFallParticle) return
        repeat(36) { index ->
            val angle = index * (Math.PI * 2 / 36.0)
            val x = packet.x + kotlin.math.cos(angle) * 1.5
            val z = packet.z + kotlin.math.sin(angle) * 1.5
            val vx = kotlin.math.cos(angle) * 0.2
            val vz = kotlin.math.sin(angle) * 0.2
            world.addParticle(ParticleTypes.CLOUD, x, packet.y + 0.2, z, vx, 0.1, vz)
            world.addParticle(ParticleTypes.POOF, x, packet.y + 0.2, z, vx, 0.1, vz)
        }
    }

    private fun parryParticles(client: MinecraftClient, packet: RipostePayloads.ParryVfxPayload) {
        val world = client.world ?: return
        val options = CLIENT_CONFIG.particles
        if (options.particleNormal) {
            for (index in 0 until options.normalParticleCount) {
                val velocity = options.normalParticleVelocity
                world.addParticle(ParticleTypes.FIREWORK, packet.x, packet.y, packet.z,
                    random.nextGaussian() * velocity, random.nextGaussian() * velocity, random.nextGaussian() * velocity)
            }
        }
        if (packet.isWeapon && options.particleHeavy) {
            val particle = if (packet.isHeavyDamage) Riposte.PARRY_TRAIL else Riposte.PARRY_TRAIL_LIGHT
            for (index in 0 until options.heavyParticleCount) {
                val velocity = options.heavyParticleVelocity
                world.addParticle(particle, packet.x, packet.y, packet.z,
                    (random.nextDouble() - 0.5) * velocity, (random.nextDouble() - 0.5) * velocity,
                    (random.nextDouble() - 0.5) * velocity)
            }
        }
    }

    private fun onParrySuccess(client: MinecraftClient, packet: RipostePayloads.ParrySuccessPayload) {
        val player = client.player ?: return
        val data = player as ParryData
        val now = System.currentTimeMillis()
        data.successfulParryTimestamp = now
        lastParryWasFall = packet.isFallParry
        if (lastParryWasFall) data.parryTimestamp = now
        val config = Riposte.CONFIG
        if (config.enableSuccessParryRecharge) data.refundParryCooldown(config.globalParryCooldownRecharge.toFloat())
        if (AccessoryLookup.find(player)?.isEquipped(Riposte.HONORABLE_CAPE) == true) {
            data.refundParryCooldown(config.accessories.honorableCape.cooldownCharge.toFloat())
        }
        val animation = when {
            lastParryWasFall -> ParryAnimations.FALL
            else -> ParryAnimations.groundVariant(hasWeapon(player))
        }
        playFirstPersonAnimation(player, animation)
    }

    private fun onFinisherStart(client: MinecraftClient, packet: RipostePayloads.StartFinisherAnimPayload) {
        val player = client.world?.getPlayerByUuid(packet.playerUuid) as? AbstractClientPlayerEntity ?: return
        val data = player as FinisherData
        if (player === client.player) {
            finisherStartTime = System.currentTimeMillis()
            originalYaw = player.yaw
            originalPitch = player.pitch
            wasExecuting = true
            if (Riposte.CONFIG.addons.finishers.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
                data.consumeFinisherGauge(packet.targetId, 100f)
            } else data.clearParryCount(packet.targetId)
        }
        data.startFinisher(packet.targetId, packet.finisherId, packet.cameraTrack)
        playFirstPersonAnimation(player, packet.animationId)
    }

    private fun startTick(client: MinecraftClient) {
        val player = client.player ?: return
        val executing = (player as FinisherData).isExecutingFinisher
        if (!executing && wasExecuting) {
            finisherEndTime = System.currentTimeMillis()
            lockedYaw = player.yaw
            lockedPitch = player.pitch
            wasExecuting = false
        }
        if (!executing) return
        val options = client.options
        for (key in listOf(options.forwardKey, options.backKey, options.leftKey, options.rightKey,
            options.jumpKey, options.sneakKey, options.attackKey, options.useKey)) {
            key.isPressed = false
        }
    }

    private fun endTick(client: MinecraftClient) {
        updateOutline(client)

        val player = client.player
        if (player != null) {
            val parry = player as ParryData
            val window = parry.getCalculatedWindow(Riposte.CONFIG.parryWindowMs)
            if (!parry.isParryActive(window) &&
                (currentParryAnimation == "parry_fist_ready" || currentParryAnimation == "parry_weapon_ready") &&
                (client.options.attackKey.isPressed || client.options.useKey.isPressed)
            ) {
                getAnimationContainer(player)?.stop()
                currentParryAnimation = ""
            }
        }

        while (parryKey.wasPressed()) {
            if (CLIENT_CONFIG.parryActivation == RiposteClientConfig.ExecutionMode.KEYBIND) attemptParry(client)
        }
        val target = findFinisherTarget(client)
        finisherPromptTarget = target
        while (finisherKey.wasPressed()) {
            if (target != null && ClientPlayNetworking.canSend(RipostePayloads.ExecuteFinisherPayload.ID)) {
                ClientPlayNetworking.send(RipostePayloads.ExecuteFinisherPayload(target.id))
            }
        }
    }

    private fun drawPrompt(context: WorldRenderContext) {
        val client = MinecraftClient.getInstance()
        if (client.options.hudHidden) return
        val target = finisherPromptTarget ?: return
        val matrices = context.matrixStack() ?: return
        val buffers = context.consumers() ?: return
        if (target.world !== client.world || !target.isAlive) return

        val camera = context.camera()
        val delta = client.renderTickCounter.getTickDelta(true).toDouble()
        val x = MathHelper.lerp(delta, target.lastRenderX, target.x) - camera.pos.x
        val y = MathHelper.lerp(delta, target.lastRenderY, target.y) + target.height * 0.55f - camera.pos.y
        val z = MathHelper.lerp(delta, target.lastRenderZ, target.z) - camera.pos.z
        matrices.push()
        try {
            matrices.translate(x, y, z)
            matrices.multiply(camera.rotation)
            val scale = CLIENT_CONFIG.addons.finishers.contextualButtonPromptSize.takeIf { it > 0.001f } ?: 0.025f
            matrices.scale(-scale, -scale, scale)

            val matrix = matrices.peek().positionMatrix
            val background = buffers.getBuffer(RenderLayer.getTextSeeThrough(finisherPrompt))
            drawPromptQuad(background, matrix, -16f, -16f, 16f, 16f, 0f, KeyTextureInfo(finisherPrompt, 0f, 0f, 1f, 1f))
            val key = getKeyTextureInfo(finisherKey.boundKeyLocalizedText.string.trim())
            val offset = if ("ascii" in key.identifier.path) -2f else 0f
            val text = buffers.getBuffer(RenderLayer.getTextSeeThrough(key.identifier))
            drawPromptQuad(text, matrix, -9.5f + offset, -9.5f, 9.5f + offset, 9.5f, -0.05f, key)
            drawPromptQuad(text, matrix, -9.5f + offset, -9.5f, 9.5f + offset, 9.5f, 0.05f, key)
        } finally {
            matrices.pop()
        }
    }

    private fun drawPromptQuad(
        buffer: VertexConsumer, matrix: Matrix4f, x1: Float, y1: Float, x2: Float, y2: Float, z: Float, key: KeyTextureInfo,
    ) {
        val light = 15728880
        buffer.vertex(matrix, x1, y1, z).color(-1).texture(key.u1, key.v0).light(light)
        buffer.vertex(matrix, x1, y2, z).color(-1).texture(key.u1, key.v1).light(light)
        buffer.vertex(matrix, x2, y2, z).color(-1).texture(key.u0, key.v1).light(light)
        buffer.vertex(matrix, x2, y1, z).color(-1).texture(key.u0, key.v0).light(light)
        buffer.vertex(matrix, x2, y1, z).color(-1).texture(key.u0, key.v0).light(light)
        buffer.vertex(matrix, x2, y2, z).color(-1).texture(key.u0, key.v1).light(light)
        buffer.vertex(matrix, x1, y2, z).color(-1).texture(key.u1, key.v1).light(light)
        buffer.vertex(matrix, x1, y1, z).color(-1).texture(key.u1, key.v0).light(light)
    }

    private fun drawHud(graphics: DrawContext) {
        val client = MinecraftClient.getInstance()
        if (client.options.hudHidden) {
            wasCharging = false
            return
        }
        val data = client.player as? ParryData ?: return
        val width = client.window.scaledWidth
        val height = client.window.scaledHeight
        val now = System.currentTimeMillis()
        val sinceFlash = minOf(now - data.successfulParryTimestamp, now - data.successfulComboTimestamp, now - finisherFlashTimestamp)
        if (!lastParryWasFall) CombatFlash.color(sinceFlash, CLIENT_CONFIG)?.let { color ->
            RenderSystem.enableBlend()
            graphics.fill(0, 0, width, height, color)
            RenderSystem.disableBlend()
        }

        val elapsed = data.parryCooldownElapsedMs(now)
        val cooldown = data.getCalculatedCooldown(Riposte.CONFIG.parryCooldownMs)
        val icon = CooldownHud.icon(CLIENT_CONFIG, width, height, elapsed, cooldown.toLong())
        if (icon == null) {
            wasCharging = false
            return
        }
        val matrices = graphics.matrices
        matrices.push()
        try {
            matrices.translate(icon.x.toDouble(), icon.y.toDouble(), 0.0)
            val scale = CLIENT_CONFIG.iconScale
            matrices.scale(scale, scale, 1f)
            val fill = icon.fill
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
            if (icon.ready) {
                graphics.drawTexture(parryIconFull, -8, -8, 0f, 0f, 16, 16, 16, 16)
                if (wasCharging && CLIENT_CONFIG.playCooldownSound) {
                    client.soundManager.play(PositionedSoundInstance.master(chargeSound, 0.7f + random.nextFloat() * 0.6f, 1f))
                }
                wasCharging = false
            } else {
                wasCharging = true
                graphics.drawTexture(parryIconEmpty, -8, -8, 0f, 0f, 16, 16, 16, 16)
                if (fill > 0) graphics.drawTexture(parryIconCharging, -8, 8 - fill, 0f, (16 - fill).toFloat(), 16, fill, 16, 16)
            }
        } finally {
            matrices.pop()
        }
    }

    private fun startLethalOutline(client: MinecraftClient) {
        val duration = CLIENT_CONFIG.lethalShaderDurationMs
        if (!CLIENT_CONFIG.lethalParryShader || duration <= 0 || client.world == null) return
        val effect = (client.gameRenderer as GameRendererInvoker).`riposte$getPostProcessor`()
        if (effect != null && effect.name != lethalOutlineId.toString()) return
        outlineUntil = System.nanoTime() / 1_000_000 + duration
        if (effect == null) (client.gameRenderer as GameRendererInvoker).invokeLoadPostProcessor(lethalOutlineId)
    }

    private fun updateOutline(client: MinecraftClient) {
        if (client.player == null || !CLIENT_CONFIG.lethalParryShader || System.nanoTime() / 1_000_000 >= outlineUntil) {
            clearLethalOutline(client)
        }
    }

    private fun clearLethalOutline(client: MinecraftClient) {
        val effect = (client.gameRenderer as GameRendererInvoker).`riposte$getPostProcessor`()
        if (effect?.name == lethalOutlineId.toString()) client.gameRenderer.disablePostProcessor()
        outlineUntil = 0L
    }

    private fun findFinisherTarget(client: MinecraftClient): LivingEntity? {
        val player = client.player ?: return null
        val world = client.world ?: return null
        val config = Riposte.CONFIG.addons.finishers
        val data = player as FinisherData
        if (!config.enableFinishers || data.isExecutingFinisher) return null

        var closest: LivingEntity? = null
        var closestDistance = Double.POSITIVE_INFINITY
        val search = player.boundingBox.expand(FinisherEligibility.RANGE)
        for (target in world.getEntitiesByClass(LivingEntity::class.java, search) { it !== player }) {
            val distance = player.squaredDistanceTo(target)
            if (distance >= closestDistance) continue
            val ready = if (config.finisherMode == RiposteConfig.FinisherMode.GAUGE_METER) {
                data.getFinisherGauge(target.id) >= FinisherEligibility.REQUIRED_GAUGE
            } else data.getParryCount(target.id) >= config.finisherParryCountMax
            if (ready && FinisherEligibility.canTarget(player, target)) {
                closest = target
                closestDistance = distance
            }
        }
        return closest
    }

    private fun attemptParry(client: MinecraftClient): Boolean {
        if (BetterCombatSwing.isActive(client)) return false
        val player = client.player ?: return false
        if ((player as FinisherData).isExecutingFinisher) return false
        val data = player as ParryData
        if (!data.canParry(data.getCalculatedCooldown(Riposte.CONFIG.parryCooldownMs))) return false
        data.parryTimestamp = System.currentTimeMillis()
        ClientPlayNetworking.send(RipostePayloads.ParrySyncPayload())
        lastParryWasFall = false
        playFirstPersonAnimation(player, if (hasWeapon(player)) "parry_weapon_ready" else "parry_fist_ready")
        return true
    }

    companion object {
        @JvmField var CLIENT_CONFIG = RiposteClientConfig()
        @JvmField var renderLeftArm = false
        @JvmField var lastParryWasFall = false
        @JvmField var finisherStartTime = 0L
        @JvmField var finisherEndTime = 0L
        @JvmField var originalYaw = 0f
        @JvmField var originalPitch = 0f
        @JvmField var lockedYaw = 0f
        @JvmField var lockedPitch = 0f
        @JvmField var wasExecuting = false
        @JvmField var finisherFlashTimestamp = 0L
        @JvmField var currentParryAnimation = ""

        private val random = Random()
        private val parryIconFull = id("textures/gui/cooldown_parry.png")
        private val parryIconEmpty = id("textures/gui/cooldown_parry_empty.png")
        private val parryIconCharging = id("textures/gui/cooldown_parry_charging.png")
        private val finisherPrompt = id("textures/gui/finisher_prompt.png")
        private val chargeSound = SoundEvent.of(id("cooldown_charge_finish"))
        private val lethalOutlineId = id("shaders/post/lethal_parry.json")
        private val keyTextures = ConcurrentHashMap<String, KeyTextureInfo>()
        private val unsupportedKeyCharacters = Regex("[^a-z0-9_]")

        private fun id(path: String) = Identifier.of(Riposte.MOD_ID, path)

        @JvmStatic
        fun getAnimationContainer(player: AbstractClientPlayerEntity?): PlayerAnimationController? =
            player?.let { PlayerAnimationAccess.getPlayerAnimationLayer(it, id("animation")) as? PlayerAnimationController }

        @JvmStatic
        fun isAnimationActive(player: AbstractClientPlayerEntity?): Boolean {
            if (player == null) return false
            val active = getAnimationContainer(player)?.isActive == true
            if (!active && player === MinecraftClient.getInstance().player) currentParryAnimation = ""
            return active
        }

        @JvmStatic
        fun getKeyTextureInfo(keyString: String?): KeyTextureInfo {
            val normalized = (keyString?.takeIf { it.isNotEmpty() } ?: "H").trim()
            return keyTextures.computeIfAbsent(normalized) { key ->
                val clean = key.lowercase(Locale.ROOT).replace(unsupportedKeyCharacters, "").ifEmpty { "h" }
                val gui = id("textures/gui/" + clean + ".png")
                val candidates = listOf(id("textures/gui/keys/" + clean + ".png"), gui, id("textures/gui/key_" + clean + ".png"))
                val resources = MinecraftClient.getInstance().resourceManager
                val texture = candidates.firstOrNull { resources.getResource(it).isPresent }
                if (texture != null) return@computeIfAbsent KeyTextureInfo(texture, 0f, 0f, 1f, 1f)
                val ascii = (key.firstOrNull(Char::isLetterOrDigit)?.uppercaseChar() ?: 'H').code
                if (ascii !in 32 until 128) return@computeIfAbsent KeyTextureInfo(gui, 0f, 0f, 1f, 1f)
                val u = (ascii % 16) / 16f
                val v = (ascii / 16) / 16f
                KeyTextureInfo(Identifier.of("minecraft", "textures/font/ascii.png"), u, v, u + 1f / 16f, v + 1f / 16f)
            }
        }

        private fun hasWeapon(player: PlayerEntity): Boolean = player.mainHandStack.item.let {
            it is SwordItem || it is MiningToolItem || it is TridentItem
        }

        private fun playFirstPersonAnimation(player: AbstractClientPlayerEntity, requestedName: String) {
            var name = requestedName
            currentParryAnimation = name
            var animation = PlayerAnimResources.getAnimation(id(name))
            if (animation == null && name.lastOrNull() in '1'..'3') {
                name = name.dropLast(1)
                animation = PlayerAnimResources.getAnimation(id(name))
            }
            if (animation == null) return
            val playback = getAnimationContainer(player) ?: return
            val showLeft = "kick_hit" in name || "weapon" in name || "fall_damage" in name ||
                "finisher" in name || "execute" in name || "fist" in name
            renderLeftArm = showLeft

            if (CLIENT_CONFIG.firstPersonAnimations) {
                playback.setFirstPersonModeHandler(RipostePalPlayback::firstPersonMode)
                playback.setFirstPersonConfigurationHandler {
                    val arms = CLIENT_CONFIG.showParryArms || !name.startsWith("parry_weapon")
                    if (FPMCompat.isFpmEnabled) FirstPersonConfiguration(false, false, false, false)
                    else FirstPersonConfiguration(arms, arms && showLeft, true, showLeft)
                }
            } else {
                playback.setFirstPersonMode(FirstPersonMode.NONE)
                playback.setFirstPersonConfiguration(FirstPersonConfiguration(false, false, false, false))
            }
            RipostePalPlayback.configureParryView(playback, name)
            RipostePalPlayback.play(playback, animation)
        }
    }

    class KeyTextureInfo(
        @JvmField val identifier: Identifier,
        @JvmField val u0: Float, @JvmField val v0: Float,
        @JvmField val u1: Float, @JvmField val v1: Float,
    )
}
