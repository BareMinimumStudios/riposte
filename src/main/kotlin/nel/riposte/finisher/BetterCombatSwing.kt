package nel.riposte

/** Better Combat owns client wind-up and recovery, which vanilla item-use checks cannot see. */
object BetterCombatSwing {
    private val swingCheck by lazy {
        try {
            Class.forName("net.bettercombat.api.MinecraftClient_BetterCombat", false, javaClass.classLoader)
                .getMethod("isWeaponSwingInProgress")
        } catch (_: ClassNotFoundException) {
            null
        } catch (_: NoSuchMethodException) {
            null
        }
    }

    fun isActive(client: Any): Boolean {
        val check = swingCheck ?: return false
        return check.declaringClass.isInstance(client) && check.invoke(client) == true
    }
}
