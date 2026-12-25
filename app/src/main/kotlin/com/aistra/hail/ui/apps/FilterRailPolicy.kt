package com.aistra.hail.ui.apps

/** Pure geometry for the split filter rail, in actual measured viewport pixels. */
internal fun pinnedKindCap(available: Int): Int = (available.coerceAtLeast(0) * .64f).toInt()

internal data class FilterFadeEdge(val x: Float, val width: Float, val rtl: Boolean)
internal fun filterFadeEdge(viewport: Float, requested: Float, rtl: Boolean): FilterFadeEdge {
    val full = viewport.coerceAtLeast(0f)
    val width = requested.coerceIn(0f, full / 2f)
    return FilterFadeEdge(if (rtl) full - width else 0f, width, rtl)
}
