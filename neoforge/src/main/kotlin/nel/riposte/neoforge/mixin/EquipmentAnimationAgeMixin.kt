package nel.riposte.neoforge.mixin

import nel.riposte.RipostePalPlayback
import net.minecraft.client.renderer.entity.LivingEntityRenderer
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.world.entity.LivingEntity
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

@Mixin(LivingEntityRenderer::class)
abstract class EquipmentAnimationAgeMixin {
    @Inject(method = ["getBob"], at = [At("HEAD")], cancellable = true)
    private fun riposteSampleEquipmentAge(entity: LivingEntity, partialTick: Float, result: CallbackInfoReturnable<Float>) {
        val player = entity as? AbstractClientPlayer ?: return
        val controller = nel.riposte.neoforge.NeoForgeParryClient.activeAnimation(player) ?: return
        val age = RipostePalPlayback.equipmentAnimationAge(controller, partialTick) ?: return
        result.returnValue = age
    }
}
