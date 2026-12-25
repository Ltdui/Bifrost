package com.aistra.hail.ui.motion

import dev.pranav.appintro.motion.SpringPressTokens
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/** Shared motion tokens; transforms run in the graphics layer, not layout. */
internal object FrostMotion {
    const val DAMPING = SpringPressTokens.Damping
    const val STIFFNESS = SpringPressTokens.Stiffness
    const val CARD_SCALE = SpringPressTokens.Card
    const val BUTTON_SCALE = SpringPressTokens.Button
    const val ICON_SCALE = SpringPressTokens.Icon
    const val RELEASE_MS = 340L

    // Analytic underdamped unit step, normalized to the animator duration.
    // View animations respect the platform animator duration scale.
    fun step(t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        val omega = sqrt(STIFFNESS.toDouble())
        val zeta = DAMPING.toDouble()
        val damped = omega * sqrt(1 - zeta * zeta)
        val seconds = t * RELEASE_MS / 1000.0
        return (1 - exp(-zeta * omega * seconds) *
            (cos(damped * seconds) + zeta * omega / damped * sin(damped * seconds))).toFloat()
    }
}

