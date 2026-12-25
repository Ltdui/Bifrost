package com.aistra.hail.ui.main

/** Signed Y consumed by a header that leaves upward and returns on a downward scroll. */
internal fun frostHeaderScroll(hidden: Float, height: Int, deltaY: Float): Float {
    if (!deltaY.isFinite() || height <= 0) return 0f
    val current = hidden.coerceIn(0f, height.toFloat())
    // Clamp the input itself (rather than subtract two nearly equal offsets).
    // This preserves the exact available delta even for fractional pixels and
    // prevents a tiny over-consumption/reversed remainder during a fling.
    return deltaY.coerceIn(current - height.toFloat(), current)
}
