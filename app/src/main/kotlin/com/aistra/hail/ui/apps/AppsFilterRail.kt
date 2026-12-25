package com.aistra.hail.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.aistra.hail.R
import dev.pranav.appintro.motion.SpringFilterChip

/**
 * App kind filters remain fixed when the status lane scrolls. Only when text
 * scaling/window size cannot fit the three labels does the leading group
 * independently scroll, so all filters remain accessible.
 * Measure each of the three children once using the actual pane constraints.
 */
@Composable
internal fun AppsFilterRail(
    state: FrostFreezeHeaderState,
    onKind: (FreezeKind) -> Unit,
    onState: (FreezeState) -> Unit,
    onInternetOnly: () -> Unit,
) {
    val kindScroll = rememberScrollState()
    val statusScroll = rememberLazyListState()
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .70f)

    Layout(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp),
        content = {
            Row(Modifier.horizontalScroll(kindScroll), horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                SpringFilterChip(state.kind == FreezeKind.All, { onKind(FreezeKind.All) }, { Text(stringResource(R.string.frost_apps_all)) })
                SpringFilterChip(state.kind == FreezeKind.User, { onKind(FreezeKind.User) }, { Text(stringResource(R.string.filter_user_apps)) })
                SpringFilterChip(state.kind == FreezeKind.System, { onKind(FreezeKind.System) }, { Text(stringResource(R.string.filter_system_apps)) })
            }
            // Small decorative rounded separator, continuously visible above either scroller.
            Box(Modifier.width(11.dp).height(48.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(1.dp).height(34.dp).background(dividerColor, RoundedCornerShape(50)))
            }
            LazyRow(
                modifier = Modifier.statusFilterStartFade(statusScroll),
                state = statusScroll,
                contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item(key = FreezeState.Frozen) { SpringFilterChip(state.state == FreezeState.Frozen, { onState(FreezeState.Frozen) }, { Text(stringResource(R.string.frost_apps_frozen)) }) }
                item(key = FreezeState.Active) { SpringFilterChip(state.state == FreezeState.Active, { onState(FreezeState.Active) }, { Text(stringResource(R.string.frost_apps_active)) }) }
                item(key = FreezeState.Locked) { SpringFilterChip(state.state == FreezeState.Locked, { onState(FreezeState.Locked) }, { Text(stringResource(R.string.unified_locked)) }) }
                item(key = FreezeState.NetworkBlocked) { SpringFilterChip(state.state == FreezeState.NetworkBlocked, { onState(FreezeState.NetworkBlocked) }, { Text(stringResource(R.string.unified_blocked)) }) }
                item(key = FreezeState.Unlocked) { SpringFilterChip(state.state == FreezeState.Unlocked, { onState(FreezeState.Unlocked) }, { Text(stringResource(R.string.unified_unlocked)) }) }
                item(key = FreezeState.NetworkAllowed) { SpringFilterChip(state.state == FreezeState.NetworkAllowed, { onState(FreezeState.NetworkAllowed) }, { Text(stringResource(R.string.unified_allowed)) }) }
                item(key = "internet_permission") { SpringFilterChip(state.internetOnly, onInternetOnly, { Text(stringResource(R.string.unified_internet)) }) }
            }
        },
    ) { measurables, constraints ->
        // A ComposeView supplies bounded width. Keep a finite fallback for any
        // future unbounded host, rather than measuring a LazyRow at infinity.
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else maxOf(constraints.minWidth, 480.dp.roundToPx())
        val separator = measurables[1].measure(constraints.copy(
            minWidth = 0, maxWidth = minOf(width, 11.dp.roundToPx()), minHeight = 0))
        val available = (width - separator.width).coerceAtLeast(0)
        val kinds = measurables[0].measure(constraints.copy(
            minWidth = 0, maxWidth = pinnedKindCap(available), minHeight = 0))
        val remaining = (available - kinds.width).coerceAtLeast(0)
        val statuses = measurables[2].measure(constraints.copy(
            minWidth = remaining, maxWidth = remaining, minHeight = 0))
        val height = maxOf(kinds.height, separator.height, statuses.height).coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            kinds.placeRelative(0, (height - kinds.height) / 2)
            separator.placeRelative(kinds.width, (height - separator.height) / 2)
            statuses.placeRelative(kinds.width + separator.width, (height - statuses.height) / 2)
        }
    }
}

/**
 * Fade only the status lane's logical leading edge, never the pinned chips.
 * A small lane-local alpha layer reveals the actual background (including
 * wallpaper/glass) without painting an incorrect flat color.
 * The shader is cached on size/layout-direction changes; scroll state is
 * read only while drawing, not by the screen's composition or measure.
 */
private fun Modifier.statusFilterStartFade(state: LazyListState): Modifier =
    graphicsLayer {
        clip = true
        compositingStrategy = CompositingStrategy.Offscreen
    }
        .drawWithCache {
            val edge = filterFadeEdge(size.width, 12.dp.toPx(), layoutDirection == LayoutDirection.Rtl)
            val brush = Brush.horizontalGradient(
                colors = if (edge.rtl) listOf(Color.Black, Color.Transparent) else listOf(Color.Transparent, Color.Black),
                startX = edge.x,
                endX = edge.x + edge.width.coerceAtLeast(1f),
            )
            onDrawWithContent {
                drawContent()
                if (edge.width > 0f && state.canScrollBackward) {
                    drawRect(
                        brush = brush,
                        topLeft = Offset(edge.x, 0f),
                        size = Size(edge.width, size.height),
                        blendMode = BlendMode.DstIn,
                    )
                }
            }
        }
