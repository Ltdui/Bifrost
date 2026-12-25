package dev.pranav.applock.data.repository

internal object RelockPolicy {
    const val UNTIL_SCREEN_OFF = Int.MAX_VALUE
    val durationOptions = listOf(0, 1, 5, 15, 30, 60, UNTIL_SCREEN_OFF)

    fun duration(saved: Int): Int {
        if (saved >= 10_000) return UNTIL_SCREEN_OFF
        // A saved value from the removed slider must not silently lengthen an unlock.
        return durationOptions.lastOrNull { it <= saved } ?: 0
    }

    fun grantStillValid(minutes: Int, unlockedAt: Long?, now: Long): Boolean {
        if (unlockedAt == null || now < unlockedAt) return false
        return when (val delay = duration(minutes)) {
            0 -> false
            UNTIL_SCREEN_OFF -> true
            else -> now - unlockedAt < delay * 60_000L
        }
    }
}
