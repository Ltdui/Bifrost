package com.aistra.hail.ui.main

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/** Motion tokens for route transitions, deliberately separate from touch-feedback springs. */
internal object FrostNavMotion {
    const val ENTER_MS = 180L
    // Fragment 1.8.9 predictive Back seeks each AnimatorSet into its
    // interior. A zero-duration no-op is incorrectly sought to 1ms and crashes.
    // 2ms is safely seekable and still below one 120Hz frame with no visual motion.
    const val SAFE_SEEK_DURATION_MS = 2L
    const val EXIT_MS = SAFE_SEEK_DURATION_MS
    const val DISTANCE_DP = 6f
    const val ENTRY_OPACITY = 1f
    const val DRAG_DP = 20f
    const val STIFFNESS = 400f
    const val DAMPING = 0.9f

    // Cache the normalized physical response once. No trigonometry or allocations
    // on animation frames; simultaneous pill and screen use the same response.
    private const val SAMPLES = 256
    private val response = FloatArray(SAMPLES + 1).also { table ->
        val w = sqrt(STIFFNESS.toDouble())
        val z = DAMPING.toDouble()
        val wd = w * sqrt(1 - z * z)
        fun sample(t: Double) = 1 - exp(-z * w * t) *
            (cos(wd * t) + z * w / wd * sin(wd * t))
        val seconds = ENTER_MS / 1000.0
        val end = sample(seconds)
        for (i in 0..SAMPLES) table[i] = (sample(i * seconds / SAMPLES) / end).toFloat().coerceIn(0f, 1f)
        table[0] = 0f
        table[SAMPLES] = 1f
    }

    fun springStep(fraction: Float): Float {
        if (fraction <= 0f) return 0f
        if (fraction >= 1f) return 1f
        val index = fraction * SAMPLES
        val lower = index.toInt()
        val blend = index - lower
        return response[lower] + (response[lower + 1] - response[lower]) * blend
    }

    fun dragOffset(dxPx: Float, density: Float): Float {
        val limit = DRAG_DP * density.coerceAtLeast(0f)
        // Resistance avoids the old 62%-width drag, while preserving swipe intent.
        return (dxPx * .32f).coerceIn(-limit, limit)
    }
}
