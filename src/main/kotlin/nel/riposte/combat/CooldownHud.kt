package nel.riposte

import nel.riposte.client.config.RiposteClientConfig
import nel.riposte.client.config.RiposteClientConfig.AnchorPoint

object CooldownHud {
    data class Icon(val x: Int, val y: Int, val fill: Int, val ready: Boolean)

    fun icon(config: RiposteClientConfig, width: Int, height: Int, elapsed: Long, cooldown: Long): Icon? {
        if (!config.showCooldownHud) return null
        if (config.iconMode == RiposteClientConfig.IconMode.DYNAMIC && elapsed - cooldown > 1000L) return null
        val x = when (config.iconAnchor) {
            AnchorPoint.TOP_LEFT, AnchorPoint.CENTER_LEFT, AnchorPoint.BOTTOM_LEFT -> 0
            AnchorPoint.TOP_CENTER, AnchorPoint.CENTER, AnchorPoint.BOTTOM_CENTER -> width / 2
            AnchorPoint.TOP_RIGHT, AnchorPoint.CENTER_RIGHT, AnchorPoint.BOTTOM_RIGHT -> width
        }
        val y = when (config.iconAnchor) {
            AnchorPoint.TOP_LEFT, AnchorPoint.TOP_CENTER, AnchorPoint.TOP_RIGHT -> 0
            AnchorPoint.CENTER_LEFT, AnchorPoint.CENTER, AnchorPoint.CENTER_RIGHT -> height / 2
            AnchorPoint.BOTTOM_LEFT, AnchorPoint.BOTTOM_CENTER, AnchorPoint.BOTTOM_RIGHT -> height
        }
        val progress = if (cooldown <= 0) 1f else (elapsed.toFloat() / cooldown).coerceIn(0f, 1f)
        return Icon(x + config.xOffset, y + config.yOffset, Math.round(16 * progress), progress >= 1f)
    }
}
