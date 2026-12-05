package nel.riposte

import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource

internal enum class RiposteSound(path: String) {
    WEAPON_PARRY("weapon_parry"),
    NORMAL_PARRY("normal_parry"),
    KICK_COMBO("kick_combo"),
    LETHAL_PARRY("lethal_parry"),
    COOLDOWN_READY("cooldown_charge_finish"),
    FIST_READY("parry_fist_ready"),
    WEAPON_READY("parry_weapon_ready"),
    PARRY_ROLL("parry_roll"),
    FINISHER_FIST_1("finisher_fist1"),
    FINISHER_FIST_2("finisher_fist2"),
    FINISHER_FIST_3("finisher_fist3");

    val id: Identifier = Identifier.fromNamespaceAndPath("riposte", path)
    val sound: SoundEvent = SoundEvent.createVariableRangeEvent(id)

    fun play(player: ServerPlayer, volume: Float = 1f, pitchSpread: Float = 0.6f) {
        val level = player.level()
        val pitch = 1f + (level.random.nextFloat() - 0.5f) * pitchSpread
        level.playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch)
    }
}
