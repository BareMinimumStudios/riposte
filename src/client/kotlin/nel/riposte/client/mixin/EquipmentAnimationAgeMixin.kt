package nel.riposte.client.mixin

import nel.riposte.RipostePalPlayback
import net.minecraft.client.render.entity.LivingEntityRenderer
import net.minecraft.client.network.AbstractClientPlayerEntity
import net.minecraft.entity.LivingEntity
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

@Mixin(LivingEntityRenderer::class)
abstract class EquipmentAnimationAgeMixin {
    @Inject(method = ["getAnimationProgress"], at = [At("HEAD")], cancellable = true)
    private fun riposteSampleEquipmentAge(entity: LivingEntity, partialTick: Float, result: CallbackInfoReturnable<Float>) {
        val player = entity as? AbstractClientPlayerEntity ?: return
        val controller = nel.riposte.client.RiposteClient.getAnimationContainer(player) ?: return
        val age = RipostePalPlayback.equipmentAnimationAge(controller, partialTick) ?: return
        result.returnValue = age
    }
}
