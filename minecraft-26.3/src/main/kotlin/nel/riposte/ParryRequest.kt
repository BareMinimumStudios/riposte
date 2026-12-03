package nel.riposte

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier

internal object ParryRequest : CustomPacketPayload {
    val TYPE = CustomPacketPayload.Type<ParryRequest>(Identifier.fromNamespaceAndPath("riposte", "parry"))
    val CODEC: StreamCodec<RegistryFriendlyByteBuf, ParryRequest> = StreamCodec.unit(this)

    override fun type(): CustomPacketPayload.Type<ParryRequest> = TYPE
}
