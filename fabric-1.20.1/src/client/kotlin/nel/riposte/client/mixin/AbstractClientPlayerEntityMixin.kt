package nel.riposte.client.mixin

import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess
import nel.riposte.Riposte
import net.minecraft.client.network.AbstractClientPlayerEntity
import net.minecraft.util.Identifier
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(AbstractClientPlayerEntity::class)
abstract class AbstractClientPlayerEntityMixin {
    @Inject(method = ["tick"], at = [At("TAIL")])
    private fun `riposte$lockBodyYaw`(ci: CallbackInfo) {
        val player = this as Any as AbstractClientPlayerEntity
        val animation = PlayerAnimationAccess.getPlayerAssociatedData(player)
            .get(Identifier(Riposte.MOD_ID, "animation"))
        if (animation?.isActive == true) {
            player.bodyYaw = player.headYaw
            player.prevBodyYaw = player.prevHeadYaw
        }
    }
}
