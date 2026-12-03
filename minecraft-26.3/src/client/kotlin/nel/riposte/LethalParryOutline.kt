package nel.riposte

import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier

internal object LethalParryOutline {
    private val effect = Identifier.fromNamespaceAndPath("riposte", "lethal_parry")
    private var deadline: Long? = null

    fun start() {
        val config = RiposteSettings.client
        if (config.lethalParryShader && config.lethalShaderDurationMs > 0) {
            deadline = now() + config.lethalShaderDurationMs
        }
    }

    fun effects(requested: List<Identifier>): List<Identifier> {
        val expires = deadline ?: return requested
        if (Minecraft.getInstance().player == null || !RiposteSettings.client.lethalParryShader || now() >= expires) {
            clear()
            return requested
        }
        return if (effect in requested) requested else requested + effect
    }

    fun clear() {
        deadline = null
    }

    private fun now(): Long = System.nanoTime() / 1_000_000
}
