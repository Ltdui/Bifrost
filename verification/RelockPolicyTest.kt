package dev.pranav.applock.data.repository

fun main() {
    val untilOff = Int.MAX_VALUE
    val expected = listOf(0, 1, 5, 15, 30, 60, untilOff)
    check(RelockPolicy.durationOptions == expected)
    check(expected.all { RelockPolicy.duration(it) == it })
    check(RelockPolicy.duration(3) == 1)
    check(RelockPolicy.duration(14) == 5)
    check(RelockPolicy.duration(59) == 30)
    check(RelockPolicy.duration(10_000) == untilOff)
    check(RelockPolicy.duration(-1) == 0)
    val auth = 45_000L
    check(!RelockPolicy.grantStillValid(0, auth, auth))
    check(!RelockPolicy.grantStillValid(5, auth, auth - 1))
    check(RelockPolicy.grantStillValid(5, auth, auth + 299_999))
    check(!RelockPolicy.grantStillValid(5, auth, auth + 300_000))
    check(RelockPolicy.grantStillValid(untilOff, auth, auth + 86_400_000))
    check(!RelockPolicy.grantStillValid(untilOff, null, auth + 86_400_000))
    println("PASS original presets, conservative slider migration, and PIN-based timers")
}
