package com.aistra.hail.ui.main

import kotlin.math.roundToInt

/** Opaque RGB sampling uses the same evenly spaced stops as the host's vertical gradient. */
internal fun frostBackdropTone(stops: IntArray, y: Float, height: Int): Int {
    if (stops.size == 1 || height <= 0) return stops.first()
    val point = (y / height).coerceIn(0f, 1f) * (stops.size - 1)
    val start = point.toInt().coerceAtMost(stops.size - 2)
    val amount = point - start
    fun channel(shift: Int): Int {
        val a = stops[start] ushr shift and 255
        val b = stops[start + 1] ushr shift and 255
        return (a + (b - a) * amount).roundToInt() shl shift
    }
    return (255 shl 24) or channel(16) or channel(8) or channel(0)
}

/** Three samples track the shared backdrop while fading away over a short strip. */
internal data class FrostFadeBand(val first: Int, val middle: Int, val last: Int)

internal fun frostFadeBand(stops: IntArray, top: Float, fadeHeight: Float, hostHeight: Int): FrostFadeBand =
    FrostFadeBand(
        frostBackdropTone(stops, top, hostHeight),
        (frostBackdropTone(stops, top + fadeHeight * .5f, hostHeight) and 0x00ffffff) or (96 shl 24),
        frostBackdropTone(stops, top + fadeHeight, hostHeight) and 0x00ffffff,
    )

/** Status icons stay over a high-opacity veil, with no discontinuity at the inset edge. */
internal data class FrostStatusStop(val y: Float, val alpha: Int)
internal fun frostStatusStops(inset: Int, height: Int): List<FrostStatusStop> {
    if (inset <= 0 || height <= inset) return emptyList()
    val tail = height - inset
    return listOf(
        FrostStatusStop(0f, 250),
        FrostStatusStop(inset * .5f, 238),
        FrostStatusStop(inset.toFloat(), 200),
        FrostStatusStop(inset + tail * .5f, 83),
        FrostStatusStop(height.toFloat(), 0),
    )
}
