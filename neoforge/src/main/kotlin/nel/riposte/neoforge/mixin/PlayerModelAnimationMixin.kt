package nel.riposte.neoforge.mixin

import nel.riposte.neoforge.NeoForgeParryClient
import net.minecraft.client.Minecraft
import net.minecraft.client.model.PlayerModel
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.world.entity.LivingEntity
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(value = [PlayerModel::class], priority = 10000)
abstract class PlayerModelAnimationMixin {
    @Inject(method = ["setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"], at = [At("RETURN")])
    private fun riposteFollowHeadPitch(
        entity: LivingEntity,
        limbSwing: Float,
        limbSwingAmount: Float,
        ageInTicks: Float,
        headYaw: Float,
        headPitch: Float,
        callback: CallbackInfo,
    ) {
        val player = entity as? AbstractClientPlayer ?: return
        val playback = NeoForgeParryClient.activeAnimation(player) ?: return
        if (playback.currentAnimation?.animation()?.data()?.name() == "parry_fall_damage") return
        val model = this as Any as PlayerModel<*>
        val pitch = Math.toRadians(headPitch.toDouble()).toFloat()
        model.rightArm.xRot += pitch
        model.rightSleeve.xRot += pitch
        model.leftArm.xRot += pitch
        model.leftSleeve.xRot += pitch

        val client = Minecraft.getInstance()
        val viewModel = player === client.player && client.options.cameraType.isFirstPerson && client.screen == null
        if (!viewModel) {
            model.body.xRot += pitch * 0.5f
            model.jacket.xRot += pitch * 0.5f
        }
    }
}
