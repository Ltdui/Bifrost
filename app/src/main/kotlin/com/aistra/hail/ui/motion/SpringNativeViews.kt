package com.aistra.hail.ui.motion

import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.ListView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.card.MaterialCardView
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as MaterialR

/** Reuses a single animator per target; no layout, no deferred click, no event consumption. */
internal class ViewSpring(private val view: View, private val pressScale: Float) {
    private var animation: ValueAnimator? = null
    private var pressed = false
    fun press(value: Boolean) {
        if (value == pressed) return
        pressed = value
        animation?.cancel()
        if (!ValueAnimator.areAnimatorsEnabled()) { reset(); return }
        animation = ValueAnimator.ofFloat(view.scaleX, if (value) pressScale else 1f).apply {
            duration = if (value) 110L else FrostMotion.RELEASE_MS
            interpolator = TimeInterpolator { if (value) 1f - (1f-it)*(1f-it) else FrostMotion.step(it) }
            addUpdateListener { view.scaleX = it.animatedValue as Float; view.scaleY = view.scaleX }
            start()
        }
    }
    fun reset() {
        animation?.cancel(); animation = null; pressed = false
        view.scaleX = 1f; view.scaleY = 1f
    }
}

class SpringCardView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null,
    defStyle: Int = com.google.android.material.R.attr.materialCardViewStyle) : MaterialCardView(context, attrs, defStyle) {
    private var feedback: ViewSpring? = null
    init {
        val ink = MaterialColors.getColor(this, MaterialR.attr.colorOnSurface)
        rippleColor = ColorStateList.valueOf((ink and 0xffffff) or 0x22000000)
    }
    override fun drawableStateChanged() {
        super.drawableStateChanged()
        if (isPressed && isEnabled && isClickable && feedback == null) feedback = ViewSpring(this, FrostMotion.CARD_SCALE)
        feedback?.press(isPressed && isEnabled && isClickable)
    }
    internal fun resetPressFeedback() { feedback?.reset() }
    override fun onDetachedFromWindow() { resetPressFeedback(); super.onDetachedFromWindow() }
}

class SpringCheckBox @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null,
    defStyle: Int = androidx.appcompat.R.attr.checkboxStyle) : MaterialCheckBox(context, attrs, defStyle) {
    private var feedback: ViewSpring? = null
    override fun drawableStateChanged() {
        super.drawableStateChanged()
        if (isPressed && isEnabled && feedback == null) feedback = ViewSpring(this, FrostMotion.ICON_SCALE)
        feedback?.press(isPressed && isEnabled)
    }
    override fun onDetachedFromWindow() { feedback?.reset(); super.onDetachedFromWindow() }
}

/** FAB retains its native show/hide scale; only its icon drawing scales on press. */
class SpringFab @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null,
    defStyle: Int = com.google.android.material.R.attr.floatingActionButtonStyle) : FloatingActionButton(context, attrs, defStyle) {
    private var motion: ValueAnimator? = null
    private var pressedFeedback = false
    private var iconScale = 1f
    override fun drawableStateChanged() {
        super.drawableStateChanged()
        val press = isPressed && isEnabled
        if (press == pressedFeedback) return
        pressedFeedback = press
        motion?.cancel()
        if (!ValueAnimator.areAnimatorsEnabled()) { iconScale = 1f; invalidate(); return }
        motion = ValueAnimator.ofFloat(iconScale, if (press) FrostMotion.ICON_SCALE else 1f).apply {
            duration = if (press) 110L else FrostMotion.RELEASE_MS
            interpolator = TimeInterpolator { if (press) 1f - (1f-it)*(1f-it) else FrostMotion.step(it) }
            addUpdateListener { iconScale = it.animatedValue as Float; invalidate() }
            start()
        }
    }
    override fun onDraw(canvas: android.graphics.Canvas) {
        val save = canvas.save()
        canvas.scale(iconScale, iconScale, width / 2f, height / 2f)
        super.onDraw(canvas)
        canvas.restoreToCount(save)
    }
    override fun onDetachedFromWindow() {
        motion?.cancel(); pressedFeedback = false; iconScale = 1f
        super.onDetachedFromWindow()
    }
}

/** For platform-owned clickable Views whose existing listener does not expose press state.
 * Observe, never consume, and stop on cancellation/drag. Install only once per view. */
internal fun View.installSpringTouch(scale: Float) {
    val controller = ViewSpring(this, scale)
    val slop = ViewConfiguration.get(context).scaledTouchSlop
    var downX = 0f
    var downY = 0f
    setOnTouchListener { view, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x; downY = event.y
                controller.press(view.isEnabled)
            }
            MotionEvent.ACTION_MOVE -> if (
                kotlin.math.abs(event.x - downX) > slop || kotlin.math.abs(event.y - downY) > slop
            ) controller.press(false)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> controller.press(false)
        }
        false
    }
    addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = Unit
        override fun onViewDetachedFromWindow(v: View) = controller.reset()
    })
}

/** Native dialog buttons and list rows keep their original click/selection behavior. */
internal class SpringDialogBuilder(context: Context) : MaterialAlertDialogBuilder(context) {
    override fun show(): AlertDialog = super.show().also { dialog ->
        for (which in intArrayOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL)) {
            dialog.getButton(which)?.let { button ->
                button.installSpringTouch(FrostMotion.BUTTON_SCALE)
            }
        }
        dialog.listView?.let(::applyListPress)
    }
}

private fun applyListPress(list: ListView) {
    val density = list.resources.displayMetrics.density
    val tint = MaterialColors.getColor(list, MaterialR.attr.colorOnSurface)
    val mask = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = 12 * density }
    list.selector = RippleDrawable(ColorStateList.valueOf((tint and 0xffffff) or 0x22000000), null, mask)
    val slop = ViewConfiguration.get(list.context).scaledTouchSlop
    var target: View? = null
    var spring: ViewSpring? = null
    var downX = 0f
    var downY = 0f
    list.setOnTouchListener { _, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                spring?.reset()
                downX = event.x; downY = event.y
                val position = list.pointToPosition(event.x.toInt(), event.y.toInt())
                target = if (position >= list.firstVisiblePosition) list.getChildAt(position - list.firstVisiblePosition) else null
                spring = target?.takeIf { it.isEnabled }?.let { ViewSpring(it, FrostMotion.CARD_SCALE).also { motion -> motion.press(true) } }
            }
            MotionEvent.ACTION_MOVE -> if (kotlin.math.abs(event.y - downY) > slop || kotlin.math.abs(event.x - downX) > slop) {
                spring?.reset(); spring = null; target = null
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> spring?.press(false)
        }
        false
    }
    list.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = Unit
        override fun onViewDetachedFromWindow(v: View) { spring?.reset(); spring = null; target = null }
    })
}
