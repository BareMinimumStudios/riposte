package nel.riposte

import java.util.ArrayDeque
import kotlin.math.ceil
import kotlin.math.max
import net.minecraft.client.particle.*
import net.minecraft.client.Camera
import net.minecraft.client.renderer.state.level.QuadParticleRenderState
import net.minecraft.client.renderer.texture.TextureAtlasSprite
import net.minecraft.util.ARGB
import org.joml.Quaternionf
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.particles.SimpleParticleType
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3

class ParryTrailParticle protected constructor(
    world: ClientLevel,
    x: Double,
    y: Double,
    z: Double,
    vx: Double,
    vy: Double,
    vz: Double,
    private val isHeavy: Boolean,
    sprite: TextureAtlasSprite,
) : SingleQuadParticle(world, x, y, z, vx, vy, vz, sprite) {
    private val trailHistory = ArrayDeque<Vec3>()
    private val maxTrailLength = 40
    private val baseSize = 0.035f
    private val dotSpacing = 0.22

    init {
        this.xd = vx
        this.yd = vy
        this.zd = vz

        this.lifetime = 25 + this.random.nextInt(10)
        this.hasPhysics = true
        this.trailHistory.add(Vec3(x, y, z))
    }

    override fun tick() {
        val oldVx = this.xd
        val oldVy = this.yd
        val oldVz = this.zd

        this.yd -= 0.025
        this.xd *= 0.95
        this.zd *= 0.95
        this.yd *= 0.95

        super.move(this.xd, this.yd, this.zd)

        if (this.xd == 0.0 && oldVx != 0.0) this.xd = -oldVx * 0.8
        if (this.onGround || (this.yd == 0.0 && oldVy != 0.0)) this.yd = -oldVy * 0.8
        if (this.zd == 0.0 && oldVz != 0.0) this.zd = -oldVz * 0.8

        this.trailHistory.addFirst(Vec3(this.x, this.y, this.z))
        if (this.trailHistory.size > maxTrailLength) {
            this.trailHistory.removeLast()
        }

        if (this.age++ >= this.lifetime) {
            this.remove()
        }
    }

    override fun extract(state: QuadParticleRenderState, camera: Camera, tickDelta: Float) {
        if (this.trailHistory.isEmpty()) return

        val camPos = camera.position()
        val minU = this.sprite.u0
        val maxU = this.sprite.u1
        val minV = this.sprite.v0
        val maxV = this.sprite.v1
        val light = 15728880

        val quaternion = Quaternionf(camera.rotation())

        val lifeRatio = this.age.toFloat() / this.lifetime
        var ageFade = if (lifeRatio > 0.5f) (1.0f - lifeRatio) * 2.0f else 1.0f
        if (ageFade < 0) ageFade = 0f

        val count = this.trailHistory.size
        val segments = max(1, count - 1)

        val history = trailHistory.iterator()
        var current = history.next()
        for (i in 0..<segments) {
            val next = if (history.hasNext()) history.next() else current
            val dist = current.distanceTo(next)
            val steps = if (dist > 0) max(1, ceil(dist / dotSpacing).toInt()) else 1

            for (step in 0..<steps) {
                val stepFraction = step.toFloat() / steps

                val ix = Mth.lerp(stepFraction.toDouble(), current.x, next.x)
                val iy = Mth.lerp(stepFraction.toDouble(), current.y, next.y)
                val iz = Mth.lerp(stepFraction.toDouble(), current.z, next.z)

                val baseProgress = i.toFloat() / segments
                val nextProgress = (i + 1).toFloat() / segments
                val progress = Mth.lerp(stepFraction, baseProgress, nextProgress)

                val currentSize = this.baseSize * (1.0f - (progress * 0.6f))

                val r: Float
                val g: Float
                val b: Float
                if (this.isHeavy) {
                    if (progress < 0.1f) {
                        r = 1.0f
                        g = 1.0f
                        b = 1.0f
                    } else if (progress < 0.3f) {
                        val p = (progress - 0.1f) / 0.2f
                        r = Mth.lerp(p, 1.0f, 0.4f)
                        g = Mth.lerp(p, 1.0f, 0.9f)
                        b = 1.0f
                    } else {
                        val p = (progress - 0.3f) / 0.7f
                        r = Mth.lerp(p, 0.4f, 0.1f)
                        g = Mth.lerp(p, 0.9f, 0.5f)
                        b = Mth.lerp(p, 1.0f, 0.8f)
                    }
                } else {
                    if (progress < 0.1f) {
                        r = 1.0f
                        g = 1.0f
                        b = 1.0f
                    } else if (progress < 0.3f) {
                        val p = (progress - 0.1f) / 0.2f
                        r = 1.0f
                        g = Mth.lerp(p, 1.0f, 0.7f)
                        b = Mth.lerp(p, 1.0f, 0.1f)
                    } else {
                        val p = (progress - 0.3f) / 0.7f
                        r = Mth.lerp(p, 1.0f, 0.8f)
                        g = Mth.lerp(p, 0.7f, 0.2f)
                        b = Mth.lerp(p, 0.1f, 0.0f)
                    }
                }

                val alpha = ageFade * (1.0f - progress)
                if (alpha <= 0.01f) continue

                state.add(layer, (ix - camPos.x).toFloat(), (iy - camPos.y).toFloat(), (iz - camPos.z).toFloat(),
                    quaternion.x, quaternion.y, quaternion.z, quaternion.w, currentSize,
                    minU, maxU, minV, maxV, ARGB.colorFromFloat(alpha, r, g, b), light)
            }
            current = next
        }
    }

    override fun getLayer(): Layer = Layer.TRANSLUCENT

    companion object {
        fun provider(sprites: SpriteSet, heavy: Boolean): ParticleProvider<SimpleParticleType> =
            ParticleProvider { _, world, x, y, z, vx, vy, vz, random ->
                ParryTrailParticle(world, x, y, z, vx, vy, vz, heavy, sprites.get(random))
            }
    }
}
