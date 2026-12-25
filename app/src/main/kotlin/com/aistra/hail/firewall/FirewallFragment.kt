package com.aistra.hail.firewall

import dev.pranav.appintro.motion.springClickable

import dev.pranav.appintro.motion.SpringCheckbox
import dev.pranav.appintro.motion.SpringFilledTonalButton
import dev.pranav.appintro.motion.SpringFilterChip
import dev.pranav.appintro.motion.SpringIconButton
import dev.pranav.appintro.motion.SpringTextButton
import dev.pranav.appintro.motion.springToggleable

import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.aistra.hail.ui.theme.LocalFrostGlass
import com.aistra.hail.ui.theme.frostGlassPanel

import com.aistra.hail.ui.theme.frostPageColor

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.Checklist

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import com.aistra.hail.R
import com.aistra.hail.app.AppInfo
import com.aistra.hail.app.HailData
import com.aistra.hail.ui.main.FrostCollapsingColumn
import com.aistra.hail.ui.main.MainActivity
import com.aistra.hail.ui.main.frostComposeSwipe
import com.aistra.hail.ui.main.frostBottomContentSpace
import com.aistra.hail.ui.main.frostFadeDistance
import com.aistra.hail.ui.main.frostTopScrollFade
import com.aistra.hail.ui.theme.AppTheme
import com.aistra.hail.utils.CatalogIcon
import com.aistra.hail.utils.CatalogSnapshot
import com.aistra.hail.utils.ProjectionCache
import com.aistra.hail.ui.main.frostProjection
import com.aistra.hail.utils.InstalledAppsRepository
import com.aistra.hail.app.AppManager
import com.aistra.hail.utils.HPackages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.clip
import com.aistra.hail.ui.motion.FrostMotion
import com.aistra.hail.ui.motion.frostSpringPress

internal val firewallHeadFont = FontFamily(Font(R.font.nunito_head, FontWeight.ExtraBold))

