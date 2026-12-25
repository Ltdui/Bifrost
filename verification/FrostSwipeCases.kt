package com.aistra.hail.ui.main

fun main() {
    data class Case(val index: Int, val dx: Float, val dy: Float, val rtl: Boolean, val expected: Int?)
    val checks = listOf(
        Case(0, -80f, 0f, false, 1),
        Case(1, -170f, 20f, false, 2),
        Case(2, 105f, -20f, false, 1),
        Case(3, 80f, 0f, false, 2),
        Case(3, -110f, 0f, false, null),
        Case(0, 110f, 0f, false, null),
        Case(0, -62f, 0f, false, null),
        Case(0, -64f, 0f, false, 1),
        Case(1, -90f, 90f, false, null),
        Case(2, 90f, 70f, false, null),
        Case(0, 150f, 30f, true, 1),
        Case(2, -150f, 30f, true, 1),
        Case(-1, -150f, 0f, false, null),
    )
    checks.forEach { c ->
        check(frostSwipeTarget(c.index, 4, c.dx, c.dy, c.rtl) == c.expected) { c.toString() }
    }
    // Byfrost's three primary destinations: Home, Apps, Settings.
    for (index in 0 until 3) {
        for (rtl in listOf(false, true)) {
            val next = (index + 1).takeIf { it < 3 }
            val previous = (index - 1).takeIf { it >= 0 }
            val towardEnd = if (rtl) 120f else -120f
            check(frostSwipeTarget(index, 3, towardEnd, 12f, rtl) == next)
            check(frostSwipeTarget(index, 3, -towardEnd, 12f, rtl) == previous)
        }
    }
    for (density in listOf(1f, 2f, 2.75f, 3f, 4f)) {
        val cap = FrostNavMotion.DRAG_DP * density
        check(FrostNavMotion.dragOffset(0f, density) == 0f)
        check(FrostNavMotion.dragOffset(9999f, density) == cap)
        check(FrostNavMotion.dragOffset(-9999f, density) == -cap)
        check(FrostNavMotion.dragOffset(10f, density) in 0f..cap)
        check(FrostNavMotion.dragOffset(-10f, density) in -cap..0f)
    }
    check(FrostNavMotion.dragOffset(100f, 0f) == 0f)
    println("26 bounded drag-offset cases passed")
    println("${checks.size + 12} swipe-policy cases passed (not Android gesture delivery tests)")
}
