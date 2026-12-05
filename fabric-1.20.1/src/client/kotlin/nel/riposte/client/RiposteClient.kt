package nel.riposte.client

import com.mojang.blaze3d.systems.RenderSystem
import dev.emi.trinkets.api.TrinketsApi
import dev.emi.trinkets.api.client.TrinketRenderer
import dev.emi.trinkets.api.client.TrinketRendererRegistry
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode
import dev.kosmx.playerAnim.api.layered.IAnimation
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer
import dev.kosmx.playerAnim.api.layered.ModifierLayer
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier
import dev.kosmx.playerAnim.core.util.Ease
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry
import me.fzzyhmstrs.fzzy_config.api.ConfigApiJava
import me.fzzyhmstrs.fzzy_config.api.RegisterType
import nel.riposte.BetterCombatSwing
import nel.riposte.CooldownHud
import nel.riposte.FinisherData
import nel.riposte.FinisherEligibility
import nel.riposte.FinisherVisuals
import nel.riposte.ParryData
import nel.riposte.Riposte
import nel.riposte.client.compat.EMFCompat
import nel.riposte.client.compat.FPMCompat
import nel.riposte.client.config.RiposteClientConfig
import nel.riposte.client.mixin.GameRendererInvoker
import nel.riposte.client.particle.ParryTrailParticle
import nel.riposte.config.RiposteConfig
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.fabricmc.fabric.api.event.player.UseEntityCallback
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.MinecraftClient
import net.minecraft.client.font.TextRenderer
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.network.AbstractClientPlayerEntity
import net.minecraft.client.option.KeyBinding
import net.minecraft.client.render.RenderLayer
import net.minecraft.client.sound.PositionedSoundInstance
import net.minecraft.client.util.InputUtil
import net.minecraft.entity.LivingEntity
import net.minecraft.item.MiningToolItem
import net.minecraft.item.SwordItem
import net.minecraft.item.TridentItem
import net.minecraft.particle.ParticleTypes
import net.minecraft.sound.SoundEvent
import net.minecraft.util.ActionResult
import net.minecraft.util.Hand
import net.minecraft.util.Identifier
import net.minecraft.util.math.MathHelper
import java.util.Locale
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin
import org.lwjgl.glfw.GLFW

class RiposteClient : ClientModInitializer {
    private lateinit var parryKey: KeyBinding
    private lateinit var finisherKey: KeyBinding
    private var outlineUntil = 0L
    private var finisherFlashTimestamp = 0L
    private var lastFlashTick = -1
    private var wasExecuting = false
    private var wasCharging = false
    private val random = Random()

