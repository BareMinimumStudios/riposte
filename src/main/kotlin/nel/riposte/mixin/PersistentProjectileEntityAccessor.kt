package nel.riposte.mixin

import net.minecraft.entity.projectile.PersistentProjectileEntity
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.gen.Accessor

@Mixin(PersistentProjectileEntity::class)
interface PersistentProjectileEntityAccessor {
    @Accessor("inGround")
    fun setInGround(inGround: Boolean)
}