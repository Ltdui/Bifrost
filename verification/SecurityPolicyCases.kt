package dev.pranav.applock.data.repository

fun main() {
    var state = CredentialThrottle()
    repeat(4) { i ->
        state = state.reject(1000 + i.toLong(), 200 + i.toLong(), 7)
        check(state.failures == i + 1 && state.remaining(1000, 200, 7) == 0L)
    }
    state = state.reject(2000, 300, 7)
    check(state.remaining(2000, 300, 7) == 30_000L)
    check(state.remaining(500_000, 1000, 7) == 29_300L) // wall-clock change cannot bypass current boot
    check(state.reject(500_000, 1000, 7) == state)
    check(state.remaining(500_000, 30_300, 7) == 0L)
    check(state.remaining(3000, 100, 8) == 29_000L) // persisted state survives reboot
    check(state.remaining(32_001, 500, 8) == 0L)
    check(state.reject(33_000, 700, 8).failures == 1)
    println("Credential cooldown: 11 checks passed")
}
