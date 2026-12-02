package nel.riposte.client.compat

import nel.riposte.Riposte
import nel.riposte.client.RiposteClient
import nel.riposte.client.config.RiposteClientConfig
import net.minecraft.client.network.AbstractClientPlayerEntity

object EMFCompat {
    @JvmStatic
    fun init() {
        try {
            val emfApiClass = java.lang.Class.forName("traben.entity_model_features.EMFAnimationApi")
            val registerMethod =
                emfApiClass.getMethod("registerPauseCondition", java.util.function.Function::class.java)

            val pauseCondition: java.util.function.Function<kotlin.Any?, kotlin.Boolean?> =
                java.util.function.Function { entityObj: kotlin.Any? ->
                    val mode = RiposteClient.CLIENT_CONFIG.addons.experimental.animationMasking
                    if (mode === RiposteClientConfig.AnimationMaskingMode.OFF) return@Function false

                    if (entityObj is AbstractClientPlayerEntity) {
                        val anim =
                            dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess.getPlayerAssociatedData(entityObj)
                                .get(net.minecraft.util.Identifier.of(Riposte.MOD_ID, "animation"))

                        if (anim != null && anim.isActive()) {
                            if (mode === RiposteClientConfig.AnimationMaskingMode.FULL) {
                                return@Function true
                            }
                            val animName: kotlin.String? = RiposteClient.currentParryAnimation
                            if (animName != null && (animName.contains("finisher") || animName.contains("execute") || animName.contains(
                                    "kick"
                                ))
                            ) {
                                return@Function true
                            }
                        }
                    }
                    false
                }

            registerMethod.invoke(null, pauseCondition)
            Riposte.LOGGER.info("Successfully registered Configurable EMF Animation Pause Condition for Riposte.")
        } catch (e: kotlin.Throwable) {
            Riposte.LOGGER.debug("EMF Animation API not found or unsupported version. Skipping compat.")
        }
    }
}