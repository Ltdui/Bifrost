package com.aistra.hail.ui.apps

import dev.pranav.appintro.motion.SpringIconButton
import dev.pranav.appintro.motion.SpringTextButton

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
    val query: String = "",
    val searchOpen: Boolean = false,
    val mode: FrostAppsMode = FrostAppsMode.Browse,
    val kind: FreezeKind = FreezeKind.User,
    val state: FreezeState = FreezeState.All,
    val selected: Int = 0,
    val selectionEnabled: Boolean = false,
    val hasShown: Boolean = false,
    val shownSelected: Boolean = false,
    val firewallLabel: Int = R.string.hail_fw_off,
    val lockConfigured: Boolean = false,
    val lockReady: Boolean = false,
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
    onSettings: () -> Unit,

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
                    Icon(painterResource(R.drawable.ic_board_grid), null, tint = c.primary, modifier = Modifier.size(24.dp))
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
                    Text(stringResource(R.string.title_apps),
                        Modifier.weight(1f).semantics { heading() }, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = firewallHeadFont, fontWeight = FontWeight.ExtraBold))
                    if (state.mode == FrostAppsMode.Browse) {
                        // Align the three legend icons with the fixed 48dp row controls.
                        UnifiedColumnIcons()
                    } else if (selecting) {
                        BatchFeatureIcons(enabled = state.selected > 0, onAction = { feature ->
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
            if (state.mode == FrostAppsMode.Browse) {
                if (!state.searchOpen) Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.unified_fw_status, stringResource(state.firewallLabel)),
                            style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (!state.lockReady) Text(stringResource(if (state.lockConfigured) R.string.unified_lock_paused else R.string.unified_lock_setup),
                            style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    }
                    SpringTextButton(onSettings) { Text(stringResource(R.string.title_settings)) }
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


// Legend, not duplicate actions. The actual controls remain in each app row.
@Composable
private fun UnifiedColumnIcons() {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(48.dp).height(34.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_round_frozen), stringResource(R.string.suite_freeze),
                Modifier.size(22.dp), tint = color)
        }
        Box(Modifier.width(48.dp).height(34.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_frost_app_lock), stringResource(R.string.frost_app_lock),
                Modifier.size(22.dp), tint = color)
        }
        Box(Modifier.width(48.dp).height(34.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_frost_firewall), stringResource(R.string.hail_fw_title),
                Modifier.size(22.dp), tint = color)
        }
    }
}

/** The same three 48dp slots as the browse legend, now real batch actions. */
@Composable
private fun BatchFeatureIcons(enabled: Boolean, onAction: (UnifiedFeature) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SpringIconButton(onClick = { onAction(UnifiedFeature.Freeze) }, enabled = enabled, modifier = Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_round_frozen), stringResource(R.string.unified_batch_freeze), Modifier.size(24.dp))
        }
        SpringIconButton(onClick = { onAction(UnifiedFeature.Lock) }, enabled = enabled, modifier = Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_frost_app_lock), stringResource(R.string.unified_batch_lock), Modifier.size(24.dp))
        }
        SpringIconButton(onClick = { onAction(UnifiedFeature.Network) }, enabled = enabled, modifier = Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_frost_firewall), stringResource(R.string.unified_batch_network), Modifier.size(24.dp))
        }
    }
}
