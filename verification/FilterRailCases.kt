package com.aistra.hail.ui.apps

fun main() {
    var cases = 0
    for (dp in listOf(0, 120, 240, 280, 320, 360, 393, 412, 432, 600, 840, 1024))
        for (density in listOf(1f, 1.5f, 2f, 2.15f, 3f, 4f)) {
            val full = (dp * density).toInt()
            val available = (full - (27 * density).toInt()).coerceAtLeast(0)
            val maxLeft = pinnedKindCap(available)
            check(maxLeft in 0..available)
            check(available - maxLeft >= available * .36f - 1f)
            for (naturalDp in listOf(130, 180, 212, 260, 340, 600)) {
                val natural = (naturalDp * density).toInt()
                val left = minOf(natural, maxLeft)
                val status = available - left
                check(left + status == available)
                check(if (natural <= maxLeft) left == natural else left == maxLeft)
                for (rtl in listOf(false, true)) {
                    val edge = filterFadeEdge(status.toFloat(), 12 * density, rtl)
                    check(edge.width >= 0 && edge.width <= status / 2f)
                    check(edge.x >= 0f && edge.x + edge.width <= status + .001f)
                    check(if (rtl) edge.x + edge.width == status.toFloat() else edge.x == 0f)
                    cases++
                }
            }
        }
    check(pinnedKindCap(-1) == 0)
    check(filterFadeEdge(0f,12f,false).width == 0f)
    check(filterFadeEdge(40f,-1f,true).width == 0f)
    println("$cases split-rail width/density/font-content/RTL scenarios passed; not rendered device tests")
}
