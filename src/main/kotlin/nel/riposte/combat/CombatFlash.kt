package nel.riposte

import nel.riposte.client.config.RiposteClientConfig

object CombatFlash {
    fun color(elapsed: Long, config: RiposteClientConfig): Int? {
        val duration = config.screenFlashDurationMs
        if (!config.screenFlash || elapsed !in 0L until duration.toLong()) return null

        val alpha = ((1f - elapsed.toFloat() / duration) * 100).toInt()
        val rgb = if (config.screenFlashType == RiposteClientConfig.FlashType.WHITE) 0xFFFFFF else 0
        return (alpha shl 24) or rgb
    }
}
