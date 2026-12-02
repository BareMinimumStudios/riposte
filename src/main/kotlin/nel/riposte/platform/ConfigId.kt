package nel.riposte.platform

import nel.riposte.Riposte
import net.minecraft.util.Identifier

internal fun configId(path: String) = Identifier.of(Riposte.MOD_ID, path)
