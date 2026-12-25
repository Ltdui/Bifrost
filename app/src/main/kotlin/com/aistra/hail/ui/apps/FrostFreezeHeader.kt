package com.aistra.hail.ui.apps

import dev.pranav.appintro.motion.SpringIconButton
import dev.pranav.appintro.motion.SpringTextButton
import dev.pranav.appintro.motion.SpringSwitch

import com.aistra.hail.ui.theme.frostPageColor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistra.hail.R
import com.aistra.hail.app.HailData
import com.aistra.hail.firewall.firewallHeadFont

internal enum class FreezeKind { All, User, System }

internal data class FrostFreezeHeaderState(
    val feature: UnifiedFeature = UnifiedFeature.Freeze,
    val query: String = "",
    val searchOpen: Boolean = false,
    val mode: FrostAppsMode = FrostAppsMode.Browse,
    val kind: FreezeKind = FreezeKind.User,
    val state: FreezeState = FreezeState.All,
    val selected: Int = 0,
    val selectionEnabled: Boolean = false,
    val hasShown: Boolean = false,
    val shownSelected: Boolean = false,
    val warningLabel: Int? = null,
    val firewallEnabled: Boolean = false,
    val firewallPowerReady: Boolean = false,
    val internetOnly: Boolean = false,

)

@Composable
internal fun FrostFreezeHeader(
    state: FrostFreezeHeaderState,
    onSearch: () -> Unit,
    onQuery: (String) -> Unit,
    onSelect: () -> Unit,
    onCancel: () -> Unit,
    onKind: (FreezeKind) -> Unit,
    onState: (FreezeState) -> Unit,
    onMore: () -> Unit,
    onSelectShown: () -> Unit,
    onBatch: (UnifiedFeature) -> Unit,
    onInternetOnly: () -> Unit,
    onFirewallPower: (Boolean) -> Unit,

) {
    val c = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val selecting = state.mode == FrostAppsMode.Batch

    fun hideKeyboard() {
        focusManager.clearFocus()
        keyboard?.hide()
    }
    fun toggleSearch() {
        if (state.searchOpen) hideKeyboard()
        onSearch()
    }

    BackHandler(state.mode != FrostAppsMode.Browse || state.searchOpen) {
        if (state.mode != FrostAppsMode.Browse) onCancel() else toggleSearch()
    }
    LaunchedEffect(state.searchOpen) {
        if (state.searchOpen) { focus.requestFocus(); keyboard?.show() }
    }

    Surface(color = frostPageColor(), contentColor = c.onBackground) {
        Column(Modifier.fillMaxWidth()) {
            val compactBatch = selecting && LocalConfiguration.current.screenWidthDp < 320
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .padding(horizontal = if (compactBatch) 4.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (!compactBatch) {
                    Icon(painterResource(state.feature.icon), null, tint = c.primary, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = firewallHeadFont, fontWeight = FontWeight.ExtraBold),
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                SpringIconButton(onClick = ::toggleSearch) {
                    Icon(if (state.searchOpen) Icons.Outlined.Close else Icons.Outlined.Search,
                        stringResource(if (state.searchOpen) R.string.suite_lock_tab_close_search else R.string.action_search))
                }
                if (selecting) {
                    SpringIconButton(onClick = onSelectShown, enabled = state.hasShown, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.SelectAll,
                            stringResource(if (state.shownSelected) R.string.unified_deselect_all_shown else R.string.unified_select_all_shown),
                            tint = if (state.hasShown && state.shownSelected) c.primary else LocalContentColor.current)
                    }
                }
                SpringIconButton(onClick = { hideKeyboard(); onSelect() }, enabled = selecting || state.selectionEnabled) {
                    Icon(if (selecting) Icons.Outlined.Close else Icons.Outlined.Checklist,
                        stringResource(if (selecting) R.string.suite_done_selecting else R.string.suite_select_apps))
                }
                SpringIconButton(onClick = onMore) {
                    Icon(Icons.Outlined.MoreVert, stringResource(R.string.filter_by))
                }
            }
            // Keep the batch action strip available even while filtering with Search.
            if (!state.searchOpen || selecting) {
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 24.dp, top = 5.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(state.feature.title),
                        Modifier.weight(1f).semantics { heading() }, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = firewallHeadFont, fontWeight = FontWeight.ExtraBold))
                    if (state.feature == UnifiedFeature.Network && state.mode == FrostAppsMode.Browse) {
                        val label = stringResource(R.string.suite_power_firewall)
                        SpringSwitch(checked = state.firewallEnabled, onCheckedChange = onFirewallPower,
                            enabled = state.firewallPowerReady,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics {
                                contentDescription = label
                            })
                    }
                    // These are batch actions, never a duplicate browse legend.
                    // No selected packages means no header actions (including empty Batch mode).
                    if (showBatchHeaderActions(selecting, state.selected)) {
                        BatchFeatureIcons(feature = state.feature, enabled = state.selected > 0, onAction = { feature ->
                            hideKeyboard()
                            onBatch(feature)
                        })
                    }
                }
            }
            if (state.searchOpen) OutlinedTextField(
                value = state.query, onValueChange = onQuery, singleLine = true,
                label = { Text(stringResource(R.string.action_search)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).focusRequester(focus),
                shape = RoundedCornerShape(25.dp),
                keyboardOptions = KeyboardOptions(keyboardType = if (HailData.nineKeySearch) KeyboardType.Phone else KeyboardType.Text),
            )
            AppsFilterRail(state, onKind, onState, onInternetOnly)
            if (state.mode == FrostAppsMode.Browse && !state.searchOpen) {
                // Healthy protection adds no extra row. Keep actual not-ready/error states visible.
                state.warningLabel?.let { warning ->
                    Text(stringResource(warning), Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                }
            }
            if (selecting) {
                Text(stringResource(R.string.suite_selected_count, state.selected),
                    Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
            } else if (state.mode == FrostAppsMode.HomeList) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.frost_apps_manage_home), Modifier.weight(1f))
                    SpringTextButton(onClick = onCancel) { Text(stringResource(android.R.string.cancel)) }
                }
            }
        }
    }
}


/** Batch-only action controls; individual app rows remain independent. */
@Composable
private fun BatchFeatureIcons(feature: UnifiedFeature, enabled: Boolean, onAction: (UnifiedFeature) -> Unit) {
    val label = when (feature) {
        UnifiedFeature.Freeze -> R.string.unified_batch_freeze
        UnifiedFeature.Lock -> R.string.unified_batch_lock
        UnifiedFeature.Network -> R.string.unified_batch_network
    }
    SpringIconButton(onClick = { onAction(feature) }, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(painterResource(feature.icon), stringResource(label), Modifier.size(24.dp))
    }
}
