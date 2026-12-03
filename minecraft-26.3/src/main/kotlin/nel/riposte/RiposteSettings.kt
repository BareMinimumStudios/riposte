package nel.riposte

import me.fzzyhmstrs.fzzy_config.api.ConfigApiJava
import me.fzzyhmstrs.fzzy_config.api.RegisterType
import nel.riposte.client.config.RiposteClientConfig
import nel.riposte.config.RiposteConfig

object RiposteSettings {
    var main = RiposteConfig()
        private set
    var client = RiposteClientConfig()
        private set

    fun registerCommon() {
        main = ConfigApiJava.registerAndLoadConfig(::RiposteConfig)
    }

    fun registerClient() {
        client = ConfigApiJava.registerAndLoadConfig(::RiposteClientConfig, RegisterType.CLIENT)
    }
}
