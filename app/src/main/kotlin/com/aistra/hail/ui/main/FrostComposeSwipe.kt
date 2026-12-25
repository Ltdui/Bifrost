package com.aistra.hail.ui.main

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlin.math.abs

/**
 * Decides after nested controls handle motion at Main pass. Scrolling a list, a chip rail
 * or a slider wins. For an unclaimed horizontal drag, consume a move before UP so a
 * clickable row will not activate while the tab changes.
 */
@Composable
internal fun Modifier.frostComposeSwipe(activity: MainActivity, destination: Int, enabled: Boolean = true): Modifier {
    if (!enabled) return this
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val gestures = WindowInsets.systemGestures
    val leftEdge = maxOf(28f * density.density, gestures.getLeft(density, layoutDirection).toFloat())
    val rightEdge = maxOf(28f * density.density, gestures.getRight(density, layoutDirection).toFloat())

    return pointerInput(activity, destination, leftEdge, rightEdge) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            if (down.position.x < leftEdge || down.position.x > size.width - rightEdge) return@awaitEachGesture

            var last = down.position
            var claimed = false
            val claimSlop = maxOf(16f * this.density, viewConfiguration.touchSlop)
            var committed = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val change = event.changes.singleOrNull()?.takeIf { it.id == down.id } ?: break
                    val delta = change.position - down.position
                    val moved = change.position != last

                    if (!change.pressed) {
                        if (claimed && !change.isConsumed) {
                            committed = activity.completeFrostSwipe(destination, delta.x / this.density, delta.y / this.density)
                        }
                        break
                    }

                    if (change.isConsumed && moved && !claimed) break
                    if (!claimed && frostSwipeShouldYield(delta.x, delta.y, viewConfiguration.touchSlop)) break
                    if (!claimed && moved && abs(delta.x) >= claimSlop && abs(delta.x) >= abs(delta.y) * 1.8f) {
                        if (!activity.beginFrostSwipe(destination, delta.x)) break
                        claimed = true
                        activity.updateFrostSwipe(delta.x, begin = true)
                    } else if (claimed && moved) {
                        activity.updateFrostSwipe(delta.x)
                    }
                    if (claimed && moved) change.consume()
                    last = change.position
                }
            } finally {
                if (claimed && !committed) activity.cancelFrostSwipe()
            }
        }
    }
}
