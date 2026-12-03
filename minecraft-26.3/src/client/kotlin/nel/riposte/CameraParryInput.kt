package nel.riposte

import nel.riposte.client.config.RiposteClientConfig.ExecutionMode
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity

internal fun canCameraParry(client: Minecraft, target: Entity): Boolean {
    val player = client.player ?: return false
    return RiposteSettings.client.parryActivation == ExecutionMode.CAMERA &&
        target is LivingEntity && target.isAlive && player.isAlive && !player.isSpectator &&
        client.gui.screen() == null && !CombatAnimationPlayer.isFinishing() &&
        !BetterCombatSwing.isActive(client) && ParryCooldownOverlay.isReady() &&
        (RiposteSettings.main.allowParryWhileUsingItem || !player.isUsingItem)
}
