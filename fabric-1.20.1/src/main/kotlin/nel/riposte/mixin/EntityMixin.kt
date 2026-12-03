package nel.riposte.mixin

import nel.riposte.ParryData
import nel.riposte.Riposte
import net.minecraft.entity.Entity
import net.minecraft.entity.LivingEntity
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
        val entity = this as Any as? LivingEntity ?: return
        val originalBox = cir.returnValue ?: return
        val world = entity.world ?: return
        val now = System.currentTimeMillis()
        val window = Riposte.CONFIG.kickComboWindowMs
        val parried = world.players.any { player ->
            val data = player as ParryData
            data.lastParriedEntityId == entity.id && now - data.successfulParryTimestamp <= window
        }
        if (parried) cir.returnValue = originalBox.expand(0.3)
    }
}
