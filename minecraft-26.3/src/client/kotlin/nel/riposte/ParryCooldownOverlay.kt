package nel.riposte

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvent

internal object ParryCooldownOverlay {
    private val full = texture("cooldown_parry")
    private val empty = texture("cooldown_parry_empty")
    private val charging = texture("cooldown_parry_charging")
    private val readySound = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("riposte", "cooldown_charge_finish"))
    private var wasCharging = false
    private var startedAt: Long? = null
    private var duration = 0L

    fun update(packet: ParryCooldown) {
        startedAt = now() - packet.elapsed
        duration = packet.duration
    }

    fun isReady(): Boolean = startedAt?.let { now() - it >= duration } ?: true

    fun reset() {
        wasCharging = false
        startedAt = null
        duration = 0
    }

    fun render(graphics: GuiGraphicsExtractor) {
        val client = Minecraft.getInstance()
        val player = client.player
        if (player == null || client.gui.hud.isHidden) {
            wasCharging = false
            return
        }
        val config = RiposteSettings.client
        val elapsed = startedAt?.let { now() - it } ?: Long.MAX_VALUE
        val icon = CooldownHud.icon(config, graphics.guiWidth(), graphics.guiHeight(), elapsed, duration)
        if (icon == null) {
            wasCharging = false
            return
        }
        if (icon.ready && wasCharging && config.playCooldownSound) {
            client.soundManager.play(SimpleSoundInstance.forUI(readySound, 1f, 0.7f + player.random.nextFloat() * 0.6f))
        }
        wasCharging = !icon.ready
        val pose = graphics.pose()
        pose.pushMatrix()
        try {
            pose.translate(icon.x.toFloat(), icon.y.toFloat()).scale(config.iconScale)
            graphics.blit(RenderPipelines.GUI_TEXTURED, if (icon.ready) full else empty, -8, -8, 0f, 0f, 16, 16, 16, 16)
            if (!icon.ready && icon.fill > 0) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, charging, -8, 8 - icon.fill, 0f, (16 - icon.fill).toFloat(),
                    16, icon.fill, 16, 16)
            }
        } finally {
            pose.popMatrix()
        }
    }

    private fun texture(name: String) = Identifier.fromNamespaceAndPath("riposte", "textures/gui/$name.png")
    private fun now(): Long = System.nanoTime() / 1_000_000
}
