package com.aistra.hail.ui.apps

import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageButton
import androidx.core.view.ViewCompat
import com.aistra.hail.ui.motion.FrostMotion
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as MaterialR

/** Fixed 48dp hit target; only rendering properties animate. One bounded circular ripple. */
class UnifiedControlView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AppCompatImageButton(context, attrs) {
    private var animation: ValueAnimator? = null
    private var wasPressed = false
    private var style: Int = -1
    private var working = false
    private var animateWorking = false
    private var ringColor = Color.TRANSPARENT
    private val ringBounds = RectF()
    private var ringPaint: Paint? = null
    private val fill = circle(Color.TRANSPARENT)
    private val rippleShape = RippleDrawable(ColorStateList.valueOf(Color.TRANSPARENT),
        InsetDrawable(fill, (3 * resources.displayMetrics.density).toInt()), circle(Color.WHITE))
    private fun circle(color: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }

    internal fun render(palette: UnifiedControlPalette, active: Boolean, pending: Boolean, enabled: Boolean,
                        description: String, state: String, working: Boolean = false, animateWorking: Boolean = false) {
        val next = if (pending) 2 else if (active) 1 else 0
        if (style != next) {
            style = next
            fill.setColor(palette.fills[next])
            rippleShape.setColor(palette.ripples[next])
            if (background !== rippleShape) {
                background = rippleShape
                backgroundTintList = null
                supportBackgroundTintList = null
                val padding = (12 * resources.displayMetrics.density + .5f).toInt()
                setPadding(padding, padding, padding, padding)
            }
            imageTintList = palette.inks[next]
        }
        this.working = working
        this.animateWorking = animateWorking
        ringColor = palette.inks[1].defaultColor
        isEnabled = enabled
        alpha = if (enabled || working) 1f else .52f
        invalidate()
        isSelected = active
        contentDescription = description
        ViewCompat.setStateDescription(this, state)
    }

    // Small draw-only progress arc; no additional Material widgets or layout passes.
    // Batch updates show static progress, and reduced-motion settings are respected.
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!working) return
        val density = resources.displayMetrics.density
        val paint = ringPaint ?: Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }.also { ringPaint = it }
        paint.color = ringColor
        paint.strokeWidth = 2f * density
        val size = 10f * density
        ringBounds.set(width - 13f * density, 3f * density, width - 13f * density + size, 3f * density + size)
        val animating = animateWorking && ValueAnimator.areAnimatorsEnabled() && isShown
        val start = if (animating) (android.os.SystemClock.uptimeMillis() % 900) * .4f else -90f
        canvas.drawArc(ringBounds, start, 260f, false, paint)
        if (animating) postInvalidateOnAnimation()
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        val pressed = isPressed && isEnabled
        if (pressed == wasPressed) return
        wasPressed = pressed
        animation?.cancel()
        if (!ValueAnimator.areAnimatorsEnabled()) { scaleX = 1f; scaleY = 1f; return }
        animation = ValueAnimator.ofFloat(scaleX, if (pressed) FrostMotion.ICON_SCALE else 1f).apply {
            duration = if (pressed) 95 else FrostMotion.RELEASE_MS
            interpolator = TimeInterpolator { if (pressed) 1f - (1f - it) * (1f - it) else FrostMotion.step(it) }
            addUpdateListener { scaleX = it.animatedValue as Float; scaleY = scaleX }
            start()
        }
    }
    override fun onDetachedFromWindow() {
        animation?.cancel(); animation = null; wasPressed = false
        scaleX = 1f; scaleY = 1f
        super.onDetachedFromWindow()
    }
}

/** Resolve theme tokens once per adapter rather than three sets for every inflated row. */
internal class UnifiedControlPalette(context: Context) {
    val fills = intArrayOf(
        MaterialColors.getColor(context, MaterialR.attr.colorSurfaceContainer, Color.TRANSPARENT),
        MaterialColors.getColor(context, MaterialR.attr.colorPrimaryContainer, Color.TRANSPARENT),
        MaterialColors.getColor(context, MaterialR.attr.colorTertiaryContainer, Color.TRANSPARENT))
    private val ink = intArrayOf(
        MaterialColors.getColor(context, MaterialR.attr.colorOnSurfaceVariant, Color.GRAY),
        MaterialColors.getColor(context, MaterialR.attr.colorOnPrimaryContainer, Color.GRAY),
        MaterialColors.getColor(context, MaterialR.attr.colorOnTertiaryContainer, Color.GRAY))
    val inks = Array(3) { ColorStateList.valueOf(ink[it]) }
    val ripples = Array(3) { ColorStateList.valueOf((ink[it] and 0x00ffffff) or 0x22000000) }
}
