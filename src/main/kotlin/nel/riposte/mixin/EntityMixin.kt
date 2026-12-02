package nel.riposte.mixin

import nel.riposte.ParryData
import nel.riposte.Riposte
import net.minecraft.entity.Entity
import net.minecraft.entity.LivingEntity
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.util.math.Box
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

@Mixin(Entity::class)
abstract class EntityMixin {
    @Inject(
        method = ["getBoundingBox"],
        at = [At("RETURN")],
        cancellable = true
    )
    private fun `riposte$enlargeHitboxForKickCombo`(cir: CallbackInfoReturnable<Box?>) {
        val thisEntity = this as kotlin.Any as Entity

        if (thisEntity is LivingEntity && thisEntity.getWorld() != null) {
            val originalBox = cir.getReturnValue()
            if (originalBox != null) {
                val players: kotlin.collections.MutableList<out PlayerEntity?> = thisEntity.getWorld().getPlayers()

                for (player in players) {
                    val parryData: ParryData = player as ParryData

                    if (parryData.lastParriedEntityId == thisEntity.getId()) {
                        val timeSinceParry: kotlin.Long =
                            java.lang.System.currentTimeMillis() - parryData.successfulParryTimestamp

                        if (timeSinceParry <= Riposte.CONFIG.kickComboWindowMs) {
                            cir.setReturnValue(originalBox.expand(0.3))
                            break
                        }
                    }
                }
            }
        }
    }
}