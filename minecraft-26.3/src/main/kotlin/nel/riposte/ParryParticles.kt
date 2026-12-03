package nel.riposte

import net.minecraft.core.particles.SimpleParticleType
import net.minecraft.resources.Identifier

internal object ParryParticles {
    val heavy: SimpleParticleType = object : SimpleParticleType(false) {}
    val light: SimpleParticleType = object : SimpleParticleType(false) {}
    val entries = mapOf(
        Identifier.fromNamespaceAndPath("riposte", "parry_trail") to heavy,
        Identifier.fromNamespaceAndPath("riposte", "parry_trail_light") to light,
    )
}
