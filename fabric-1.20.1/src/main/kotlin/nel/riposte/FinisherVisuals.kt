package nel.riposte

import net.minecraft.network.PacketByteBuf

class FinisherVisuals(val animation: String, val camera: FinisherCameraTrack, val flashTicks: Set<Int>) {
    fun write(buf: PacketByteBuf) {
        buf.writeString(animation)
        buf.writeVarInt(camera.duration)
        buf.writeBoolean(camera.trackHead)
        buf.writeVarInt(camera.cues.size)
        for (cue in camera.cues) {
            buf.writeVarInt(cue.tick)
            buf.writeString(cue.action)
            buf.writeFloat(cue.amount)
            buf.writeFloat(cue.x)
            buf.writeFloat(cue.y)
            buf.writeFloat(cue.z)
        }
        buf.writeVarInt(flashTicks.size)
        flashTicks.forEach(buf::writeVarInt)
    }

    companion object {
        @JvmStatic
        fun from(definition: FinisherDefinition): FinisherVisuals = FinisherVisuals(
            requireNotNull(definition.animation_id),
            FinisherCameraTrack.from(definition),
            definition.timeline.orEmpty().asSequence()
                .filter { it.action == "flash" && it.tick in 0 until definition.total_duration_ticks }
                .map { it.tick }.distinct().take(FinisherCameraTrack.MAX_CUES).toSet()
        )

        @JvmStatic
        fun read(buf: PacketByteBuf): FinisherVisuals {
            val animation = buf.readString()
            val duration = buf.readVarInt()
            val trackHead = buf.readBoolean()
            val cues = List(readCount(buf)) {
                FinisherCameraCue(buf.readVarInt(), buf.readString(32), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat())
            }
            val flashes = List(readCount(buf)) { buf.readVarInt() }.toSet()
            return FinisherVisuals(animation, FinisherCameraTrack(duration, trackHead, cues), flashes)
        }

        private fun readCount(buf: PacketByteBuf): Int = buf.readVarInt().also {
            require(it in 0..FinisherCameraTrack.MAX_CUES) { "Invalid finisher cue count: $it" }
        }
    }
}
