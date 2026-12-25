package com.aistra.hail.ui.home

import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.aistra.hail.R
import com.aistra.hail.ui.motion.FrostMotion

/**
 * Visual feedback only. The row remains the original click/long-click target,
 * including its label and accessibility semantics. The icon frame alone scales.
 */
class HomeAppPressView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr) {
    private var iconFrame: FrameLayout? = null
    private var animator: ValueAnimator? = null
    private var pressedFeedback = false

    override fun onFinishInflate() {
        super.onFinishInflate()
        iconFrame = findViewById(R.id.home_app_icon_frame)
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        val frame = iconFrame ?: return
        val pressed = isPressed && isEnabled
        if (pressed == pressedFeedback) return
        pressedFeedback = pressed
        animator?.cancel()
        // Center the circular ripple even when the row's text is tapped.
        frame.foreground?.setHotspot(frame.width / 2f, frame.height / 2f)
        val target = if (pressed) HomePressMotion.PRESS_SCALE else 1f
        if (!ValueAnimator.areAnimatorsEnabled()) {
            frame.scaleX = 1f
            frame.scaleY = 1f
            return
        }
        animator = ValueAnimator.ofFloat(frame.scaleX, target).apply {
            duration = if (pressed) 95L else FrostMotion.RELEASE_MS
            interpolator = if (pressed) TimeInterpolator { t -> 1f - (1f - t) * (1f - t) }
                else TimeInterpolator { t -> FrostMotion.step(t) }
            addUpdateListener {
                val scale = it.animatedValue as Float
                frame.scaleX = scale
                frame.scaleY = scale
            }
            start()
        }
    }

    /** Called when RecyclerView reuses the cell or it leaves the window. */
    fun resetPressFeedback() {
        animator?.cancel()
        animator = null
        pressedFeedback = false
        isPressed = false
        iconFrame?.let {
            it.scaleX = 1f
            it.scaleY = 1f
            it.jumpDrawablesToCurrentState()
        }
    }

    override fun onDetachedFromWindow() {
        resetPressFeedback()
        super.onDetachedFromWindow()
    }

}
