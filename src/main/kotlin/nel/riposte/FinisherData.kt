package nel.riposte

interface FinisherData {
    val isExecutingFinisher: Boolean
    val finisherTargetId: Int
    val finisherTick: Int
    var activeFinisherId: String?

    val finisherCameraTrack: FinisherCameraTrack?

    fun startFinisher(targetId: Int, finisherId: String?, cameraTrack: FinisherCameraTrack? = null)
    fun cancelFinisher()

    var postFinisherInvuln: Int

    fun getFinisherGauge(targetId: Int): Float
    fun addFinisherGauge(targetId: Int, amount: Float)
    fun consumeFinisherGauge(targetId: Int, amount: Float)
    fun setFinisherGauge(targetId: Int, amount: Float)

    fun getParryCount(targetId: Int): Int
    fun addParryCount(targetId: Int)
    fun setParryCount(targetId: Int, amount: Int)
    fun clearParryCount(targetId: Int)

    fun getGaugeReadyTimestamp(targetId: Int): Long
    fun setGaugeReadyTimestamp(targetId: Int, time: Long)

    fun getParryReadyTimestamp(targetId: Int): Long
    fun setParryReadyTimestamp(targetId: Int, time: Long)

    fun markProjectileDeflected(projectileId: Int)
    fun isProjectileDeflected(projectileId: Int): Boolean
}