package nel.riposte.network

import nel.riposte.FinisherCameraCue
import nel.riposte.FinisherCameraTrack
import nel.riposte.Riposte
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.minecraft.network.RegistryByteBuf
import net.minecraft.network.codec.PacketCodec
import net.minecraft.network.packet.CustomPayload
import net.minecraft.util.Identifier
import java.util.UUID

object RipostePayloads {
    private fun <T : CustomPayload> id(path: String) =
        CustomPayload.Id<T>(Identifier.of(Riposte.MOD_ID, path))

    class ParrySyncPayload : CustomPayload {
        override fun getId(): CustomPayload.Id<ParrySyncPayload> = ID

        companion object {
            @JvmField val ID = id<ParrySyncPayload>("parry_sync")
            @JvmField val CODEC: PacketCodec<RegistryByteBuf, ParrySyncPayload> = CustomPayload.codecOf(
                { _, _ -> },
                { ParrySyncPayload() },
            )
        }
    }

    @JvmRecord
    data class ExecuteFinisherPayload(
        val targetId: Int,
    ) : CustomPayload {
        override fun getId(): CustomPayload.Id<ExecuteFinisherPayload> = ID

        companion object {
            @JvmField val ID = id<ExecuteFinisherPayload>("execute_finisher")
            @JvmField val CODEC: PacketCodec<RegistryByteBuf, ExecuteFinisherPayload> = CustomPayload.codecOf(
                { payload, buf ->
                    buf.writeInt(payload.targetId)
                },
                { buf -> ExecuteFinisherPayload(buf.readInt()) },
            )
        }
    }

    @JvmRecord
    data class ParrySuccessPayload(
        val isFallParry: Boolean,
        val targetId: Int,
        val gauge: Float,
    ) : CustomPayload {
        override fun getId(): CustomPayload.Id<ParrySuccessPayload> = ID

        companion object {
            @JvmField val ID = id<ParrySuccessPayload>("parry_success")
            @JvmField val CODEC: PacketCodec<RegistryByteBuf, ParrySuccessPayload> = CustomPayload.codecOf(
                { payload, buf ->
                    buf.writeBoolean(payload.isFallParry)
                    buf.writeInt(payload.targetId)
                    buf.writeFloat(payload.gauge)
                },
                { buf -> ParrySuccessPayload(buf.readBoolean(), buf.readInt(), buf.readFloat()) },
            )
        }
    }

    class ComboSuccessPayload : CustomPayload {
        override fun getId(): CustomPayload.Id<ComboSuccessPayload> = ID

        companion object {
            @JvmField val ID = id<ComboSuccessPayload>("combo_success")
            @JvmField val CODEC: PacketCodec<RegistryByteBuf, ComboSuccessPayload> = CustomPayload.codecOf(
                { _, _ -> },
                { ComboSuccessPayload() },
            )
        }
    }

    @JvmRecord
    data class ParryVfxPayload(
        val x: Double,
        val y: Double,
        val z: Double,
        val yaw: Float,
        val isWeapon: Boolean,
        val isHeavyDamage: Boolean,
    ) : CustomPayload {
        override fun getId(): CustomPayload.Id<ParryVfxPayload> = ID

        companion object {
            @JvmField val ID = id<ParryVfxPayload>("parry_vfx")
            @JvmField val CODEC: PacketCodec<RegistryByteBuf, ParryVfxPayload> = CustomPayload.codecOf(
                { payload, buf ->
                    buf.writeDouble(payload.x)
                    buf.writeDouble(payload.y)
                    buf.writeDouble(payload.z)
                    buf.writeFloat(payload.yaw)
                    buf.writeBoolean(payload.isWeapon)
                    buf.writeBoolean(payload.isHeavyDamage)
                },
                { buf -> ParryVfxPayload(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readBoolean(), buf.readBoolean()) },
            )
        }
    }

    @JvmRecord
    data class FallParryVfxPayload(
        val x: Double,
        val y: Double,
        val z: Double,
    ) : CustomPayload {
        override fun getId(): CustomPayload.Id<FallParryVfxPayload> = ID

        companion object {
            @JvmField val ID = id<FallParryVfxPayload>("fall_parry_vfx")
            @JvmField val CODEC: PacketCodec<RegistryByteBuf, FallParryVfxPayload> = CustomPayload.codecOf(
                { payload, buf ->
                    buf.writeDouble(payload.x)
                    buf.writeDouble(payload.y)
                    buf.writeDouble(payload.z)
                },
                { buf -> FallParryVfxPayload(buf.readDouble(), buf.readDouble(), buf.readDouble()) },
            )
        }
    }

    class LethalVfxPayload : CustomPayload {
        override fun getId(): CustomPayload.Id<LethalVfxPayload> = ID

