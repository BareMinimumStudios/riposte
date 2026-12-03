package nel.riposte

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.ItemTags
import net.minecraft.world.item.Items

internal data class CombatAnimation(val entityId: Int, val clip: String) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<CombatAnimation> = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<CombatAnimation>(Identifier.fromNamespaceAndPath("riposte", "combat_animation"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CombatAnimation> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CombatAnimation::entityId,
            ByteBufCodecs.stringUtf8(128), CombatAnimation::clip,
            ::CombatAnimation,
        )
    }
}

private val weaponTags = listOf(ItemTags.SWORDS, ItemTags.AXES, ItemTags.PICKAXES, ItemTags.SHOVELS, ItemTags.HOES)

internal fun hasRiposteWeapon(player: ServerPlayer): Boolean {
    val stack = player.mainHandItem
    return weaponTags.any { stack.`is`(it) } || stack.`is`(Items.TRIDENT)
}
