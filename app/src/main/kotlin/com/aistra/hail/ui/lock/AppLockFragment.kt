package com.aistra.hail.ui.lock

import dev.pranav.appintro.motion.SpringCheckbox
import dev.pranav.appintro.motion.SpringFilledTonalButton
import dev.pranav.appintro.motion.SpringFilterChip
import dev.pranav.appintro.motion.SpringIconButton
import dev.pranav.appintro.motion.SpringOutlinedButton
import dev.pranav.appintro.motion.SpringSwitch
import dev.pranav.appintro.motion.SpringTextButton

import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.aistra.hail.ui.theme.LocalFrostGlass
import com.aistra.hail.ui.theme.frostGlassPanel

import com.aistra.hail.ui.theme.frostPageColor

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import com.aistra.hail.R
import com.aistra.hail.firewall.firewallHeadFont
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
import com.aistra.hail.utils.HPackages
import dev.pranav.applock.AppLockApplication
import dev.pranav.applock.MainActivity as AppLockActivity
import dev.pranav.applock.SingleAppLockActivity
import dev.pranav.applock.SuiteLockTools
import dev.pranav.applock.data.repository.AppLockRepository
import dev.pranav.applock.data.repository.BackendImplementation
import dev.pranav.applock.ui.components.AppLockCredentialDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.clip
import com.aistra.hail.ui.motion.FrostMotion
import com.aistra.hail.ui.motion.frostSpringPress

class AppLockFragment : com.aistra.hail.ui.main.FrostMotionFragment() {
    private var route by mutableStateOf<LockRoute>(LockRoute.Hidden)
    private var epoch by mutableIntStateOf(0)
    private var editorActive by mutableStateOf(false)

    private val repo: AppLockRepository
        get() = (requireActivity().application as AppLockApplication).appLockRepository

    private fun isConfigured() = repo.getPassword() != null || repo.getPattern() != null

    // A Fragment reaches STARTED before its entering special effect completes.
    // Prepare only the management presentation here; authorization and writes
    // still require RESUMED, a live epoch and the existing credential dialog.
    private fun preparePresentation(configured: Boolean) {
        epoch++
        route = if (configured) LockRoute.Rules(epoch) else LockRoute.Setup
    }

    override fun onStart() {
        super.onStart()
        if (route == LockRoute.Hidden) preparePresentation(isConfigured())
    }

    override fun onResume() {
        super.onResume()
        val configured = isConfigured()
        // Re-check live configuration on resume; no reinitialization of an
        // already prepared list unless configuration actually changed.
        if (route == LockRoute.Hidden || configured != (route is LockRoute.Rules))
            preparePresentation(configured)
        editorActive = true
        if (configured) repo.autoBackend.reconcile(foregroundRetry = true)
    }

    override fun onPause() {
        // Discard selection and prevent writes from stale dialogs after leaving the tab.
        editorActive = false
        epoch++
        route = LockRoute.Hidden
        super.onPause()
    }

    override fun onStop() {
        // Also clear a prepared route that was interrupted before RESUMED.
        if (route != LockRoute.Hidden) {
            editorActive = false
            epoch++
            route = LockRoute.Hidden
        }
        super.onStop()
    }

    private fun updateRules(token: Int, packages: Set<String>, requireLock: Boolean): Int? {
        if (!editorActive || !isResumed || epoch != token || route != LockRoute.Rules(token) || !isConfigured()) return null
        val ctx = requireContext()
        val locked = repo.getLockedApps()
        val targets = if (requireLock) {
            val keyboards = inputMethods(ctx)
            (packages - locked).filterTo(mutableSetOf()) {
                it !in keyboards && SingleAppLockActivity.isEligible(ctx, it)
            }
        } else packages.intersect(locked)
        if (targets.isEmpty()) return 0
        if (requireLock) repo.addMultipleLockedApps(targets) else SuiteLockTools.removeRules(ctx, targets)
        repo.autoBackend.reconcile(foregroundRetry = true)
        return targets.size
    }

    private fun openSetup() {
        if (!isResumed || !editorActive) return
        val ctx = requireContext()
        startActivity(AppLockActivity.setupIntent(ctx))
    }

