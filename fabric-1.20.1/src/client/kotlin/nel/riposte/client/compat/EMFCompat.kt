package nel.riposte.client.compat

import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess
import nel.riposte.Riposte
import nel.riposte.client.RiposteClient
import nel.riposte.client.config.RiposteClientConfig.AnimationMaskingMode
import net.minecraft.client.network.AbstractClientPlayerEntity
import net.minecraft.util.Identifier
import java.util.function.Function

object EMFCompat {
    @JvmStatic
    fun init() {
        try {
            val api = Class.forName("traben.entity_model_features.EMFAnimationApi")
            val register = api.getMethod("registerPauseCondition", Function::class.java)
            register.invoke(null, Function<Any?, Boolean> { shouldPause(it) })
        } catch (error: ReflectiveOperationException) {
            Riposte.LOGGER.debug("EMF animation masking is unavailable", error)
        } catch (error: LinkageError) {
            Riposte.LOGGER.debug("EMF animation masking is unavailable", error)
        }
    }

    private fun shouldPause(entity: Any?): Boolean {
        val mode = RiposteClient.CLIENT_CONFIG.addons.experimental.animationMasking
        if (mode == AnimationMaskingMode.OFF || entity !is AbstractClientPlayerEntity) return false
        val animation = PlayerAnimationAccess.getPlayerAssociatedData(entity)
            .get(Identifier(Riposte.MOD_ID, "animation"))
        if (animation?.isActive != true) return false
        if (mode == AnimationMaskingMode.FULL) return true
        val name = RiposteClient.currentParryAnimation.orEmpty()
        return name.contains("finisher") || name.contains("execute") || name.contains("kick")
    }
}
