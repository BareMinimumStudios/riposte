package nel.riposte

object ParryAnimations {
    const val FALL = "parry_fall_damage"
    private val weapon = listOf("parry_weapon", "parry_weapon1", "parry_weapon2", "parry_weapon3")
    private val fist = listOf("parry_fist", "parry_fist1", "parry_fist2")
    val ground = (weapon + fist).toSet()

    fun groundVariant(armed: Boolean): String = (if (armed) weapon else fist).random()
}
