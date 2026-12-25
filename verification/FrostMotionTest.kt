package com.aistra.hail.ui.motion

fun main() {
    val values = (0..1000).map { FrostMotion.step(it / 1000f) }
    check(values.first() == 0f)
    check(values.last() == 1f)
    check(values.all { it.isFinite() && it in 0f..1.025f })
    check(values.max() > 1f)
    check(values[500] > 0.9f)
    for (scale in listOf(FrostMotion.CARD_SCALE, FrostMotion.BUTTON_SCALE, FrostMotion.ICON_SCALE, .90f)) {
        val release = values.map { scale + (1 - scale) * it }
        check(release.first() == scale)
        check(release.last() == 1f)
        check(release.all { it in scale..1.003f })
    }
    println("FrostMotion: 17 assertions passed (analytic curve; not device timing)")
}
