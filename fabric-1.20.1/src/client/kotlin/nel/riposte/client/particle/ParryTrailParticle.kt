package nel.riposte.client.particle

import java.util.LinkedList
import kotlin.math.ceil
import kotlin.math.max
import net.minecraft.client.particle.*
import net.minecraft.client.render.Camera
import net.minecraft.client.render.VertexConsumer
import net.minecraft.client.world.ClientWorld
import net.minecraft.particle.DefaultParticleType
import net.minecraft.util.math.MathHelper
import net.minecraft.util.math.Vec3d
import org.joml.Vector3f

class ParryTrailParticle protected constructor(
    world: ClientWorld?,
    x: Double,
    y: Double,
    z: Double,
    vx: Double,
    vy: Double,
    vz: Double,
    isHeavy: Boolean
) : SpriteBillboardParticle(world, x, y, z, vx, vy, vz) {
    private val trailHistory = LinkedList<Vec3d>()
    private val maxTrailLength = 40
    private val baseSize = 0.035f
    private val dotSpacing = 0.22
    private val isHeavy: Boolean

    init {
        this.velocityX = vx
        this.velocityY = vy
        this.velocityZ = vz
        this.isHeavy = isHeavy

        this.maxAge = 25 + this.random.nextInt(10)
        this.collidesWithWorld = true
        this.trailHistory.add(Vec3d(x, y, z))
    }

    override fun tick() {
        val oldVx = this.velocityX
        val oldVy = this.velocityY
        val oldVz = this.velocityZ

        this.velocityY -= 0.025
        this.velocityX *= 0.95
        this.velocityZ *= 0.95
        this.velocityY *= 0.95

        super.move(this.velocityX, this.velocityY, this.velocityZ)

        if (this.velocityX == 0.0 && oldVx != 0.0) this.velocityX = -oldVx * 0.8
        if (this.onGround || (this.velocityY == 0.0 && oldVy != 0.0)) this.velocityY = -oldVy * 0.8
        if (this.velocityZ == 0.0 && oldVz != 0.0) this.velocityZ = -oldVz * 0.8

        this.trailHistory.addFirst(Vec3d(this.x, this.y, this.z))
        if (this.trailHistory.size > maxTrailLength) {
            this.trailHistory.removeLast()
        }

        if (this.age++ >= this.maxAge) {
            this.markDead()
        }
    }

    override fun buildGeometry(vertexConsumer: VertexConsumer, camera: Camera, tickDelta: Float) {
        if (this.trailHistory.isEmpty() || this.sprite == null) return

        val camPos = camera.getPos()
        val minU = this.sprite.getMinU()
        val maxU = this.sprite.getMaxU()
        val minV = this.sprite.getMinV()
        val maxV = this.sprite.getMaxV()
        val light = 15728880

        val quaternion = camera.getRotation()
        val corner = Vector3f()

        val lifeRatio = this.age.toFloat() / this.maxAge
        var ageFade = if (lifeRatio > 0.5f) (1.0f - lifeRatio) * 2.0f else 1.0f
        if (ageFade < 0) ageFade = 0f

        val count = this.trailHistory.size
        val segments = max(1, count - 1)

        for (i in 0..<segments) {
            val current = this.trailHistory.get(i)
            val next = if (i + 1 < count) this.trailHistory.get(i + 1) else current

            val dist = current.distanceTo(next)
            val steps = if (dist > 0) max(1, ceil(dist / dotSpacing).toInt()) else 1

            for (step in 0..<steps) {
                val stepFraction = step.toFloat() / steps

                val ix = MathHelper.lerp(stepFraction.toDouble(), current.x, next.x)
                val iy = MathHelper.lerp(stepFraction.toDouble(), current.y, next.y)
                val iz = MathHelper.lerp(stepFraction.toDouble(), current.z, next.z)

                val baseProgress = i.toFloat() / segments
                val nextProgress = (i + 1).toFloat() / segments
                val progress = MathHelper.lerp(stepFraction, baseProgress, nextProgress)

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
                        r = MathHelper.lerp(p, 1.0f, 0.4f)
                        g = MathHelper.lerp(p, 1.0f, 0.9f)
                        b = 1.0f
                    } else {
                        val p = (progress - 0.3f) / 0.7f
                        r = MathHelper.lerp(p, 0.4f, 0.1f)
                        g = MathHelper.lerp(p, 0.9f, 0.5f)
                        b = MathHelper.lerp(p, 1.0f, 0.8f)
                    }
                } else {
                    if (progress < 0.1f) {
                        r = 1.0f
                        g = 1.0f
                        b = 1.0f
                    } else if (progress < 0.3f) {
                        val p = (progress - 0.1f) / 0.2f
                        r = 1.0f
                        g = MathHelper.lerp(p, 1.0f, 0.7f)
                        b = MathHelper.lerp(p, 1.0f, 0.1f)
                    } else {
                        val p = (progress - 0.3f) / 0.7f
                        r = MathHelper.lerp(p, 1.0f, 0.8f)
                        g = MathHelper.lerp(p, 0.7f, 0.2f)
                        b = MathHelper.lerp(p, 0.1f, 0.0f)
                    }
                }

                val alpha = ageFade * (1.0f - progress)
                if (alpha <= 0.01f) continue

                val cx = (ix - camPos.x).toFloat()
                val cy = (iy - camPos.y).toFloat()
                val cz = (iz - camPos.z).toFloat()

                for (vertex in 0..7) {
                    val index = if (vertex < 4) vertex else 7 - vertex
                    val left = index < 2
                    val bottom = index == 0 || index == 3
                    corner.set(if (left) -1f else 1f, if (bottom) -1f else 1f, 0f)
                        .rotate(quaternion).mul(currentSize).add(cx, cy, cz)
                    vertexConsumer.vertex(corner.x.toDouble(), corner.y.toDouble(), corner.z.toDouble())
                        .texture(if (left) maxU else minU, if (bottom) maxV else minV)
                        .color(r, g, b, alpha).light(light).next()
                }
            }
        }
    }

    override fun getType(): ParticleTextureSheet {
        return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT
    }

    class HeavyFactory(private val spriteProvider: SpriteProvider?) : ParticleFactory<DefaultParticleType?> {
        override fun createParticle(
            parameters: DefaultParticleType?,
            world: ClientWorld?,
            x: Double,
            y: Double,
            z: Double,
            vx: Double,
            vy: Double,
            vz: Double
        ): Particle? {
            val particle = ParryTrailParticle(world, x, y, z, vx, vy, vz, true)
            particle.setSprite(this.spriteProvider)
            return particle
        }
    }

    class LightFactory(private val spriteProvider: SpriteProvider?) : ParticleFactory<DefaultParticleType?> {
        override fun createParticle(
            parameters: DefaultParticleType?,
            world: ClientWorld?,
            x: Double,
            y: Double,
            z: Double,
            vx: Double,
            vy: Double,
            vz: Double
        ): Particle? {
            val particle = ParryTrailParticle(world, x, y, z, vx, vy, vz, false)
            particle.setSprite(this.spriteProvider)
            return particle
        }
    }
}