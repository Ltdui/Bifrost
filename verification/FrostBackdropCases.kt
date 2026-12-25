package com.aistra.hail.ui.main

fun main() {
    val a = 0xff151619.toInt()
    val b = 0xff27292d.toInt()
    val c = 0xff1a1c20.toInt()
    val gradient = intArrayOf(a, b, c)
    check(frostBackdropTone(gradient, -8f, 800) == a)
    check(frostBackdropTone(gradient, 0f, 800) == a)
    check(frostBackdropTone(gradient, 400f, 800) == b)
    check(frostBackdropTone(gradient, 900f, 800) == c)
    check(frostBackdropTone(gradient, 200f, 800) == 0xff1e2023.toInt())
    check(frostBackdropTone(gradient, 600f, 800) == 0xff212327.toInt())
    check(frostBackdropTone(gradient, 90f, 0) == a)
    for (top in listOf(24f, 102f, 300f, 395f, 660f, 778f)) {
        val band = frostFadeBand(gradient, top, 38f, 800)
        check(band.first == frostBackdropTone(gradient, top, 800))
        check((band.middle and 0x00ffffff) == (frostBackdropTone(gradient, top + 19f, 800) and 0x00ffffff))
        check((band.last and 0x00ffffff) == (frostBackdropTone(gradient, top + 38f, 800) and 0x00ffffff))
        check(listOf(band.first, band.middle, band.last).map { it ushr 24 } == listOf(255, 96, 0))
    }
    val flat = frostFadeBand(intArrayOf(b), 0f, 38f, 0)
    check(flat.first == b)
    check(flat.middle == 0x6027292d)
    check(flat.last == 0x0027292d)
    println("34 shared-backdrop and fade-sampling checks passed.")
}
