package nel.riposte.combat

internal class ParryTiming {
    private var startedAt = 0L
    private var cooldownCredit = 0L
    private var succeeded = false

    fun begin(now: Long) {
        startedAt = now
        cooldownCredit = 0
        succeeded = false
    }

    fun canBegin(now: Long, cooldown: Long): Boolean =
        startedAt == 0L || elapsedCooldown(now) >= cooldown

    fun isOpen(now: Long, window: Double): Boolean =
        startedAt != 0L && now - startedAt <= window

    fun canParry(now: Long, window: Double, allowMultiParry: Boolean): Boolean =
        isOpen(now, window) && (!succeeded || allowMultiParry)

    fun recordSuccess() {
        succeeded = true
    }

    fun refundCooldown(credit: Long) {
        cooldownCredit += credit
    }

    fun elapsedCooldown(now: Long): Long = now - startedAt + cooldownCredit
}
