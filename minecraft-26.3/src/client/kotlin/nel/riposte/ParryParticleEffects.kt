package nel.riposte

import net.minecraft.client.Minecraft
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.core.particles.ParticleTypes

internal object ParryParticleEffects {
    fun show(player: AbstractClientPlayer, clip: String, heavy: Boolean) {
        val level = Minecraft.getInstance().level ?: return
        val settings = RiposteSettings.client.particles
        val fall = clip == ParryAnimations.FALL
        val weapon = clip.startsWith("parry_weapon")
        val x = player.x
        val y = if (fall) player.y else player.eyeY
        val z = player.z
        if (fall) {
            if (!settings.parryFallParticle) return
            repeat(36) { index ->
                val angle = index * (Math.PI * 2 / 36.0)
                val dx = kotlin.math.cos(angle)
                val dz = kotlin.math.sin(angle)
                level.addParticle(ParticleTypes.CLOUD, x + dx * 1.5, y + 0.2, z + dz * 1.5, dx * 0.2, 0.1, dz * 0.2)
                level.addParticle(ParticleTypes.POOF, x + dx * 1.5, y + 0.2, z + dz * 1.5, dx * 0.2, 0.1, dz * 0.2)
            }
            return
        }
        val random = level.random
        if (settings.particleNormal) repeat(settings.normalParticleCount.coerceIn(0, 256)) {
            val velocity = settings.normalParticleVelocity
            level.addParticle(ParticleTypes.FIREWORK, x, y, z,
                random.nextGaussian() * velocity, random.nextGaussian() * velocity, random.nextGaussian() * velocity)
        }
        if (weapon && settings.particleHeavy) {
            val trail = if (heavy) ParryParticles.heavy else ParryParticles.light
            repeat(settings.heavyParticleCount.coerceIn(0, 256)) {
                val velocity = settings.heavyParticleVelocity
                level.addParticle(trail, x, y, z, (random.nextDouble() - 0.5) * velocity,
                    (random.nextDouble() - 0.5) * velocity, (random.nextDouble() - 0.5) * velocity)
            }
        }
    }
}
