package nel.riposte

class FinisherDefinition {
    @JvmField var id: String? = null
    @JvmField var animation_id: String? = null
    @JvmField var target_size: String? = null
    @JvmField var requires_grounded = false
    @JvmField var weapon_requirement: String? = null
    @JvmField var total_duration_ticks = 0
    @JvmField var disable_head_tracking = false
    @JvmField var timeline: List<TimelineEvent>? = null

    class TimelineEvent {
        @JvmField var tick = 0
        @JvmField var action: String? = null
        @JvmField var value: String? = null
        @JvmField var values: List<String>? = null
        @JvmField var amount = 0f
        @JvmField var x_offset = 0f
        @JvmField var y_offset = 0f
        @JvmField var z_offset = 0f
        @JvmField var count = 0
    }
}
