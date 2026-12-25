package com.aistra.hail.ui.main

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable

/** Cached gradient follows the backdrop in Material, dynamic color and glass themes. */
internal class FrostStatusScrim(private val backdrop: FrostBackdrop) : Drawable() {
    private val paint = Paint(Paint.DITHER_FLAG)
    private var inset = 0
    private var measuredHostHeight = -1

    fun update(topInset: Int) {
        if (inset == topInset && measuredHostHeight == backdrop.height) return
        inset = topInset
        measuredHostHeight = backdrop.height
        updateShader()
    }

    override fun onBoundsChange(bounds: Rect) = updateShader()

    private fun updateShader() {
        val height = bounds.height()
        val stops = frostStatusStops(inset, height)
        paint.shader = if (stops.isEmpty()) null else LinearGradient(
            0f, bounds.top.toFloat(), 0f, bounds.bottom.toFloat(),
            stops.map { (backdrop.band(it.y, 0f).first and 0x00ffffff) or (it.alpha shl 24) }.toIntArray(),
            stops.map { it.y / height }.toFloatArray(),
            Shader.TileMode.CLAMP,
        )
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        if (paint.shader != null) canvas.drawRect(bounds, paint)
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(filter: ColorFilter?) { paint.colorFilter = filter; invalidateSelf() }
    @Deprecated("Required by Drawable")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
