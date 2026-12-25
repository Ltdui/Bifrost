package com.aistra.hail.ui.main

fun main() {
    check(frostHeaderScroll(0f, 56, -12f) == -12f)
    check(frostHeaderScroll(0f, 56, -90f) == -56f)
    check(frostHeaderScroll(35f, 56, -90f) == -21f)
    check(frostHeaderScroll(56f, 56, -40f) == 0f)
    check(frostHeaderScroll(56f, 56, 18f) == 18f)
    check(frostHeaderScroll(56f, 56, 90f) == 56f)
    check(frostHeaderScroll(0f, 56, 18f) == 0f)
    check(frostHeaderScroll(0f, 0, -18f) == 0f)
    check(frostHeaderScroll(0f, 56, Float.NaN) == 0f)
    check(frostHeaderScroll(100f, 56, 90f) == 56f)
    var hidden = 0f
    for (change in listOf(-14f, -15f, -33f, 12f, 13f, -4f, 26f)) {
        val used = frostHeaderScroll(hidden, 50, change)
        check(used in minOf(0f, change)..maxOf(0f, change))
        hidden -= used
        check(hidden in 0f..50f)
    }
    check(hidden == 3f)
    println("25 collapsing-header scroll and clamp checks passed.")
}
