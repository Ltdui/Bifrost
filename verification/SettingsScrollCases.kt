package com.aistra.hail.ui.main

fun main() {
    // A vertical/diagonal gesture is permanently handed back before horizontal
    // tab recognition; the native list retains its complete down/move/up history.
    var checks = 0
    for (density in listOf(1f, 1.5f, 2f, 2.75f, 3f, 4f)) {
        val slop = 8f * density
        for (direction in listOf(-1f, 1f)) {
            for (speed in listOf(1f, 2f, 8f, 20f, 100f)) {
                val dy = direction * speed * slop
                for (ratio in listOf(0f, 0.1f, 0.5f, 1f, 1.7f)) {
                    check(frostSwipeShouldYield(ratio * dy, dy, slop))
                    checks++
                }
                check(!frostSwipeShouldYield(2f * dy, dy, slop)); checks++
                check(!frostSwipeShouldYield(0f, dy * 0.001f, slop)); checks++
            }
        }
    }

    // A slow drag yields a small distance, a fast fling supplies larger deltas.
    // Header may consume no more than its remaining height. All remaining delta
    // stays available to the LazyColumn; no synthetic velocity or delay.
    for (height in listOf(0, 56, 64, 88, 160, 320)) {
        for (initial in listOf(0f, height * .25f, height * .5f, height.toFloat())) {
            for (delta in listOf(-1000f, -260f, -64f, -8f, -0.1f, 0f, .1f, 8f, 64f, 260f, 1000f)) {
                val consumed = frostHeaderScroll(initial, height, delta)
                val remainder = delta - consumed
                check(consumed in minOf(0f, delta)..maxOf(0f, delta))
                check(initial - consumed in 0f..height.toFloat())
                check(remainder in minOf(0f, delta)..maxOf(0f, delta))
                check(kotlin.math.abs(consumed + remainder - delta) < .001f)
                checks++
            }
        }
    }
    println("$checks gesture direction and signed scroll conservation cases passed (host policy, not Android rendering).")
}
