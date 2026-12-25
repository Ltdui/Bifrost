package com.aistra.hail.ui.main

fun main() {
    check(frostStatusStops(0, 0).isEmpty())
    check(frostStatusStops(0, 18).isEmpty())
    check(frostStatusStops(24, 24).isEmpty())
    check(frostStatusStops(42, 24).isEmpty())
    var count = 4
    for ((inset, tail) in listOf(24 to 18, 48 to 36, 86 to 42, 1 to 1, 130 to 26)) {
        val height = inset + tail
        val stops = frostStatusStops(inset, height)
        check(stops.first().y == 0f)
        check(stops.last() == FrostStatusStop(height.toFloat(), 0))
        check(stops[2] == FrostStatusStop(inset.toFloat(), 200))
        check(stops.zipWithNext().all { (a, b) -> a.y < b.y && a.alpha > b.alpha })
        check(stops[1].alpha >= 235)
        check(stops.map { it.y / height }.all { it in 0f..1f })
        count += 6
    }
    println("$count status fade gradient cases passed.")
}
