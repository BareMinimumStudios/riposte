package nel.riposte

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier

internal data class ExecuteFinisher(val entityId: Int) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<ExecuteFinisher> = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<ExecuteFinisher>(Identifier.fromNamespaceAndPath("riposte", "execute_finisher"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, ExecuteFinisher> =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, ExecuteFinisher::entityId, ::ExecuteFinisher)
    }
}

internal data class FinisherPrompt(val entityId: Int) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<FinisherPrompt> = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<FinisherPrompt>(Identifier.fromNamespaceAndPath("riposte", "finisher_prompt"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, FinisherPrompt> =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, FinisherPrompt::entityId, ::FinisherPrompt)
    }
}
