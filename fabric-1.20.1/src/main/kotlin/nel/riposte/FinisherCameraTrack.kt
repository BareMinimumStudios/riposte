package nel.riposte


data class FinisherCameraCue(
    val tick: Int,
    val action: String,
    val amount: Float,
    val x: Float,
    val y: Float,
    val z: Float,
)

data class FinisherCameraOffset(
    val pitch: Float,
    val yaw: Float,
    val x: Float,
    val y: Float,
    val z: Float,
)

/** Samples the finisher timeline against animation time, independent of the render frame rate. */
class FinisherCameraTrack(
    val duration: Int,
    val trackHead: Boolean,
    val cues: List<FinisherCameraCue>,
) {
    companion object {
        const val MAX_CUES = 256

        fun from(definition: FinisherDefinition): FinisherCameraTrack {
            val cues = definition.timeline.orEmpty().asSequence()
                .filter { it.action in actions && it.tick in 0 until definition.total_duration_ticks }
                .map { FinisherCameraCue(it.tick, requireNotNull(it.action), it.amount, it.x_offset, it.y_offset, it.z_offset) }
                .sortedBy { it.tick }.take(MAX_CUES).toList()
            return FinisherCameraTrack(definition.total_duration_ticks, !definition.disable_head_tracking, cues)
        }

        private val actions = setOf("camera_recoil", "camera_shake", "camera_pitch", "camera_yaw", "camera_move")
    }
}
