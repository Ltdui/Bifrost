package com.aistra.hail.ui.home

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

internal object HomePressMotion {
    const val PRESS_SCALE = 0.90f

    // Damped spring response: gentle overshoot, exact endpoints and no
    // external animation library. ValueAnimator respects system duration scale.
    fun releaseSpring(t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        val x = t.toDouble()
        return (1.0 - exp(-6.0 * x) * (cos(11.0 * x) + 6.0 / 11.0 * sin(11.0 * x))).toFloat()
    }
}
