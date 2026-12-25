package com.aistra.hail.ui.motion

import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.content.Context
import android.widget.LinearLayout

/** Keep nav geometry and hit targets fixed; animate only the icon/label content. */
internal class FrostNavPressView(context: Context) : LinearLayout(context) {
    private var pressAnimator: ValueAnimator? = null
    private var wasPressed = false

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        val pressed = isPressed && isEnabled
        if (pressed == wasPressed || childCount == 0) return
        wasPressed = pressed
        pressAnimator?.cancel()
        if (!ValueAnimator.areAnimatorsEnabled()) {
            scaleChildren(1f)
            return
        }
        pressAnimator = ValueAnimator.ofFloat(getChildAt(0).scaleX,
            if (pressed) FrostMotion.ICON_SCALE else 1f).apply {
            duration = if (pressed) 95L else FrostMotion.RELEASE_MS
            interpolator = TimeInterpolator { if (pressed) 1f - (1f - it) * (1f - it) else FrostMotion.step(it) }
            addUpdateListener { scaleChildren(it.animatedValue as Float) }
            start()
        }
    }

    private fun scaleChildren(scale: Float) {
        for (i in 0 until childCount) {
            getChildAt(i).scaleX = scale
            getChildAt(i).scaleY = scale
        }
    }

    override fun onDetachedFromWindow() {
        pressAnimator?.cancel()
        pressAnimator = null
        wasPressed = false
        scaleChildren(1f)
        super.onDetachedFromWindow()
    }
}