        companion object {
            @JvmField val ID = id<LethalVfxPayload>("lethal_vfx")
            @JvmField val CODEC: PacketCodec<RegistryByteBuf, LethalVfxPayload> = CustomPayload.codecOf(
                { _, _ -> },
                { LethalVfxPayload() },
            )
        }
    }

    @JvmRecord
    data class StartFinisherAnimPayload(
        val playerUuid: UUID,
        val targetId: Int,
        val finisherId: String,
        val animationId: String,
        val cameraTrack: FinisherCameraTrack,
    ) : CustomPayload {
        override fun getId(): CustomPayload.Id<StartFinisherAnimPayload> = ID

        companion object {
            @JvmField val ID = id<StartFinisherAnimPayload>("start_finisher_visuals")
            @JvmField val CODEC: PacketCodec<RegistryByteBuf, StartFinisherAnimPayload> = CustomPayload.codecOf(
                { payload, buf ->
                    buf.writeUuid(payload.playerUuid)
                    buf.writeInt(payload.targetId)
                    buf.writeString(payload.finisherId)
                    buf.writeString(payload.animationId)
                    val track = payload.cameraTrack
                    buf.writeVarInt(track.duration)
                    buf.writeBoolean(track.trackHead)
                    buf.writeVarInt(track.cues.size)
                    for (cue in track.cues) {
                        buf.writeVarInt(cue.tick)
                        buf.writeString(cue.action, 32)
                        buf.writeFloat(cue.amount)
                        buf.writeFloat(cue.x)
                        buf.writeFloat(cue.y)
                        buf.writeFloat(cue.z)
                    }
                },
                { buf ->
                    val player = buf.readUuid()
                    val target = buf.readInt()
                    val finisher = buf.readString()
                    val animation = buf.readString()
                    val duration = buf.readVarInt()
                    val trackHead = buf.readBoolean()
                    val count = buf.readVarInt()
                    require(duration > 0 && count in 0..FinisherCameraTrack.MAX_CUES)
                    val cues = List(count) {
                        FinisherCameraCue(buf.readVarInt(), buf.readString(32), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat())
                    }
                    StartFinisherAnimPayload(player, target, finisher, animation, FinisherCameraTrack(duration, trackHead, cues))
                },
            )
        }
    }

    class FinisherFlashPayload : CustomPayload {
        override fun getId(): CustomPayload.Id<FinisherFlashPayload> = ID

        companion object {
            val ID = id<FinisherFlashPayload>("finisher_flash")
            val CODEC: PacketCodec<RegistryByteBuf, FinisherFlashPayload> =
                CustomPayload.codecOf({ _, _ -> }, { FinisherFlashPayload() })
        }
    }

    @JvmRecord
    data class SyncFinisherGaugePayload(
        val targetId: Int,
        val gauge: Float,
        val parryCount: Int,
    ) : CustomPayload {
        override fun getId(): CustomPayload.Id<SyncFinisherGaugePayload> = ID

        companion object {
            @JvmField val ID = id<SyncFinisherGaugePayload>("sync_finisher_gauge")
            @JvmField val CODEC: PacketCodec<RegistryByteBuf, SyncFinisherGaugePayload> = CustomPayload.codecOf(
                { payload, buf ->
                    buf.writeInt(payload.targetId)
                    buf.writeFloat(payload.gauge)
                    buf.writeInt(payload.parryCount)
                },
                { buf -> SyncFinisherGaugePayload(buf.readInt(), buf.readFloat(), buf.readInt()) },
            )
        }
    }

    @JvmStatic
    fun registerAll() {
        val serverbound = PayloadTypeRegistry.playC2S()
        val clientbound = PayloadTypeRegistry.playS2C()
        serverbound.register(ParrySyncPayload.ID, ParrySyncPayload.CODEC)
        serverbound.register(ExecuteFinisherPayload.ID, ExecuteFinisherPayload.CODEC)
        clientbound.register(ParrySuccessPayload.ID, ParrySuccessPayload.CODEC)
        clientbound.register(ComboSuccessPayload.ID, ComboSuccessPayload.CODEC)
        clientbound.register(ParryVfxPayload.ID, ParryVfxPayload.CODEC)
        clientbound.register(FallParryVfxPayload.ID, FallParryVfxPayload.CODEC)
        clientbound.register(LethalVfxPayload.ID, LethalVfxPayload.CODEC)
        clientbound.register(StartFinisherAnimPayload.ID, StartFinisherAnimPayload.CODEC)
        clientbound.register(FinisherFlashPayload.ID, FinisherFlashPayload.CODEC)
        clientbound.register(SyncFinisherGaugePayload.ID, SyncFinisherGaugePayload.CODEC)
    }
}