    private fun openSettings() {
        if (!isResumed || !editorActive) return
        (activity as? MainActivity)?.openSettingsTab()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): ComposeView {
        val host = requireActivity() as MainActivity
        return ComposeView(requireContext()).apply {
            id = R.id.frost_lock_compose
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppTheme {
                    val clearanceDp = frostBottomContentSpace()
                    val presentationState = rememberSaveableStateHolder()
                    Surface(color = frostPageColor(), contentColor = MaterialTheme.colorScheme.onBackground, modifier = Modifier.fillMaxSize()) {
                        // The scrolling header carries the top system inset (same as Firewall).
                        Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
                            Column(Modifier.widthIn(max = 700.dp).fillMaxSize()) {
                                when (val stage = route) {
                                    LockRoute.Hidden -> LockHeader(Modifier.padding(18.dp))
                                    LockRoute.Setup -> {
                                        val setupScroll = rememberLazyListState()
                                        FrostCollapsingColumn(Modifier.fillMaxSize(), header = { LockBrandBar() }) {
                                        LazyColumn(
                                            state = setupScroll,
                                            modifier = Modifier.weight(1f).fillMaxWidth()
                                                .frostComposeSwipe(host, R.id.nav_app_lock)
                                                .frostTopScrollFade { setupScroll.frostFadeDistance() },
                                            contentPadding = PaddingValues(18.dp, 5.dp, 18.dp, 16.dp + clearanceDp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            item { LockHeader() }
                                            item { Text(stringResource(R.string.frost_lock_choose)) }
                                            item {
                                                SpringFilledTonalButton(::openSetup, Modifier.heightIn(min = 48.dp)) {
                                                    Text(stringResource(R.string.frost_lock_start))
                                                }
                                            }
                                            item { Text(stringResource(R.string.frost_lock_permission), style = MaterialTheme.typography.bodyMedium) }
                                        }
                                        }
                                    }
                                    is LockRoute.Rules -> presentationState.SaveableStateProvider("lockRulesPresentation") {
                                        LockRules(
                                            host = host,
                                            epoch = stage.epoch,
                                            editorActive = editorActive,
                                            repo = repo,
                                            bottom = clearanceDp,
                                            openSettings = ::openSettings,
                                            update = { packages, requireLock ->
                                                updateRules(stage.epoch, packages, requireLock)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private sealed interface LockRoute {
    data object Hidden : LockRoute
    data object Setup : LockRoute
    data class Rules(val epoch: Int) : LockRoute
}

@Composable
private fun LockHeader(modifier: Modifier = Modifier) {
    Text(stringResource(R.string.frost_app_lock), modifier.semantics { heading() },
        color = MaterialTheme.colorScheme.onBackground, maxLines = 2,
        style = MaterialTheme.typography.headlineLarge.copy(
            fontFamily = firewallHeadFont, fontWeight = FontWeight.ExtraBold))
}

@Composable
private fun LockBrandBar(
    searchOpen: Boolean = false,
    selecting: Boolean = false,
    selectionEnabled: Boolean = false,
    onSearch: (() -> Unit)? = null,
    onSelect: (() -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_frost_app_lock), null,
            tint = c.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.app_name), color = c.onBackground,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = firewallHeadFont, fontWeight = FontWeight.ExtraBold),
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        onSearch?.let {
            SpringIconButton(onClick = it) {
                Icon(if (searchOpen) Icons.Outlined.Close else Icons.Outlined.Search,
                    stringResource(if (searchOpen) R.string.suite_lock_tab_close_search
                        else R.string.suite_lock_tab_search), tint = c.onBackground)
            }
        }
        onSelect?.let {
            SpringIconButton(onClick = it, enabled = selectionEnabled || selecting) {
                Icon(Icons.Outlined.Checklist,
                    stringResource(if (selecting) R.string.suite_lock_tab_done_selecting
                        else R.string.suite_lock_tab_select))
            }
        }
    }
}

private enum class LockAppKind { All, User, System }
private enum class LockRuleFilter { All, Locked, Unlocked }

@Immutable
private data class LockApp(val pkg: String, val label: String, val info: CatalogIcon?, val system: Boolean)
private data class LockProjectionKey(val catalog: CatalogSnapshot?, val own: String, val locked: Set<String>,
    val query: String, val kind: LockAppKind, val ruleFilter: LockRuleFilter)
private data class LockRows(val rows: List<LockApp>, val shown: Set<String>, val hasAny: Boolean)
private val lockProjections = ProjectionCache<LockProjectionKey, LockRows>(3)
private suspend fun projectLockRows(key: LockProjectionKey): LockRows {
    val snapshot = key.catalog ?: return LockRows(emptyList(), emptySet(), false)
    val installed = snapshot.entries.mapNotNull { entry ->
        coroutineContext.ensureActive()
        val pkg = entry.info.packageName
        if (pkg == key.own || !entry.installed ||
            pkg in dev.pranav.applock.services.AppLockConstants.EXCLUDED_APPS || pkg in snapshot.keyboards) null
        else LockApp(pkg, entry.name, entry.icon, entry.system)
    }
    val indexed = installed.mapTo(hashSetOf()) { it.pkg }
    val apps = installed + (key.locked - indexed).sorted().map { LockApp(it, it, null, false) }
    val search = key.query.trim()
    val rows = apps.filter {
        coroutineContext.ensureActive()
        val selectedForLock = it.pkg in key.locked
        val matchesKind = when (key.kind) {
            LockAppKind.All -> true
            LockAppKind.User -> it.info != null && !it.system
            LockAppKind.System -> it.info != null && it.system
        }
        val matchesLock = when (key.ruleFilter) {
            LockRuleFilter.All -> true
            LockRuleFilter.Locked -> selectedForLock
            LockRuleFilter.Unlocked -> !selectedForLock
        }
        matchesKind && matchesLock && (search.isEmpty() || it.label.contains(search, true) || it.pkg.contains(search, true))
    }
    return LockRows(rows, rows.mapTo(hashSetOf()) { it.pkg }, apps.isNotEmpty())
}
private data class PendingLock(val packages: Set<String>, val requireLock: Boolean)

@Composable
private fun LockRules(
    host: MainActivity,
    epoch: Int,
    editorActive: Boolean,
    repo: AppLockRepository,
    bottom: androidx.compose.ui.unit.Dp,
    openSettings: () -> Unit,
    update: (Set<String>, Boolean) -> Int?,
) {
    val ctx = LocalContext.current
    val catalog by InstalledAppsRepository.snapshots.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { InstalledAppsRepository.start(ctx) }
    var locked by remember(epoch) { mutableStateOf(repo.getLockedApps()) }
    val protectionOn = remember(epoch) { repo.isProtectEnabled() }
    val auto by repo.autoBackend.status.collectAsStateWithLifecycle()
    val autoWaiting = repo.getBackendImplementation() == BackendImplementation.AUTO && auto.active == null
    val showModeBanner = !protectionOn || autoWaiting
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var focusRequested by remember(epoch) { mutableStateOf(false) }
    var kind by rememberSaveable { mutableStateOf(LockAppKind.All) }
    var ruleFilter by rememberSaveable { mutableStateOf(LockRuleFilter.All) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var selecting by remember(epoch) { mutableStateOf(false) }
    var selection by remember(epoch) { mutableStateOf(emptySet<String>()) }
    var confirmation by remember(epoch) { mutableStateOf<PendingLock?>(null) }
    var updated by remember(epoch) { mutableStateOf<Int?>(null) }
    val noticeHost = remember(epoch) { SnackbarHostState() }
    val changedText = updated?.let {
        if (it == 0) stringResource(R.string.suite_lock_tab_no_change)
        else stringResource(R.string.suite_lock_tab_changed, it)
    }
    LaunchedEffect(changedText, epoch) {
        changedText?.let { noticeHost.showSnackbar(it) }
        updated = null
    }

    val projection = frostProjection(LockProjectionKey(catalog, ctx.packageName, locked, query, kind, ruleFilter),
        lockProjections, ::projectLockRows) { old, incoming ->
        old.catalog != null && incoming.catalog != null && old.copy(catalog = incoming.catalog) == incoming
    }
    val filtered = projection.value?.rows.orEmpty()
    val ready = projection.current && catalog != null
    fun closeSearch() {
        focusManager.clearFocus()
        keyboard?.hide()
        searchOpen = false
        query = ""
    }

    LaunchedEffect(editorActive, searchOpen, focusRequested) {
        if (editorActive && searchOpen && focusRequested) {
            focus.requestFocus()
            keyboard?.show()
            focusRequested = false
        }
    }

    fun leaveSelection() {
        confirmation = null
        selection = emptySet()
        selecting = false
    }

    fun apply(change: PendingLock) {
        if (!editorActive) return
        updated = update(change.packages, change.requireLock)
        locked = repo.getLockedApps()
        leaveSelection()
    }

    BackHandler(editorActive && (selecting || searchOpen) && confirmation == null) {
        if (selecting) leaveSelection() else closeSearch()
    }

    val lazy = rememberLazyListState()
    val validShown = projection.value?.shown.orEmpty()
    BoxWithConstraints(
        Modifier.fillMaxSize().frostComposeSwipe(host, R.id.nav_app_lock, enabled = confirmation == null && editorActive),
    ) {
        val hideLargeTitle = searchOpen && maxHeight < 280.dp
        FrostCollapsingColumn(Modifier.fillMaxSize(), pinned = searchOpen || selecting || confirmation != null, header = {
            LockBrandBar(
                searchOpen = searchOpen,
                selecting = selecting,
                selectionEnabled = ready && projection.value?.hasAny == true,
                onSearch = { if (editorActive) { if (searchOpen) closeSearch() else { searchOpen = true; focusRequested = true } } },
                onSelect = {
                    if (!editorActive) Unit
                    else if (selecting) leaveSelection()
                    else {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        selecting = true
                    }
                },
            )
            if (!hideLargeTitle) {
                LockHeader(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 5.dp, bottom = 7.dp))
            }
            if (searchOpen) {
                OutlinedTextField(query, { query = it }, label = { Text(stringResource(R.string.suite_lock_tab_search)) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).focusRequester(focus),
                    singleLine = true, shape = RoundedCornerShape(25.dp))
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                item { SpringFilterChip(kind == LockAppKind.All, { kind = LockAppKind.All },
                    { Text(stringResource(R.string.suite_lock_tab_all)) }) }
                item { SpringFilterChip(kind == LockAppKind.User, { kind = LockAppKind.User },
                    { Text(stringResource(R.string.suite_lock_tab_user)) }) }
                item { SpringFilterChip(kind == LockAppKind.System, { kind = LockAppKind.System },
                    { Text(stringResource(R.string.suite_lock_tab_system)) }) }
                item { SpringFilterChip(ruleFilter == LockRuleFilter.Locked,
                    { ruleFilter = if (ruleFilter == LockRuleFilter.Locked) LockRuleFilter.All else LockRuleFilter.Locked },
                    { Text(stringResource(R.string.suite_lock_tab_locked)) }) }
                item { SpringFilterChip(ruleFilter == LockRuleFilter.Unlocked,
                    { ruleFilter = if (ruleFilter == LockRuleFilter.Unlocked) LockRuleFilter.All else LockRuleFilter.Unlocked },
                    { Text(stringResource(R.string.suite_lock_tab_not_locked)) }) }
            }
            if (selecting) {
                Text(stringResource(R.string.suite_lock_tab_selection_count, selection.size),
                    modifier = Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        SpringOutlinedButton(onClick = { selection += validShown },
                            modifier = Modifier.heightIn(min = 48.dp),
                            enabled = ready && validShown.any { it !in selection }) {
                            Text(stringResource(R.string.suite_lock_tab_select_shown))
                        }
                    }
                    item {
                        SpringFilledTonalButton(onClick = { confirmation = PendingLock(selection - locked, true) },
                            modifier = Modifier.heightIn(min = 48.dp), enabled = ready && selection.any { it !in locked }) {
                            Text(stringResource(R.string.suite_lock_tab_lock_selected))
                        }
                    }
                    item {
                        SpringFilledTonalButton(onClick = { confirmation = PendingLock(selection.intersect(locked), false) },
                            modifier = Modifier.heightIn(min = 48.dp), enabled = ready && selection.any { it in locked }) {
                            Text(stringResource(R.string.suite_lock_tab_unlock_selected))
                        }
                    }
                    item {
                        SpringOutlinedButton(onClick = { selection = emptySet() },
                            modifier = Modifier.heightIn(min = 48.dp), enabled = selection.isNotEmpty()) {
                            Text(stringResource(R.string.suite_lock_tab_clear_selection))
                        }
                    }
                }
            }
        }) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().frostTopScrollFade { lazy.frostFadeDistance() },
                state = lazy,
                contentPadding = PaddingValues(16.dp, 5.dp, 16.dp, 16.dp + bottom),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (showModeBanner) item("lock-status") {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(stringResource(if (!protectionOn) R.string.suite_lock_tab_paused else R.string.suite_lock_tab_auto_waiting),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            SpringTextButton(onClick = openSettings) { Text(stringResource(R.string.suite_lock_tab_settings)) }
                        }
                    }
                }
                if (!ready && filtered.isEmpty()) {
                    item("lock-loading") { CircularProgressIndicator(Modifier.padding(8.dp).size(28.dp)) }
                } else if (filtered.isEmpty()) {
                    item("lock-empty") {
                        Text(stringResource(R.string.suite_lock_tab_empty), Modifier.padding(top = 10.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(filtered, key = { "locked-${it.pkg}" }, contentType = { "lock_app" }) { app ->
                        LockAppRow(app = app, locked = app.pkg in locked, selecting = selecting,
                            selected = app.pkg in selection, interactive = ready,
                            onChange = { next ->
                                if (!editorActive) return@LockAppRow
                                if (selecting) {
                                    selection = if (next) selection + app.pkg else selection - app.pkg
                                } else {
                                    confirmation = PendingLock(setOf(app.pkg), next)
                                }
                            })
                    }
                }
            }
        }
        SnackbarHost(noticeHost, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom))
    }

    confirmation?.takeIf { editorActive }?.let { change ->
        key(change) {
            AppLockCredentialDialog(
                repository = repo,
                title = stringResource(R.string.suite_lock_tab_confirm),
                message = stringResource(if (change.requireLock) R.string.suite_lock_tab_lock_confirm
                    else R.string.suite_lock_tab_unlock_confirm, change.packages.size),
                onDismiss = { confirmation = null },
                onVerified = {
                    if (confirmation === change) {
                        confirmation = null
                        apply(change)
                    }
                }
            )
        }
    }
}

@Composable
private fun LockAppRow(
    app: LockApp,
    locked: Boolean,
    selecting: Boolean,
    selected: Boolean,
    interactive: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val ctx = LocalContext.current
    val pixels = with(LocalDensity.current) { 36.dp.roundToPx() }
    val icon by produceState<android.graphics.Bitmap?>(app.info?.peek(pixels), app.info, pixels) {
        val info = app.info ?: return@produceState
        value = try { info.load(ctx, pixels) }
        catch (e: CancellationException) { throw e } catch (_: Exception) { null }
    }
    val shape = RoundedCornerShape(16.dp)
    val press = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier.frostSpringPress(press, FrostMotion.CARD_SCALE).clip(shape).frostGlassPanel(shape),
        color = if (LocalFrostGlass.current) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = shape,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).heightIn(min = 60.dp)
                .toggleable(value = if (selecting) selected else locked,
                    enabled = interactive && (selecting || locked || app.info != null),
                    role = if (selecting) Role.Checkbox else Role.Switch, interactionSource = press, indication = androidx.compose.material3.ripple(), onValueChange = onChange)
                .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    icon?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(36.dp)) }
                }
                Column(Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.bodyLarge)
                    if (app.pkg != app.label) Text(app.pkg, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (app.info == null || locked) Text(stringResource(
                        if (app.info == null) R.string.suite_lock_tab_unavailable else R.string.suite_lock_tab_selected),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (selecting) SpringCheckbox(selected, onCheckedChange = null) else SpringSwitch(locked, onCheckedChange = null)
            }
        }
    }
}

private fun inputMethods(context: Context): Set<String> =
    context.getSystemService(InputMethodManager::class.java)?.inputMethodList.orEmpty().mapTo(hashSetOf()) { it.packageName }

