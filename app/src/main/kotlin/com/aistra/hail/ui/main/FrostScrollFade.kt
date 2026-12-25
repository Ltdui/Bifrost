package com.aistra.hail.ui.main

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors

private val FROST_SCROLL_FADE_HEIGHT = 38.dp

/** Root and overlays share one canvas palette; no sampled screenshots or off-screen layers. */
internal class FrostBackdrop(private val host: View, private val colors: IntArray) {
    val isGradient get() = colors.size > 1
    val height get() = host.height
    fun background() = if (isGradient) {
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors).apply { setDither(true) }
    } else ColorDrawable(colors[0])

    fun windowTop(location: IntArray): Int {
        host.getLocationInWindow(location)
        return location[1]
    }
    fun band(localTop: Float, stripHeight: Float, hostHeight: Int = height): FrostFadeBand =
        frostFadeBand(colors, localTop, stripHeight, hostHeight)
}

internal fun Context.frostMainActivity(): MainActivity? {
    var owner: Context = this
    while (owner is ContextWrapper && owner !is MainActivity && owner.baseContext !== owner)
        owner = owner.baseContext
    return owner as? MainActivity
}

/** Fade the clipped content into the root color under this viewport, not a flat app-bar tint. */
internal fun RecyclerView.addFrostTopScrollFade() {
    val backdrop = context.frostMainActivity()?.frostBackdrop
    val fallback = intArrayOf(MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface))
    val fadeHeight = FROST_SCROLL_FADE_HEIGHT.value * resources.displayMetrics.density
    addItemDecoration(object : RecyclerView.ItemDecoration() {
        private val paint = Paint()
        private val location = IntArray(2)
        private var previousHeight = -1f
        private var previousBand: FrostFadeBand? = null
        private var previousLocalTop = Float.NaN
        private var previousHostHeight = -1

        override fun onDrawOver(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
            if (!parent.canScrollVertically(-1)) return
            val height = fadeHeight.coerceAtMost(parent.height.toFloat())
            if (height <= 0f) return
            val localTop = if (backdrop?.isGradient == true) {
                parent.getLocationInWindow(location)
                val y = location[1]
                (y - backdrop.windowTop(location)).toFloat()
            } else 0f
            val hostHeight = backdrop?.height ?: 0
            if (previousHeight != height || previousLocalTop != localTop || previousHostHeight != hostHeight) {
                val band = backdrop?.band(localTop, height, hostHeight) ?: frostFadeBand(fallback, 0f, height, 0)
                if (previousHeight != height || band != previousBand) {
                    paint.shader = LinearGradient(0f, 0f, 0f, height,
                        intArrayOf(band.first, band.middle, band.last), null, Shader.TileMode.CLAMP)
                    previousBand = band
                }
                previousHeight = height
                previousLocalTop = localTop
                previousHostHeight = hostHeight
            }
            paint.alpha = ((parent.computeVerticalScrollOffset() / (height * .55f)).coerceIn(0f, 1f) * 255f).toInt()
            canvas.drawRect(0f, 0f, parent.width.toFloat(), height, paint)
        }
    })
}

private data class FrostViewport(val top: Float, val hostHeight: Int)

/** Same sampled backdrop as RecyclerView; reads scroll state only from the draw callback. */
@Composable
internal fun Modifier.frostTopScrollFade(scrollDistancePx: () -> Float): Modifier {
    val backdrop = LocalContext.current.frostMainActivity()?.frostBackdrop
    val canvasColor = MaterialTheme.colorScheme.background.toArgb()
    val fallback = remember(canvasColor) { intArrayOf(canvasColor) }
    var viewport by remember(backdrop) { mutableStateOf(FrostViewport(0f, 0)) }
    val location = remember { IntArray(2) }
    val placed = if (backdrop?.isGradient == true) onGloballyPositioned { position ->
        viewport = FrostViewport(position.positionInWindow().y - backdrop.windowTop(location), backdrop.height)
    } else this
    return placed.drawWithCache {
        val height = FROST_SCROLL_FADE_HEIGHT.toPx().coerceAtMost(size.height)
        val band = backdrop?.band(viewport.top, height, viewport.hostHeight)
            ?: frostFadeBand(fallback, 0f, height, 0)
        val brush = Brush.verticalGradient(listOf(Color(band.first), Color(band.middle), Color(band.last)),
            endY = height.coerceAtLeast(1f))
        onDrawWithContent {
            drawContent()
            val progress = (scrollDistancePx() / (height * .55f).coerceAtLeast(1f)).coerceIn(0f, 1f)
            if (height > 0f && progress > 0f) drawRect(brush, size = Size(size.width, height), alpha = progress)
        }
    }
}

internal fun LazyListState.frostFadeDistance(): Float =
    if (firstVisibleItemIndex > 0) Float.POSITIVE_INFINITY else firstVisibleItemScrollOffset.toFloat()
