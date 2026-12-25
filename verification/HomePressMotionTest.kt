package com.aistra.hail.ui.home

fun main() {
    check(HomePressMotion.releaseSpring(0f) == 0f)
    check(HomePressMotion.releaseSpring(1f) == 1f)
    val samples = (0..1000).map { HomePressMotion.releaseSpring(it / 1000f) }
    check(samples.all { it.isFinite() && it in 0f..1.2f })
    check(samples.max() > 1.0f)
    val scales = samples.map { HomePressMotion.PRESS_SCALE + (1f - HomePressMotion.PRESS_SCALE) * it }
    check(scales.all { it in 0.90f..1.02f })
    check(scales.first() == 0.90f && scales.last() == 1f)
    // Interrupted repress/release starts from current visual scale, never snaps to a constant.
    val interrupted = 0.96f
    check(interrupted + (1f - interrupted) * samples.first() == interrupted)
    check(interrupted + (1f - interrupted) * samples.last() == 1f)
    println("Home press motion: all 8 checks passed")
}
