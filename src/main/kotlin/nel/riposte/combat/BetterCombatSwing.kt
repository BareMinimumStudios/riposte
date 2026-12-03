package nel.riposte

/** Better Combat owns client wind-up and recovery, which vanilla item-use checks cannot see. */
object BetterCombatSwing {
    private val api by lazy {
        try {
            Class.forName("net.bettercombat.api.MinecraftClient_BetterCombat", false, javaClass.classLoader)
        } catch (_: ClassNotFoundException) {
            null
        }
    }
    private val swingCheck by lazy { findMethod("isWeaponSwingInProgress") }
    private val windUpCheck by lazy { findMethod("getUpswingTicks") }

    fun isActive(client: Any): Boolean {
        if (api?.isInstance(client) != true) return false
        return ((windUpCheck?.invoke(client) as? Number)?.toInt() ?: 0) > 0 || swingCheck?.invoke(client) == true
    }

    private fun findMethod(name: String) = try {
        api?.getMethod(name)
    } catch (_: NoSuchMethodException) {
        null
    }
}
