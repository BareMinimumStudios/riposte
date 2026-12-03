package nel.riposte.mixin

import nel.riposte.ServerParry
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.LivingEntity
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.ModifyVariable
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(LivingEntity::class)
abstract class AccessoryCombatMixin {
    @ModifyVariable(method = ["hurtServer"], at = [At("HEAD")], argsOnly = true, ordinal = 0)
    private fun riposteModifyDamage(amount: Float, level: ServerLevel, source: DamageSource): Float =
        ServerParry.modifyDamage(this as Any as LivingEntity, source, amount)

    @Inject(
        method = ["knockback(DDDLnet/minecraft/world/damagesource/DamageSource;FZ)V"],
        at = [At("HEAD")], cancellable = true,
    )
    private fun ripostePreventKnockback(callback: CallbackInfo) {
        if (ServerParry.preventsKnockback(this as Any as LivingEntity)) callback.cancel()
    }
}
