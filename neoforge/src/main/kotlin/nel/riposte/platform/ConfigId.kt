package nel.riposte.platform

import nel.riposte.neoforge.NeoForgeRiposte
import net.minecraft.resources.ResourceLocation

internal fun configId(path: String) = ResourceLocation.fromNamespaceAndPath(NeoForgeRiposte.ID, path)
