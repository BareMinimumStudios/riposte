package nel.riposte.client.compat

import net.fabricmc.loader.api.FabricLoader
import java.lang.reflect.Field

object FPMCompat {
    private var enabledField: Field? = null
    private var initialized = false

    @get:JvmStatic
    val isFpmEnabled: Boolean
        get() {
            if (!FabricLoader.getInstance().isModLoaded("firstperson")) return false
            if (!initialized) {
                try {
                    val coreClass = Class.forName("dev.tr7zw.firstperson.FirstPersonModelCore")
                    enabledField = coreClass.getField("enabled")
                } catch (t: Throwable) {
                }
                initialized = true
            }

            if (enabledField != null) {
                try {
                    return enabledField!!.getBoolean(null)
                } catch (t: Throwable) {
                    return true
                }
            }
            return true
        }
}