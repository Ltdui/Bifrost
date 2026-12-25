package com.aistra.hail.ui.main

import android.graphics.LinearGradient
import android.graphics.Shader

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.animation.TimeInterpolator

/** One painted selection indicator, shared by all four tabs. */
internal class FrostCapsuleMotion(
    private val shell: Int,
    private val selection: Int,
    private val glassStart: Int? = null,
    private val glassEnd: Int? = null,
    private val glassEdge: Int = 0,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val marker = RectF()
    private val outer = RectF()
    private val edgeBounds = RectF()
    private var shellShader: Shader? = null

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        outer.set(bounds)
        edgeBounds.set(bounds)
        edgeBounds.inset(0.75f, 0.75f)
        shellShader = if (glassStart != null && glassEnd != null && bounds.height() > 0)
            LinearGradient(0f, bounds.top.toFloat(), 0f, bounds.bottom.toFloat(), glassStart, glassEnd,
                Shader.TileMode.CLAMP) else null
    }
    private val target = Rect()
    private var transition: ValueAnimator? = null
    private val old = RectF()

    fun moveTo(bounds: Rect, animate: Boolean) {
        if (animate && target == bounds) return
        target.set(bounds)
        transition?.cancel()
        if (!animate || marker.isEmpty) {
            marker.set(bounds)
            invalidateSelf()
            return
        }
        old.set(marker)
        transition = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = FrostNavMotion.ENTER_MS
            interpolator = TimeInterpolator { FrostNavMotion.springStep(it) }
            addUpdateListener { a ->
                val n = a.animatedValue as Float
                marker.set(
                    old.left + (target.left-old.left)*n, old.top + (target.top-old.top)*n,
                    old.right + (target.right-old.right)*n, old.bottom + (target.bottom-old.bottom)*n
                )
                invalidateSelf()
            }
            start()
        }
    }

    fun release() { transition?.cancel(); transition = null }

    override fun draw(canvas: Canvas) {
        paint.color = if (shellShader != null) android.graphics.Color.WHITE else shell
        paint.shader = shellShader
        canvas.drawRoundRect(outer, outer.height()/2f, outer.height()/2f, paint)
        paint.shader = null
        if (shellShader != null) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f
            paint.color = glassEdge
            canvas.drawRoundRect(edgeBounds, edgeBounds.height()/2f, edgeBounds.height()/2f, paint)
            paint.style = Paint.Style.FILL
        }
        if (!marker.isEmpty) {
            paint.color = selection
            canvas.drawRoundRect(marker, marker.height()/2f, marker.height()/2f, paint)
        }
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
    @Deprecated("Required by Drawable")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
