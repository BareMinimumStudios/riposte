package nel.riposte

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.ItemTags
import net.minecraft.world.item.Items

internal data class CombatAnimation(val entityId: Int, val clip: String, val cameraTrack: FinisherCameraTrack? = null, val targetId: Int = -1, val heavy: Boolean = false) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<CombatAnimation> = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<CombatAnimation>(Identifier.fromNamespaceAndPath("riposte", "combat_animation"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CombatAnimation> = StreamCodec.of(
            { buffer, packet ->
                buffer.writeVarInt(packet.entityId)
                buffer.writeUtf(packet.clip, 64)
                buffer.writeVarInt(packet.targetId)
                buffer.writeBoolean(packet.heavy)
                val track = packet.cameraTrack
                buffer.writeBoolean(track != null)
                if (track != null) {
                    buffer.writeVarInt(track.duration)
                    buffer.writeBoolean(track.trackHead)
                    buffer.writeVarInt(track.cues.size)
                    for (cue in track.cues) {
                        buffer.writeVarInt(cue.tick)
                        buffer.writeUtf(cue.action, 32)
                        buffer.writeFloat(cue.amount)
                        buffer.writeFloat(cue.x)
                        buffer.writeFloat(cue.y)
                        buffer.writeFloat(cue.z)
                    }
                }
            },
            { buffer ->
                val entityId = buffer.readVarInt()
                val key = buffer.readUtf(64)
                val targetId = buffer.readVarInt()
                val heavy = buffer.readBoolean()
                val track = if (buffer.readBoolean()) {
                    val duration = buffer.readVarInt()
                    val trackHead = buffer.readBoolean()
                    val count = buffer.readVarInt()
                    require(duration > 0 && count in 0..FinisherCameraTrack.MAX_CUES)
                    val cues = List(count) {
                        FinisherCameraCue(buffer.readVarInt(), buffer.readUtf(32), buffer.readFloat(),
                            buffer.readFloat(), buffer.readFloat(), buffer.readFloat())
                    }
                    FinisherCameraTrack(duration, trackHead, cues)
                } else null
                CombatAnimation(entityId, key, track, targetId, heavy)
            },
        )
    }
}

private val weaponTags = listOf(ItemTags.SWORDS, ItemTags.AXES, ItemTags.PICKAXES, ItemTags.SHOVELS, ItemTags.HOES)

internal fun hasRiposteWeapon(player: ServerPlayer): Boolean {
    val stack = player.mainHandItem
    return weaponTags.any { stack.`is`(it) } || stack.`is`(Items.TRIDENT)
}
