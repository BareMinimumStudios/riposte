package nel.riposte.platform

import nel.riposte.Riposte
import net.minecraft.util.Identifier

fun configId(path: String) = Identifier.of(Riposte.MOD_ID, path)