class FirewallFragment : com.aistra.hail.ui.main.FrostMotionFragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): ComposeView {
        val host = requireActivity() as MainActivity
        return ComposeView(requireContext()).apply {
            id = R.id.frost_firewall_compose
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { AppTheme { Screen(host) } }
        }
    }

    @Immutable
    private data class AppRule(val info: CatalogIcon, val name: String, val system: Boolean,
                               val internet: Boolean, val protected: Boolean, val frozen: Boolean)
    private data class FirewallKey(val snapshot: CatalogSnapshot?, val own: String, val managed: Set<String>,
        val mode: String, val rules: Map<String, Int>, val query: String, val kind: Int,
        val internetOnly: Boolean, val ruleFilter: Int)
    private data class FirewallRows(val rows: List<AppRule>, val editable: List<String>, val editableSet: Set<String>)
    private companion object {
        val projections = ProjectionCache<FirewallKey, FirewallRows>(3)
    }

    private suspend fun project(key: FirewallKey): FirewallRows {
        val rows = key.snapshot?.entries.orEmpty().mapNotNull { entry ->
            coroutineContext.ensureActive()
            val pkg = entry.info.packageName
            if (pkg == key.own || !safePackageName.matches(pkg) || !entry.installed) return@mapNotNull null
            val denied = (key.rules[pkg] ?: 0) != 0
            if ((key.kind != 0 && entry.system != (key.kind == 2)) ||
                (key.internetOnly && !entry.internet) || (key.ruleFilter != 0 && denied != (key.ruleFilter == 2)) ||
                (!entry.name.contains(key.query, true) && !pkg.contains(key.query, true))) return@mapNotNull null
            AppRule(entry.icon, entry.name, entry.system, entry.internet, !entry.dedicatedUid,
                pkg in key.managed && entry.frozenIn(key.mode))
        }
        val editable = rows.filter { !it.protected && it.internet }.map { it.info.packageName }
        return FirewallRows(rows, editable, editable.toHashSet())
    }

    @Composable
    private fun Screen(host: MainActivity) {
        val context = LocalContext.current
        var config by remember { mutableStateOf(FirewallPrefs.policy(context)) }
        var writeFailed by remember { mutableStateOf(false) }
        val mode by FirewallPrefs.mode.collectAsStateWithLifecycle()
        val revision by FirewallPrefs.policyChanges.collectAsStateWithLifecycle()
        LaunchedEffect(revision) { config = FirewallPrefs.policy(context) }
        val catalog by InstalledAppsRepository.snapshots.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { InstalledAppsRepository.start(context) }
        val managed = remember { HailData.checkedList.mapTo(hashSetOf()) { it.packageName } }
        val workingMode = HailData.workingMode
        val eligible = catalog?.takeIf { it.networkReady }
        var query by rememberSaveable { mutableStateOf("") }
        var searchOpen by rememberSaveable { mutableStateOf(false) }
        var focusRequested by remember { mutableStateOf(false) }
        var selectMode by rememberSaveable { mutableStateOf(false) }
        var selected by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
        var batchDialog by rememberSaveable { mutableStateOf(false) }
        var resultText by remember { mutableStateOf<String?>(null) }
        var kind by rememberSaveable { mutableIntStateOf(0) }
        var internetOnly by rememberSaveable { mutableStateOf(true) }
        var ruleFilter by rememberSaveable { mutableIntStateOf(0) }
        val projectionKey = FirewallKey(eligible, context.packageName, managed, workingMode, config.rules,
            query, kind, internetOnly, ruleFilter)
        val projection = frostProjection(projectionKey, projections, ::project) { old, incoming ->
            old.snapshot != null && incoming.snapshot != null && old.copy(snapshot = incoming.snapshot) == incoming
        }
        val filtered = projection.value?.rows.orEmpty()
        val visibleEligible = projection.value?.editable.orEmpty()
        val visibleEligibleSet = projection.value?.editableSet.orEmpty()
        val ready = projection.current && eligible != null
        val activeSelection = remember(selected, visibleEligibleSet) { selected.filter { it in visibleEligibleSet } }
        fun toggle(pkg: String) {
            if (ready && pkg in visibleEligibleSet) {
                selected = ArrayList(if (pkg in activeSelection) activeSelection - pkg else activeSelection + pkg)
            }
        }
        fun stopSelecting() {
            selectMode = false
            batchDialog = false
            selected = arrayListOf()
        }
        LaunchedEffect(visibleEligible, ready) {
            if (ready) selected = ArrayList(activeSelection)
            else if (batchDialog) batchDialog = false
        }
        androidx.activity.compose.BackHandler(selectMode && !batchDialog, onBack = ::stopSelecting)
        val lazy = rememberLazyListState()
        val c = MaterialTheme.colorScheme
        val focus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        val onNow = config.enabled && mode in setOf(FirewallMode.SHIZUKU, FirewallMode.VPN,
            FirewallMode.VPN_WITH_STALE_RULES, FirewallMode.NO_RULES)
        LaunchedEffect(Unit) {
            if (config.enabled && FirewallPrefs.mode.value == FirewallMode.OFF) FirewallPrefs.request(context)
        }
        LaunchedEffect(searchOpen, focusRequested) {
            if (searchOpen && focusRequested) { focus.requestFocus(); keyboard?.show(); focusRequested = false }
        }
        Surface(
            modifier = Modifier.fillMaxSize().frostComposeSwipe(host, R.id.nav_firewall, enabled = !batchDialog),
            color = frostPageColor(), contentColor = c.onBackground,
        ) {
            FrostCollapsingColumn(Modifier.fillMaxSize().imePadding(), pinned = searchOpen || selectMode, header = {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Shield, null, tint = c.primary, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.app_name), color = c.onBackground,
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = firewallHeadFont, fontWeight = FontWeight.ExtraBold),
                        modifier = Modifier.weight(1f))
                    SpringIconButton(onClick = {
                        searchOpen = !searchOpen
                        if (searchOpen) focusRequested = true else query = ""
                    }) {
                        Icon(Icons.Outlined.Search, stringResource(R.string.hail_fw_search), tint = c.onBackground)
                    }
                    SpringIconButton(onClick = { if (selectMode) stopSelecting() else selectMode = true }) {
                        Icon(Icons.Outlined.Checklist,
                            stringResource(if (selectMode) R.string.suite_done_selecting else R.string.suite_select_apps), tint = c.onBackground)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 5.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.hail_fw_title), Modifier.semantics { heading() },
                            color = c.onBackground, maxLines = 2, style = MaterialTheme.typography.headlineLarge.copy(
                                fontFamily = firewallHeadFont, fontWeight = FontWeight.ExtraBold))
                        Text(stringResource(if (writeFailed) R.string.hail_fw_write_error else mode.label),
                            color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                    Surface(color = if (onNow) c.tertiaryContainer else c.errorContainer,
                        contentColor = if (onNow) c.onTertiaryContainer else c.onErrorContainer, shape = RoundedCornerShape(50)) {
                        Text(stringResource(if (onNow) R.string.hail_fw_badge_on else if (config.enabled)
                            R.string.hail_fw_badge_wait else R.string.hail_fw_badge_off),
                            Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    if (!config.enabled && !selectMode) SpringTextButton(onClick = {
                        (requireActivity() as com.aistra.hail.ui.main.MainActivity).openSettingsTab()
                    }) { Text(stringResource(R.string.title_settings)) }
                }
                if (!selectMode) Row(
                    Modifier.padding(start = 18.dp, end = 18.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Outlined.Public, null, tint = c.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.hail_fw_all_networks_hint), color = c.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium)
                }
                if (searchOpen) OutlinedTextField(value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).focusRequester(focus),
                    singleLine = true, label = { Text(stringResource(R.string.hail_fw_search)) },
                    shape = RoundedCornerShape(25.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    item { SpringFilterChip(kind == 0, { kind = 0 }, { Text(stringResource(R.string.hail_fw_all_short)) }) }
                    item { SpringFilterChip(kind == 1, { kind = 1 }, { Text(stringResource(R.string.hail_fw_user)) }) }
                    item { SpringFilterChip(kind == 2, { kind = 2 }, { Text(stringResource(R.string.hail_fw_system)) }) }
                    item { SpringFilterChip(internetOnly, { internetOnly = !internetOnly }, { Text(stringResource(R.string.hail_fw_internet)) }) }
                    item { SpringFilterChip(ruleFilter == 1, { ruleFilter = if (ruleFilter == 1) 0 else 1 }, { Text(stringResource(R.string.hail_fw_allowed)) }) }
                    item { SpringFilterChip(ruleFilter == 2, { ruleFilter = if (ruleFilter == 2) 0 else 2 }, { Text(stringResource(R.string.hail_fw_blocked)) }) }
                }
                if (selectMode) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Text(stringResource(R.string.suite_selected_count, activeSelection.size),
                            style = MaterialTheme.typography.titleMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SpringTextButton(onClick = {
                                selected = if (activeSelection.size == visibleEligible.size) arrayListOf()
                                    else ArrayList(visibleEligible)
                            }, enabled = ready && visibleEligible.isNotEmpty()) {
                                Text(stringResource(if (activeSelection.size == visibleEligible.size && activeSelection.isNotEmpty())
                                    R.string.suite_clear_selection else R.string.suite_select_visible))
                            }
                            SpringFilledTonalButton(onClick = { batchDialog = true }, enabled = ready && activeSelection.isNotEmpty()) {
                                Text(stringResource(R.string.suite_apply_rules))
                            }
                        }
                    }
                }
                resultText?.let {
                    Text(it, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
                }
            }) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().frostTopScrollFade { lazy.frostFadeDistance() },
                    state = lazy, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp + frostBottomContentSpace()),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (!ready && filtered.isEmpty()) item { CircularProgressIndicator(Modifier.size(30.dp)) }
                    else if (filtered.isEmpty()) item { Text(stringResource(R.string.hail_fw_empty), color = c.onSurfaceVariant) }
                    items(filtered, key = { it.info.packageName }, contentType = { "firewall_app" }) { app ->
                        val mask = config.rules[app.info.packageName] ?: 0
                        AppLine(app, mask, selectMode = selectMode, selected = app.info.packageName in activeSelection, interactive = ready,
                            onSelect = { toggle(app.info.packageName) }) { rule ->
                            writeFailed = !FirewallPrefs.toggleRule(context, app.info.packageName, rule)
                            if (!writeFailed) config = FirewallPrefs.policy(context)
                        }
                    }
                }
            }
        }
        if (batchDialog && ready && activeSelection.isNotEmpty()) FirewallBatchDialog(
            count = activeSelection.size,
            onDismiss = { batchDialog = false },
            apply = { mask, block ->
                val result = FirewallPrefs.setRules(context, activeSelection, mask, block)
                writeFailed = !result.saved
                resultText = if (!result.saved) null else if (result.eligible == 0)
                    context.getString(R.string.suite_no_eligible)
                else context.getString(R.string.suite_firewall_batch_result, result.changed, result.skipped)
                if (result.saved) {
                    config = FirewallPrefs.policy(context)
                    stopSelecting()
                } else batchDialog = false
            }
        )
    }

    @Composable
    private fun AppLine(app: AppRule, mask: Int, selectMode: Boolean, selected: Boolean, interactive: Boolean, onSelect: () -> Unit, change: (Int) -> Unit) {
        val context = LocalContext.current
        val pixels = with(LocalDensity.current) { 40.dp.roundToPx() }
        val icon by produceState<android.graphics.Bitmap?>(app.info.peek(pixels), app.info, pixels) {
            value = try { app.info.load(context, pixels) }
            catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        }
        val c = MaterialTheme.colorScheme
        val size = LocalDensity.current.fontScale
        val canChange = interactive && !app.protected && app.internet
        val glass = LocalFrostGlass.current
        val row = if (glass) Modifier.frostGlassPanel(RoundedCornerShape(16.dp)).padding(horizontal = 8.dp) else Modifier
        Column(Modifier.fillMaxWidth().heightIn(min = 66.dp).then(row).padding(vertical = 3.dp)) {
            Row(
                modifier = if (selectMode) Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .springToggleable(selected, enabled = canChange, role = Role.Checkbox, onValueChange = { onSelect() })
                    else Modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (selectMode) SpringCheckbox(checked = selected, onCheckedChange = null, enabled = canChange)
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    icon?.let { Image(it.asImageBitmap(), null, Modifier.size(38.dp)) }
                }
                Column(Modifier.weight(1f).heightIn(min = 48.dp)
                    .then(if (!selectMode) Modifier.springClickable {
                        (requireActivity() as com.aistra.hail.ui.main.MainActivity).openSuiteApp(app.info.packageName)
                    } else Modifier)
                    .padding(end = 2.dp), verticalArrangement = Arrangement.Center) {
                    Text(app.name, color = c.onBackground, style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold), maxLines = if (size > 1.3f) 2 else 1, overflow = TextOverflow.Ellipsis)
                    Text(app.info.packageName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = c.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    if (app.frozen || app.protected) {
                        Text(stringResource(if (app.frozen) R.string.hail_fw_frozen else R.string.hail_fw_protected),
                            color = c.onSurfaceVariant, style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 3.dp)
                                .border(1.dp, c.outline, RoundedCornerShape(50))
                                .padding(horizontal = 5.dp, vertical = 1.dp))
                    }
                }
                if (!selectMode && size <= 1.3f) NetworkControls(app.name, mask, canChange, change)
            }
            if (!selectMode && size > 1.3f) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                NetworkControls(app.name, mask, canChange, change)
            }
        }
    }

    @Composable
    private fun NetworkControls(app: String, mask: Int, enabled: Boolean, change: (Int) -> Unit) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            NetButton(app, R.string.hail_fw_wifi, Icons.Outlined.Wifi, ruleState(mask, WIFI_RULE), enabled) { change(WIFI_RULE) }
            NetButton(app, R.string.hail_fw_mobile, Icons.Outlined.SignalCellularAlt, ruleState(mask, MOBILE_RULE), enabled) { change(MOBILE_RULE) }
            NetButton(app, R.string.hail_fw_all_networks, Icons.Outlined.Public, ruleState(mask, ALL_NETWORK_RULES), enabled) { change(ALL_NETWORK_RULES) }
        }
    }

    @Composable
    private fun NetButton(app: String, name: Int, symbol: ImageVector, state: ToggleableState, enabled: Boolean, click: () -> Unit) {
        val denied = state == ToggleableState.On
        val partial = state == ToggleableState.Indeterminate
        val c = MaterialTheme.colorScheme
        val tint = when { !enabled -> c.onSurfaceVariant; denied -> androidx.compose.ui.graphics.Color(0xFFFFF5F5); partial -> c.onSecondaryContainer; else -> c.onTertiaryContainer }
        val fill = when { !enabled -> c.surfaceContainer; denied -> androidx.compose.ui.graphics.Color(0xFF990E15); partial -> c.secondaryContainer; else -> c.tertiaryContainer }
        val desc = stringResource(R.string.hail_fw_network_semantics, app, stringResource(name),
            stringResource(when {
                denied -> R.string.hail_fw_blocked
                partial -> R.string.hail_fw_partially_blocked
                else -> R.string.hail_fw_allowed
            }))
        val press = remember { MutableInteractionSource() }
        val shape = RoundedCornerShape(15.dp)
        Surface(
            color = fill, contentColor = tint, shape = shape,
            modifier = Modifier.size(48.dp).semantics { contentDescription = desc }.frostSpringPress(press, FrostMotion.ICON_SCALE).clip(shape)
                .triStateToggleable(state = state, enabled = enabled, role = Role.Checkbox, interactionSource = press, indication = androidx.compose.material3.ripple(), onClick = click),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(symbol, null, tint = tint, modifier = Modifier.size(22.dp))
                if (denied) Canvas(Modifier.size(22.dp)) {
                    val start = Offset(size.width * .08f, size.height * .88f)
                    val end = Offset(size.width * .92f, size.height * .12f)
                    drawLine(fill, start, end, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(tint, start, end, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                } else if (partial) Canvas(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(width = 8.dp, height = 2.dp)) {
                    drawLine(tint, Offset(0f, center.y), Offset(size.width, center.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                }
            }
        }
    }
}
