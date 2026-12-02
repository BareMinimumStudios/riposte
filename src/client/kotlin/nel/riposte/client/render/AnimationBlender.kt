package nel.riposte.client.render

import java.util.HashMap
import java.util.UUID
import net.minecraft.client.model.ModelPart
import net.minecraft.client.render.entity.model.PlayerEntityModel
import net.minecraft.util.math.MathHelper

object AnimationBlender {
    private val STATES: MutableMap<UUID, PlayerBlendState> = HashMap<UUID, PlayerBlendState>()

    fun get(uuid: UUID): PlayerBlendState {
        return STATES.computeIfAbsent(uuid) { PlayerBlendState() }
    }

    class PlayerBlendState {
        var wasActive: Boolean = false
        var blendStartTime: Long = 0
        val lastFrame: Pose = Pose()
        val blendStart: Pose = Pose()

        fun applyBlend(model: PlayerEntityModel<*>, progress: Float) {
            blendStart.rightArm.blend(model.rightArm, progress)
            blendStart.rightSleeve.blend(model.rightSleeve, progress)
            blendStart.leftArm.blend(model.leftArm, progress)
            blendStart.leftSleeve.blend(model.leftSleeve, progress)
        }
    }

    class Pose {
        val head: PartPose = PartPose()
        val hat: PartPose = PartPose()
        val body: PartPose = PartPose()
        val jacket: PartPose = PartPose()
        val rightArm: PartPose = PartPose()
        val rightSleeve: PartPose = PartPose()
        val leftArm: PartPose = PartPose()
        val leftSleeve: PartPose = PartPose()
        val rightLeg: PartPose = PartPose()
        val rightPants: PartPose = PartPose()
        val leftLeg: PartPose = PartPose()
        val leftPants: PartPose = PartPose()

        fun copyFrom(model: PlayerEntityModel<*>) {
            head.copy(model.head)
            hat.copy(model.hat)
            body.copy(model.body)
            jacket.copy(model.jacket)
            rightArm.copy(model.rightArm)
            rightSleeve.copy(model.rightSleeve)
            leftArm.copy(model.leftArm)
            leftSleeve.copy(model.leftSleeve)
            rightLeg.copy(model.rightLeg)
            rightPants.copy(model.rightPants)
            leftLeg.copy(model.leftLeg)
            leftPants.copy(model.leftPants)
        }

        fun copyFrom(other: Pose) {
            head.copy(other.head)
            hat.copy(other.hat)
            body.copy(other.body)
            jacket.copy(other.jacket)
            rightArm.copy(other.rightArm)
            rightSleeve.copy(other.rightSleeve)
            leftArm.copy(other.leftArm)
            leftSleeve.copy(other.leftSleeve)
            rightLeg.copy(other.rightLeg)
            rightPants.copy(other.rightPants)
            leftLeg.copy(other.leftLeg)
            leftPants.copy(other.leftPants)
        }
    }

    class PartPose {
        var pitch: Float = 0f
        var yaw: Float = 0f
        var roll: Float = 0f
        var x: Float = 0f
        var y: Float = 0f
        var z: Float = 0f

        fun copy(part: ModelPart) {
            this.pitch = part.pitch
            this.yaw = part.yaw
            this.roll = part.roll
            this.x = part.pivotX
            this.y = part.pivotY
            this.z = part.pivotZ
        }

        fun copy(other: PartPose) {
            this.pitch = other.pitch
            this.yaw = other.yaw
            this.roll = other.roll
            this.x = other.x
            this.y = other.y
            this.z = other.z
        }

        fun blend(target: ModelPart, progress: Float) {
            target.pitch = angleLerp(progress, this.pitch, target.pitch)
            target.yaw = angleLerp(progress, this.yaw, target.yaw)
            target.roll = angleLerp(progress, this.roll, target.roll)
            target.pivotX = MathHelper.lerp(progress, this.x, target.pivotX)
            target.pivotY = MathHelper.lerp(progress, this.y, target.pivotY)
            target.pivotZ = MathHelper.lerp(progress, this.z, target.pivotZ)
        }

        // FIXED: Shortest-path angle lerp in radians without modulo wrap-around flip glitches
        private fun angleLerp(delta: Float, start: Float, end: Float): Float {
            var diff = (end - start) % (Math.PI.toFloat() * 2f)
            if (diff < -Math.PI.toFloat()) diff += (Math.PI.toFloat() * 2f)
            if (diff >= Math.PI.toFloat()) diff -= (Math.PI.toFloat() * 2f)
            return start + delta * diff
        }
    }
}