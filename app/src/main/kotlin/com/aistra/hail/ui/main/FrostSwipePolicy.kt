package com.aistra.hail.ui.main

import kotlin.math.abs

/** Returns one adjacent primary tab, never wrapping back around at the ends. */
internal fun frostSwipeTarget(index: Int, count: Int, dx: Float, dy: Float, rtl: Boolean): Int? {
    if (index !in 0 until count || abs(dx) < 64f || abs(dx) < abs(dy) * 1.8f) return null
    val physical = if (dx < 0) 1 else -1
    return (index + if (rtl) -physical else physical).takeIf { it in 0 until count }
}


/** Once a vertical/diagonal drag crosses platform slop, the tab recognizer must
 * yield for the entire touch sequence. Never cancel a list's velocity tracker. */
internal fun frostSwipeShouldYield(dx: Float, dy: Float, touchSlop: Float): Boolean =
    abs(dy) >= touchSlop && abs(dx) < abs(dy) * 1.8f
