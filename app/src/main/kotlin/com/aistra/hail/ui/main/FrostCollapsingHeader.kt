package com.aistra.hail.ui.main

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import kotlin.math.abs
import kotlin.math.roundToInt

private class FrostCollapsingHeaderState {
    var height = 0
    var hidden by mutableFloatStateOf(0f)

    fun consume(delta: Float): Float {
        val current = hidden.coerceIn(0f, height.toFloat())
        val used = frostHeaderScroll(current, height, delta)
        if (used != 0f || current != hidden) hidden = current - used
        return used
    }
}

/** Moves with vertical input, never animates separately or intercepts a horizontal chip swipe. */
@Composable
internal fun FrostCollapsingColumn(
    modifier: Modifier = Modifier,
    pinned: Boolean = false,
    header: @Composable ColumnScope.() -> Unit,
    body: @Composable ColumnScope.() -> Unit,
) {
    val state = remember(pinned) { FrostCollapsingHeaderState() }
    val pin by rememberUpdatedState(pinned)
    val connection = remember(state) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pin || abs(available.x) > abs(available.y)) return Offset.Zero
                return Offset(0f, state.consume(available.y))
            }
        }
    }
    Column(modifier.nestedScroll(connection)) {
        Column(
            Modifier.fillMaxWidth().clipToBounds().layout { measurable, constraints ->
                val header = measurable.measure(constraints.copy(minHeight = 0))
                state.height = header.height
                val hidden = state.hidden.roundToInt().coerceIn(0, header.height)
                layout(header.width, header.height - hidden) {
                    header.placeRelative(0, -hidden)
                }
            },
            content = {
                Column(Modifier.fillMaxWidth().padding(top = frostTopHeaderSpace()), content = header)
            },
        )
        body()
    }
}