    override fun onInitializeClient() {
        CLIENT_CONFIG = ConfigApiJava.registerAndLoadConfig(::RiposteClientConfig, RegisterType.CLIENT)
        if (FabricLoader.getInstance().isModLoaded("entity_model_features")) EMFCompat.init()

        ParticleFactoryRegistry.getInstance().apply {
            register(Riposte.PARRY_TRAIL) { ParryTrailParticle.HeavyFactory(it) }
            register(Riposte.PARRY_TRAIL_LIGHT) { ParryTrailParticle.LightFactory(it) }
        }
        parryKey = registerKey("parry", GLFW.GLFW_KEY_R)
        finisherKey = registerKey("finisher", GLFW.GLFW_KEY_H)
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(animationId, 42) { ModifierLayer<IAnimation>() }
        val empty = TrinketRenderer { _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
        listOf(
            Riposte.IRON_GUARD, Riposte.LEATHER_SOCK, Riposte.VOID_GUARD, Riposte.COPPER_GUARD,
            Riposte.BLOODLUSTFUL_RING, Riposte.HONORABLE_CAPE, Riposte.NEURAL_LINK, Riposte.SHULKER_HEAD_PLATE,
        ).forEach { TrinketRendererRegistry.registerRenderer(it, empty) }

        registerPackets()
        ClientTickEvents.START_CLIENT_TICK.register(::startTick)
        ClientTickEvents.END_CLIENT_TICK.register(::endTick)
        WorldRenderEvents.START.register { updateOutline(MinecraftClient.getInstance()) }
        WorldRenderEvents.AFTER_ENTITIES.register(::renderFinisherPrompt)
        HudRenderCallback.EVENT.register { draw, _ -> renderHud(draw) }
        UseEntityCallback.EVENT.register { _, world, hand, _, _ ->
            if (world.isClient && hand == Hand.MAIN_HAND &&
                CLIENT_CONFIG.parryActivation == RiposteClientConfig.ExecutionMode.CAMERA &&
                attemptParry(MinecraftClient.getInstance())
            ) ActionResult.SUCCESS else ActionResult.PASS
        }
    }

    private fun registerKey(name: String, key: Int) = KeyBindingHelper.registerKeyBinding(
        KeyBinding("key.riposte.$name", InputUtil.Type.KEYSYM, key, "category.riposte.keys")
    )

    private fun registerPackets() {
        ClientPlayNetworking.registerGlobalReceiver(Riposte.FALL_PARRY_VFX_PACKET) { client, _, buf, _ ->
            val x = buf.readDouble()
            val y = buf.readDouble()
            val z = buf.readDouble()
            client.execute {
                val world = client.world ?: return@execute
                if (!CLIENT_CONFIG.particles.parryFallParticle) return@execute
                repeat(36) { i ->
                    val angle = i * (Math.PI * 2 / 36.0)
                    val dx = cos(angle)
                    val dz = sin(angle)
                    world.addParticle(ParticleTypes.CLOUD, x + dx * 1.5, y + 0.2, z + dz * 1.5, dx * 0.2, 0.1, dz * 0.2)
                    world.addParticle(ParticleTypes.POOF, x + dx * 1.5, y + 0.2, z + dz * 1.5, dx * 0.2, 0.1, dz * 0.2)
                }
            }
        }

        ClientPlayNetworking.registerGlobalReceiver(Riposte.PARRY_VFX_PACKET) { client, _, buf, _ ->
            val x = buf.readDouble()
            val y = buf.readDouble()
            val z = buf.readDouble()
            buf.readFloat() // Source yaw is carried by the existing packet format.
            val weapon = buf.readBoolean()
            val heavy = buf.readBoolean()
            client.execute { spawnParryParticles(client, x, y, z, weapon, heavy) }
        }

        ClientPlayNetworking.registerGlobalReceiver(Riposte.LETHAL_VFX_PACKET) { client, _, _, _ ->
            client.execute { startLethalOutline(client) }
        }

        ClientPlayNetworking.registerGlobalReceiver(Riposte.SYNC_FINISHER_GAUGE_PACKET) { client, _, buf, _ ->
            val target = buf.readInt()
            val gauge = buf.readFloat()
            val parries = buf.readInt()
            client.execute {
                val state = client.player as? FinisherData ?: return@execute
                state.setFinisherGauge(target, gauge)
                state.setParryCount(target, parries)
            }
        }

        ClientPlayNetworking.registerGlobalReceiver(Riposte.PARRY_SUCCESS_PACKET) { client, _, buf, _ ->
            val fall = buf.readBoolean()
            client.execute {
                val player = client.player ?: return@execute
                val data = player as ParryData
                val now = System.currentTimeMillis()
                data.successfulParryTimestamp = now
                lastParryWasFall = fall
                if (fall) data.parryTimestamp = now
                val config = Riposte.CONFIG
                if (config.enableSuccessParryRecharge) data.refundParryCooldown(config.globalParryCooldownRecharge.toFloat())
                if (TrinketsApi.getTrinketComponent(player).orElse(null)?.isEquipped(Riposte.HONORABLE_CAPE) == true) {
                    data.refundParryCooldown(config.accessories.honorableCape.cooldownCharge.toFloat())
                }
                val clip = when {
                    fall -> "parry_fall_damage"
                    armed(player) -> weaponParries[random.nextInt(weaponParries.size)]
                    else -> fistParries[random.nextInt(fistParries.size)]
                }
                playAnimation(player, clip)
            }
        }

        ClientPlayNetworking.registerGlobalReceiver(Riposte.COMBO_SUCCESS_PACKET) { client, _, _, _ ->
            client.execute {
                val player = client.player ?: return@execute
                (player as ParryData).successfulComboTimestamp = System.currentTimeMillis()
                lastParryWasFall = false
                playAnimation(player, if (armed(player)) "weapon_kick_hit" else "kick_hit")
            }
        }

        ClientPlayNetworking.registerGlobalReceiver(Riposte.START_FINISHER_ANIM_PACKET) { client, _, buf, _ ->
            val uuid = buf.readUuid()
            val target = buf.readInt()
            val id = buf.readString()
            val visuals = FinisherVisuals.read(buf)
            client.execute {
                val player = client.world?.getPlayerByUuid(uuid) as? AbstractClientPlayerEntity ?: return@execute
                if (player === client.player) {
                    finisherStartTime = System.currentTimeMillis()
                    originalYaw = player.yaw
                    originalPitch = player.pitch
                    wasExecuting = true
                }
                val state = player as FinisherData
                state.finisherVisuals = visuals
                state.startFinisher(target, id)
                playAnimation(player, visuals.animation)
            }
        }

        ClientPlayNetworking.registerGlobalReceiver(Riposte.STOP_FINISHER_ANIM_PACKET) { client, _, buf, _ ->
            val uuid = buf.readUuid()
            client.execute {
                val player = client.world?.getPlayerByUuid(uuid) as? AbstractClientPlayerEntity ?: return@execute
                val state = player as FinisherData
                if (state.isExecutingFinisher) {
                    state.cancelFinisher()
                    animationLayer(player)?.setAnimation(null)
                }
            }
        }
    }

    private fun spawnParryParticles(client: MinecraftClient, x: Double, y: Double, z: Double, weapon: Boolean, heavy: Boolean) {
        val world = client.world ?: return
        val options = CLIENT_CONFIG.particles
        if (options.particleNormal) {
            val velocity = options.normalParticleVelocity
            repeat(options.normalParticleCount) {
                world.addParticle(
                    ParticleTypes.FIREWORK, x, y, z, random.nextGaussian() * velocity,
                    random.nextGaussian() * velocity, random.nextGaussian() * velocity,
                )
            }
        }
        if (weapon && options.particleHeavy) {
            val type = if (heavy) Riposte.PARRY_TRAIL else Riposte.PARRY_TRAIL_LIGHT
            val velocity = options.heavyParticleVelocity
            repeat(options.heavyParticleCount) {
                world.addParticle(
                    type, x, y, z, (random.nextDouble() - 0.5) * velocity,
                    (random.nextDouble() - 0.5) * velocity, (random.nextDouble() - 0.5) * velocity,
                )
            }
        }
    }

    private fun startTick(client: MinecraftClient) {
        val player = client.player
        if (player == null) {
            wasExecuting = false
            finisherStartTime = 0
            finisherEndTime = 0
            return
        }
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
            options.jumpKey, options.sneakKey, options.attackKey, options.useKey)
        ) key.isPressed = false
    }

    private fun startLethalOutline(client: MinecraftClient) {
        val duration = CLIENT_CONFIG.lethalShaderDurationMs
        if (!CLIENT_CONFIG.lethalParryShader || duration <= 0 || client.world == null) return
        val effect = client.gameRenderer.postProcessor
        if (effect != null && effect.name != outlineShader.toString()) return
        outlineUntil = System.nanoTime() / 1_000_000 + duration
        if (effect == null) (client.gameRenderer as GameRendererInvoker).invokeLoadPostProcessor(outlineShader)
    }

    private fun updateOutline(client: MinecraftClient) {
        if (client.player == null || !CLIENT_CONFIG.lethalParryShader || System.nanoTime() / 1_000_000 >= outlineUntil) {
            clearLethalOutline(client)
        }
    }

    private fun clearLethalOutline(client: MinecraftClient) {
        val effect = client.gameRenderer.postProcessor
        if (effect?.name == outlineShader.toString()) client.gameRenderer.disablePostProcessor()
        outlineUntil = 0L
    }

    private fun endTick(client: MinecraftClient) {
        val now = System.currentTimeMillis()
        updateOutline(client)

        val player = client.player
        val finisher = player as? FinisherData
        val visuals = finisher?.finisherVisuals
        if (visuals == null) {
            lastFlashTick = -1
        } else {
            val tick = finisher.finisherTick
            if (tick in visuals.flashTicks && lastFlashTick != tick) {
                finisherFlashTimestamp = now
                lastFlashTick = tick
            }
        }
        if (player != null) {
            val parry = player as ParryData
            if (!parry.isParryActive(parry.getCalculatedWindow(Riposte.CONFIG.parryWindowMs)) &&
                (currentParryAnimation == "parry_fist_ready" || currentParryAnimation == "parry_weapon_ready") &&
                (client.options.attackKey.isPressed || client.options.useKey.isPressed)
            ) {
                animationLayer(player)?.setAnimation(null)
                currentParryAnimation = ""
            }
        }
        while (parryKey.wasPressed()) {
            if (CLIENT_CONFIG.parryActivation == RiposteClientConfig.ExecutionMode.KEYBIND) attemptParry(client)
        }
        while (finisherKey.wasPressed()) {
            if (!ClientPlayNetworking.canSend(Riposte.EXECUTE_FINISHER_PACKET)) continue
            val target = findFinisherTarget(client) ?: continue
            val buf = PacketByteBufs.create()
            buf.writeInt(target.id)
            ClientPlayNetworking.send(Riposte.EXECUTE_FINISHER_PACKET, buf)
        }
    }

    private fun findFinisherTarget(client: MinecraftClient): LivingEntity? {
        val player = client.player ?: return null
        val world = client.world ?: return null
        val config = Riposte.CONFIG.addons.finishers
        val state = player as FinisherData
        if (!config.enableFinishers || state.isExecutingFinisher) return null
        return world.getEntitiesByClass(LivingEntity::class.java, player.boundingBox.expand(FinisherEligibility.RANGE)) { target ->
            FinisherEligibility.canTarget(player, target) && when (config.finisherMode) {
                RiposteConfig.FinisherMode.GAUGE_METER -> state.getFinisherGauge(target.id) >= FinisherEligibility.REQUIRED_GAUGE
                RiposteConfig.FinisherMode.PARRY_COUNT -> state.getParryCount(target.id) >= config.finisherParryCountMax
            }
        }.minByOrNull { player.squaredDistanceTo(it) }
    }

    private fun renderFinisherPrompt(context: WorldRenderContext) {
        val client = MinecraftClient.getInstance()
        if (client.options.hudHidden) return
        val target = findFinisherTarget(client) ?: return
        val matrices = context.matrixStack()
        val consumers = context.consumers() ?: return
        val camera = context.camera()
        val delta = context.tickDelta().toDouble()
        val x = MathHelper.lerp(delta, target.lastRenderX, target.x) - camera.pos.x
        val y = MathHelper.lerp(delta, target.lastRenderY, target.y) + target.height * 0.6 - camera.pos.y
        val z = MathHelper.lerp(delta, target.lastRenderZ, target.z) - camera.pos.z

        matrices.push()
        try {
            matrices.translate(x, y, z)
            matrices.multiply(camera.rotation)
            val options = CLIENT_CONFIG.addons.finishers
            val scale = options.contextualButtonPromptSize
            matrices.scale(-scale, -scale, scale)
            val matrix = matrices.peek().positionMatrix
            val consumer = consumers.getBuffer(RenderLayer.getTextSeeThrough(finisherPrompt))
            val light = 15728880
            consumer.vertex(matrix, -16f, -16f, 0f).color(255, 255, 255, 255).texture(0f, 0f).light(light).next()
            consumer.vertex(matrix, -16f, 16f, 0f).color(255, 255, 255, 255).texture(0f, 1f).light(light).next()
            consumer.vertex(matrix, 16f, 16f, 0f).color(255, 255, 255, 255).texture(1f, 1f).light(light).next()
            consumer.vertex(matrix, 16f, -16f, 0f).color(255, 255, 255, 255).texture(1f, 0f).light(light).next()

            val textScale = options.contextualButtonPromptTextScale
            matrices.scale(textScale, textScale, textScale)
            val label = finisherKey.boundKeyLocalizedText.string.uppercase(Locale.ROOT)
            client.textRenderer.draw(label, -client.textRenderer.getWidth(label) / 2f, -4f, 0xFFFFFF, false,
                matrices.peek().positionMatrix, consumers, TextRenderer.TextLayerType.SEE_THROUGH, 0, light)
        } finally {
            matrices.pop()
        }
    }

    private fun renderHud(draw: DrawContext) {
        val client = MinecraftClient.getInstance()
        val data = client.player as? ParryData
        if (data == null || client.options.hudHidden) {
            wasCharging = false
            return
        }

        val width = client.window.scaledWidth
        val height = client.window.scaledHeight
        val now = System.currentTimeMillis()
        val flashTime = now - maxOf(data.successfulParryTimestamp, data.successfulComboTimestamp, finisherFlashTimestamp)
        val duration = CLIENT_CONFIG.screenFlashDurationMs
        if (CLIENT_CONFIG.screenFlash && !lastParryWasFall && flashTime in 0L until duration.toLong()) {
            val alpha = ((1f - flashTime.toFloat() / duration) * 100).toInt()
            val rgb = if (CLIENT_CONFIG.screenFlashType == RiposteClientConfig.FlashType.WHITE) 0xFFFFFF else 0
            RenderSystem.enableBlend()
            try {
                draw.fill(0, 0, width, height, (alpha shl 24) or rgb)
            } finally {
                RenderSystem.disableBlend()
            }
        }

        val elapsed = data.parryCooldownElapsedMs(now)
        val cooldown = data.getCalculatedCooldown(Riposte.CONFIG.parryCooldownMs)
        val icon = CooldownHud.icon(CLIENT_CONFIG, width, height, elapsed, cooldown.toLong())
        if (icon == null) {
            wasCharging = false
            return
        }
        val matrices = draw.matrices
        matrices.push()
        try {
            matrices.translate(icon.x.toFloat(), icon.y.toFloat(), 0f)
            matrices.scale(CLIENT_CONFIG.iconScale, CLIENT_CONFIG.iconScale, 1f)
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
            if (icon.ready) {
                draw.drawTexture(fullIcon, -8, -8, 0f, 0f, 16, 16, 16, 16)
                if (wasCharging && CLIENT_CONFIG.playCooldownSound) {
                    client.soundManager.play(PositionedSoundInstance.master(chargeSound, 0.7f + random.nextFloat() * 0.6f, 1f))
                }
            } else {
                draw.drawTexture(emptyIcon, -8, -8, 0f, 0f, 16, 16, 16, 16)
                val fill = icon.fill
                if (fill > 0) draw.drawTexture(chargingIcon, -8, 8 - fill, 0f, (16 - fill).toFloat(), 16, fill, 16, 16)
            }
            wasCharging = !icon.ready
        } finally {
            matrices.pop()
        }
    }

    private fun attemptParry(client: MinecraftClient): Boolean {
        val player = client.player ?: return false
        if (!player.isAlive || player.isSpectator || (player as FinisherData).isExecutingFinisher ||
            BetterCombatSwing.isActive(client) || !ClientPlayNetworking.canSend(Riposte.PARRY_SYNC_PACKET)
        ) return false

        val data = player as ParryData
        if (!data.canParry(data.getCalculatedCooldown(Riposte.CONFIG.parryCooldownMs))) return false
        data.parryTimestamp = System.currentTimeMillis()
        ClientPlayNetworking.send(Riposte.PARRY_SYNC_PACKET, PacketByteBufs.create())
        lastParryWasFall = false
        playAnimation(player, if (armed(player)) "parry_weapon_ready" else "parry_fist_ready")
        return true
    }

    private fun playAnimation(player: AbstractClientPlayerEntity, clip: String) {
        var name = clip
        var animation = PlayerAnimationRegistry.getAnimation(id(name))
        if (animation == null && name.isNotEmpty() && name.last() in '1'..'3') {
            name = name.dropLast(1)
            animation = PlayerAnimationRegistry.getAnimation(id(name))
        }
        val layer = animationLayer(player) ?: return
        val playback = KeyframeAnimationPlayer(animation ?: return)
        val left = listOf("kick_hit", "weapon", "fall_damage", "finisher", "execute").any(name::contains)
        if (player === MinecraftClient.getInstance().player) {
            currentParryAnimation = name
            renderLeftArm = left
        }
        val firstPerson = CLIENT_CONFIG.firstPersonAnimations
        val showHands = firstPerson && !FPMCompat.isFpmEnabled
        playback.setFirstPersonMode(if (firstPerson) FirstPersonMode.THIRD_PERSON_MODEL else FirstPersonMode.NONE)
        val showArms = showHands && (CLIENT_CONFIG.showParryArms || !name.startsWith("parry_weapon"))
        playback.setFirstPersonConfiguration(FirstPersonConfiguration(showArms, showArms && left, showHands, showHands && left))
        layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(5, Ease.INOUTSINE), playback)
    }

    @Suppress("UNCHECKED_CAST")
    private fun animationLayer(player: AbstractClientPlayerEntity): ModifierLayer<IAnimation>? =
        PlayerAnimationAccess.getPlayerAssociatedData(player).get(animationId) as? ModifierLayer<IAnimation>

    private fun armed(player: AbstractClientPlayerEntity): Boolean {
        val item = player.mainHandStack.item
        return item is SwordItem || item is MiningToolItem || item is TridentItem
    }

    companion object {
        @JvmField var CLIENT_CONFIG = RiposteClientConfig()
        @JvmField var renderLeftArm = false
        @JvmField var lastParryWasFall = false
        @JvmField var currentParryAnimation = ""
        @JvmField var finisherStartTime = 0L
        @JvmField var finisherEndTime = 0L
        @JvmField var originalYaw = 0f
        @JvmField var originalPitch = 0f
        @JvmField var lockedYaw = 0f
        @JvmField var lockedPitch = 0f

        private val animationId = id("animation")
        private val outlineShader = id("shaders/post/lethal_parry.json")
        private val fullIcon = id("textures/gui/cooldown_parry.png")
        private val emptyIcon = id("textures/gui/cooldown_parry_empty.png")
        private val chargingIcon = id("textures/gui/cooldown_parry_charging.png")
        private val finisherPrompt = id("textures/gui/finisher_prompt.png")
        private val chargeSound = SoundEvent.of(id("cooldown_charge_finish"))
        private val weaponParries = listOf("parry_weapon", "parry_weapon1", "parry_weapon2", "parry_weapon3")
        private val fistParries = listOf("parry_fist", "parry_fist1", "parry_fist2")

        private fun id(path: String) = Identifier(Riposte.MOD_ID, path)
    }
}
