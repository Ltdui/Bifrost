package com.aistra.hail.ui.home

import dev.pranav.appintro.motion.SpringFilterChip

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Shape
import com.aistra.hail.ui.motion.FrostMotion
import com.aistra.hail.ui.motion.frostSpringPress
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistra.hail.R
import com.aistra.hail.firewall.FirewallMode
import com.aistra.hail.firewall.FirewallPrefs
import com.aistra.hail.firewall.firewallHeadFont
import com.aistra.hail.firewall.label
import java.text.NumberFormat

internal data class FrostSnapshot(
    val frozen: Int = 0, val active: Int = 0, val mode: String = "",
    val connection: Int = R.string.home_shizuku_disconnected, val shizukuVersion: String? = null,
    val firewallRules: Int = 0, val appLocks: Int = 0,
    val firewallEnabled: Boolean = false, val appLockEnabled: Boolean = false,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FrostDashboard(
    state: FrostSnapshot,
    onMode: () -> Unit,
    grid: HomeGridState, onFilter: (HomeFilter) -> Unit,
    onFreeze: () -> Unit, onFirewall: () -> Unit, onAppLock: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val firewallMode by FirewallPrefs.mode.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.RESUMED)
    val firewallSummary = stringResource(when {
        !state.firewallEnabled -> R.string.hail_fw_off
        firewallMode == FirewallMode.OFF -> R.string.suite_firewall_on_intent
        else -> firewallMode.label
    })
    val lockSummary = stringResource(if (state.appLockEnabled) R.string.home_selected_for_locking
        else if (state.appLocks > 0) R.string.suite_lock_paused else R.string.home_selected_for_locking)

    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.frost_subhead), style = MaterialTheme.typography.bodyMedium,
            color = c.onSurfaceVariant)

        FrostCard(onClick = onFreeze, shape = RoundedCornerShape(24.dp), color = c.primaryContainer,
            contentColor = c.onPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = CircleShape, color = c.primary, contentColor = c.onPrimary, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.AcUnit, null, Modifier.size(24.dp)) }
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.frost_frozen_apps), style = MaterialTheme.typography.titleSmall)
                    DashboardNumber(state.frozen)
                    Text(stringResource(R.string.suite_home_managed, state.active), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val inline = maxWidth >= 315.dp && LocalDensity.current.fontScale < 1.45f
            if (inline) {
                // Avoid an intrinsic text/layout traversal followed by a second full
                // measure inside the nested RecyclerView. A common tonal tile minimum
                // keeps the two cards aligned normally; unusually long text can grow.
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    CountTile(Icons.Outlined.Shield, R.string.hail_fw_title, state.firewallRules, firewallSummary,
                        c.tertiaryContainer, c.onTertiaryContainer, onFirewall, Modifier.weight(1f))
                    CountTile(Icons.Outlined.Lock, R.string.frost_app_lock, state.appLocks, lockSummary,
                        c.secondaryContainer, c.onSecondaryContainer, onAppLock, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CountTile(Icons.Outlined.Shield, R.string.hail_fw_title, state.firewallRules, firewallSummary,
                        c.tertiaryContainer, c.onTertiaryContainer, onFirewall, Modifier.fillMaxWidth())
                    CountTile(Icons.Outlined.Lock, R.string.frost_app_lock, state.appLocks, lockSummary,
                        c.secondaryContainer, c.onSecondaryContainer, onAppLock, Modifier.fillMaxWidth())
                }
            }
        }

        FrostCard(onClick = onMode, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            color = c.surfaceContainerHigh, contentColor = c.onSurface, shape = RoundedCornerShape(24.dp)) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(when (state.connection) {
                    R.string.frost_shizuku_ready -> Icons.Outlined.CheckCircle
                    R.string.frost_shizuku_permission -> Icons.Outlined.WarningAmber
                    else -> Icons.Outlined.LinkOff
                }, null, tint = c.onSurface)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(stringResource(state.connection), style = MaterialTheme.typography.titleSmall)
                    if (state.mode.isNotBlank()) Text(stringResource(R.string.home_freeze_mode, state.mode),
                        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    state.shizukuVersion?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant) }
                }
                Icon(Icons.Outlined.Tune, stringResource(R.string.frost_mode_title), tint = c.onSurface)
            }
        }

        Text(stringResource(R.string.frost_managed_apps), Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = firewallHeadFont, fontSize = 22.sp),
            fontWeight = FontWeight.Bold, color = c.onSurface)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (filter in HomeFilter.entries) {
                val res = when (filter) {
                    HomeFilter.All -> R.string.home_filter_all
                    HomeFilter.Frozen -> R.string.home_filter_frozen
                    HomeFilter.Active -> R.string.home_filter_active
                }
                val count = when (filter) {
                    HomeFilter.All -> grid.counts.all
                    HomeFilter.Frozen -> grid.counts.frozen
                    HomeFilter.Active -> grid.counts.active
                }
                SpringFilterChip(selected = grid.filter == filter, onClick = { onFilter(filter) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    label = { Text(stringResource(res, count)) })
            }
        }
        if (grid.visible == 0) {
            val msg = when {
                grid.counts.all == 0 -> R.string.frost_empty_apps
                grid.filter == HomeFilter.Frozen -> R.string.home_filter_no_frozen
                else -> R.string.home_filter_no_active
            }
            Text(stringResource(msg), color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DashboardNumber(n: Int) {
    val formatted = remember(n, androidx.compose.ui.platform.LocalConfiguration.current) { NumberFormat.getIntegerInstance().format(n) }
    Text(formatted, style = MaterialTheme.typography.headlineLarge.copy(
        fontFamily = firewallHeadFont, fontSize = 32.sp, lineHeight = 35.sp,
    ), fontWeight = FontWeight.ExtraBold)
}

@Composable
private fun CountTile(icon: ImageVector, title: Int, number: Int, detail: String, background: Color,
    foreground: Color, onClick: () -> Unit, modifier: Modifier) {
    FrostCard(onClick = onClick, modifier = modifier.heightIn(min = 105.dp), shape = RoundedCornerShape(24.dp),
        color = background, contentColor = foreground) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, null, Modifier.size(17.dp))
                Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            }
            DashboardNumber(number)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun FrostCard(onClick: () -> Unit, modifier: Modifier, shape: Shape, color: Color,
    contentColor: Color, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Surface(onClick = onClick, modifier = modifier.frostSpringPress(source, FrostMotion.CARD_SCALE),
        shape = shape, color = color, contentColor = contentColor,
        interactionSource = source, content = content)
}
