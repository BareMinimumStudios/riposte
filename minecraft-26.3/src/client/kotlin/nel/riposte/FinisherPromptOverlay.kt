package nel.riposte

import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.LivingEntity
import kotlin.math.roundToInt

internal object FinisherPromptOverlay {
    private val texture = Identifier.fromNamespaceAndPath("riposte", "textures/gui/finisher_prompt.png")
    var targetId = -1

    fun render(graphics: GuiGraphicsExtractor, partialTick: Float, key: KeyMapping) {
        val client = Minecraft.getInstance()
        if (targetId < 0 || client.player == null || client.gui.hud.isHidden) return
        val target = client.level?.getEntity(targetId) as? LivingEntity ?: return
        if (!target.isAlive) return
        val anchor = target.getPosition(partialTick).add(0.0, target.bbHeight * 0.55, 0.0)
        val screen = client.gameRenderer.projectPointToScreen(anchor)
        if (screen.x !in -1.0..1.0 || screen.y !in -1.0..1.0 || screen.z !in 0.0..1.0) return

        val config = RiposteSettings.client.addons.finishers
        val scale = (config.contextualButtonPromptSize / 0.025f).coerceIn(0.1f, 4f)
        val pose = graphics.pose()
        pose.pushMatrix()
        try {
            pose.translate(((1 + screen.x) * graphics.guiWidth() / 2).roundToInt().toFloat(),
                ((1 - screen.y) * graphics.guiHeight() / 2).roundToInt().toFloat()).scale(scale)
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, -16, -16, 0f, 0f, 32, 32, 32, 32)
            pose.scale(config.contextualButtonPromptTextScale.coerceIn(0.1f, 4f))
            graphics.centeredText(client.font, key.translatedKeyMessage, 0, -4, -1)
        } finally {
            pose.popMatrix()
        }
    }
}
