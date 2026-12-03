package nel.riposte

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier

internal data class ParryCooldown(val duration: Long, val elapsed: Long) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<ParryCooldown> = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<ParryCooldown>(Identifier.fromNamespaceAndPath("riposte", "cooldown"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, ParryCooldown> = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, ParryCooldown::duration,
            ByteBufCodecs.VAR_LONG, ParryCooldown::elapsed,
            ::ParryCooldown,
        )
    }
}
