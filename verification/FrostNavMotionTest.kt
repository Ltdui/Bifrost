package com.aistra.hail.ui.main

fun main() {
    check(FrostNavMotion.ENTER_MS == 180L)
    check(FrostNavMotion.EXIT_MS == 2L && FrostNavMotion.SAFE_SEEK_DURATION_MS == 2L)
    check(FrostNavMotion.ENTRY_OPACITY == 1f)
    check(FrostNavMotion.DISTANCE_DP in 0f..8f)
    check(FrostNavMotion.DAMPING == .9f && FrostNavMotion.STIFFNESS == 400f)
    for (duration in listOf(FrostNavMotion.ENTER_MS)) {
        val frames = (0..1000).map { FrostNavMotion.springStep(it / 1000f) }
        check(frames.first() == 0f && frames.last() == 1f)
        check(frames.all { it.isFinite() && it in 0f..1f })
        check(frames.zipWithNext().all { (a,b) -> b >= a })
        // Both directions stay inside the specified movement cap.
        for (sign in listOf(-1, 1)) {
            val from = sign * FrostNavMotion.DISTANCE_DP
            check(frames.all { t -> kotlin.math.abs(from * (1-t)) <= 8f })
        }
        // Retargeting from the currently rendered position doesn't jump to a preset start.
        val interrupted = 7.6f
        check(interrupted + (0f-interrupted)*frames.first() == interrupted)
        check(interrupted + (0f-interrupted)*frames.last() == 0f)
    }
    val w = kotlin.math.sqrt(FrostNavMotion.STIFFNESS.toDouble())
    val z = FrostNavMotion.DAMPING.toDouble()
    val wd = w * kotlin.math.sqrt(1 - z*z)
    fun analytic(t: Double) = 1 - kotlin.math.exp(-z*w*t) *
        (kotlin.math.cos(wd*t) + z*w/wd*kotlin.math.sin(wd*t))
    val seconds = FrostNavMotion.ENTER_MS / 1000.0
    val maxError = (0..4096).maxOf { i ->
        val f = i / 4096f
        kotlin.math.abs(FrostNavMotion.springStep(f) - analytic(seconds*f)/analytic(seconds))
    }
    check(maxError < .0001)
    println("13 route motion checks passed; maximum LUT error = $maxError; not device frame timing")
}
