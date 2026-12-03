package nel.riposte.platform

import net.minecraft.resources.Identifier

internal fun configId(path: String): Identifier = Identifier.fromNamespaceAndPath("riposte", path)
