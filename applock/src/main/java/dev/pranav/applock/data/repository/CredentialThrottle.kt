package dev.pranav.applock.data.repository

internal data class CredentialThrottle(
    val failures: Int = 0,
    val wallUntil: Long = 0,
    val elapsedUntil: Long = 0,
    val boot: Int = -1,
) {
    /** Use monotonic time within the same boot; persist a wall deadline across reboot. */
    fun remaining(wall: Long, elapsed: Long, bootNow: Int): Long =
        (if (boot >= 0 && boot == bootNow) elapsedUntil - elapsed else wallUntil - wall)
            .coerceIn(0, COOLDOWN_MS)

    fun reject(wall: Long, elapsed: Long, bootNow: Int): CredentialThrottle {
        if (remaining(wall, elapsed, bootNow) > 0) return this
        val count = failures.coerceIn(0, MAX_FAILURES - 1) + 1
        return if (count >= MAX_FAILURES) CredentialThrottle(
            0, wall + COOLDOWN_MS, elapsed + COOLDOWN_MS, bootNow
        ) else CredentialThrottle(count)
    }

    companion object {
        const val MAX_FAILURES = 5
        const val COOLDOWN_MS = 30_000L
    }
}
