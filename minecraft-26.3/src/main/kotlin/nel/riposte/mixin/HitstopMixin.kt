package nel.riposte.mixin

import nel.riposte.ServerParry
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(ServerLevel::class)
abstract class HitstopMixin {
    @Inject(method = ["tickNonPassenger"], at = [At("HEAD")], cancellable = true)
    private fun ripostePauseEntity(entity: Entity, callback: CallbackInfo) {
        if (entity is LivingEntity && ServerParry.consumeHitstop(entity)) callback.cancel()
    }

    @Inject(method = ["tickPassenger"], at = [At("HEAD")], cancellable = true)
    private fun ripostePausePassenger(vehicle: Entity, passenger: Entity, callback: CallbackInfo) {
        if (passenger is LivingEntity && ServerParry.consumeHitstop(passenger)) callback.cancel()
    }
}
