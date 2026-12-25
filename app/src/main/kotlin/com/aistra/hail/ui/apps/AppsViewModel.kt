package com.aistra.hail.ui.apps

import android.app.Application
import com.aistra.hail.firewall.FirewallPrefs
import com.aistra.hail.firewall.FirewallMode
import dev.pranav.applock.AppLockApplication
import dev.pranav.applock.services.AppLockConstants
import dev.pranav.applock.data.repository.BackendImplementation
import kotlinx.coroutines.flow.combine
import android.content.pm.ApplicationInfo
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.aistra.hail.HailApp
import com.aistra.hail.app.AppManager
import com.aistra.hail.app.HailData
import com.aistra.hail.utils.FuzzySearch
import com.aistra.hail.utils.HPackages
import com.aistra.hail.utils.NineKeySearch
import com.aistra.hail.utils.PinyinSearch
import com.aistra.hail.utils.InstalledAppsRepository
import com.aistra.hail.utils.CatalogSnapshot
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator

internal data class FrostAppRow(
    val info: ApplicationInfo,
    val name: String,
    val frozen: Boolean,
    val installed: Boolean,
    val lockEligible: Boolean = false,
    val locked: Boolean = false,
    val networkEligible: Boolean = false,
    val networkMask: Int = 0,
    val networkConfirmed: Boolean = false,
    val networkKnown: Boolean = false,
    val networkPending: Boolean = false,
    val lockProtectionReady: Boolean = false,
)

internal data class FrostAppsResult(
    val rows: List<FrostAppRow> = emptyList(),
    val frozenCount: Int = 0,
    val activeCount: Int = 0,
)

internal enum class FrostAppsMode { Browse, HomeList, Batch }

class AppsViewModel internal constructor(application: Application, private val section: UnifiedFeature) : AndroidViewModel(application) {
    val hasApps = MutableLiveData(false)
    val isRefreshing = MutableLiveData(false)
    val query = MutableLiveData("")
    internal val result = MutableLiveData<FrostAppsResult>()
    internal var mode = FrostAppsMode.Browse
    internal var kind = when {
        HailData.filterSystemApps && HailData.filterUserApps -> FreezeKind.All
        HailData.filterSystemApps -> FreezeKind.System
        else -> FreezeKind.User
    }
    internal var featureFilter = FreezeState.All
    internal var internetOnly = false
    private val lockRepo = (application as AppLockApplication).appLockRepository
    private val context = application.applicationContext
    private var rulesJob: Job? = null
    private var screenActive = false
    fun retryLockBackendIfNeeded() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastBackendRetry < 8_000L || lockRepo.autoBackend.status.value.active != null ||
            lockRepo.getBackendImplementation() != BackendImplementation.AUTO || !lockRepo.isProtectEnabled() ||
            (lockRepo.getPassword() == null && lockRepo.getPattern() == null)) return
        lastBackendRetry = now
        lockRepo.autoBackend.reconcile(foregroundRetry = true)
    }
    private var rules = lastProjection[section]?.first?.rules ?: UnifiedRuleStatus()
    internal val ruleStatus = MutableLiveData(rules)
    internal data class UnifiedRuleStatus(
        val locked: Set<String> = emptySet(),
        val network: Map<String, Int> = emptyMap(),
        val firewallMode: FirewallMode = FirewallMode.OFF,
        val confirmed: Set<String>? = null,
        val configured: Boolean = false,
        val protectionReady: Boolean = false,
        val firewallEnabled: Boolean = false,
        val firewallFallback: Boolean = true,
        val loaded: Boolean = false,
    )
    internal fun activateScreen() {
        if (screenActive) return
        screenActive = true
        refreshRules()
        updateDisplayAppList(refreshMetadata = false)
    }

    internal fun deactivateScreen() {
        screenActive = false
        rulesJob?.cancel()
        filterJob?.cancel()
        queryJob?.cancel()
        // The user may leave during the debounce. Keep their actual search.
        if (query.value != searchText) query.value = searchText
        inFlightKey = null
        spinnerJob?.cancel()
        manualRefresh = false
        isRefreshing.value = false
    }

    fun refreshRules() {
        if (!screenActive) return
        rulesJob?.cancel()
        rulesJob = viewModelScope.launch {
            val current = withContext(Dispatchers.IO) {
                val config = FirewallPrefs.policy(context)
                val configured = lockRepo.getPassword() != null || lockRepo.getPattern() != null
                val status = lockRepo.autoBackend.status.value
                val backendReady = when (lockRepo.getBackendImplementation()) {
                    BackendImplementation.AUTO -> status.active != null
                    BackendImplementation.ACCESSIBILITY -> status.accessibilityConnected
                    BackendImplementation.SHIZUKU -> status.shizukuConnected && status.shizukuPermission && status.overlayPermission &&
                        dev.pranav.applock.services.ShizukuAppLockService.isServiceRunning
                    BackendImplementation.USAGE_STATS -> status.overlayPermission &&
                        dev.pranav.applock.services.UsageLockService.isServiceRunning
                }
                val ready = configured && lockRepo.isProtectEnabled() && backendReady
                UnifiedRuleStatus(lockRepo.getLockedApps(), config.rules, FirewallPrefs.mode.value,
                    FirewallPrefs.confirmedTargets.value?.takeIf { it.policy == config && FirewallPrefs.mode.value != FirewallMode.STARTING }?.targets, configured, ready, config.enabled, config.fallback, loaded = true)
            }
            rules = current
            if (ruleStatus.value != current) ruleStatus.value = current
            updateDisplayAppList(refreshMetadata = false)
        }
    }
    internal val batchPackages = linkedSetOf<String>()
    internal var searchExpanded = false
    internal var searchText = ""
    private var queryJob: Job? = null
    private var filterJob: Job? = null
    private var inFlightKey: FilterKey? = null
    private var spinnerJob: Job? = null
    private var manualRefresh = false
    private data class FilterKey(val snapshot: CatalogSnapshot, val mode: String, val query: String,
        val user: Boolean, val system: Boolean, val showFrozen: Boolean, val showActive: Boolean,
        val nineKey: Boolean, val fuzzy: Boolean, val sort: String?, val rules: UnifiedRuleStatus,
        val section: UnifiedFeature, val feature: FreezeState, val internetOnly: Boolean)
    private companion object {
        // At most one warm projection per destination; all use the same catalog/icon cache.
        private val lastProjection = mutableMapOf<UnifiedFeature, Pair<FilterKey, FrostAppsResult>>()
        private var lastBackendRetry = -10_000L
    }

    init {
        InstalledAppsRepository.start(application)
        viewModelScope.launch {
            combine(FirewallPrefs.policyChanges, FirewallPrefs.mode, FirewallPrefs.confirmedTargets,
                lockRepo.autoBackend.status) { _, _, _, _ -> Unit }.collect { refreshRules() }
        }
        refreshRules()
        viewModelScope.launch {
            InstalledAppsRepository.refreshing.collect { active ->
                if (!active && manualRefresh) {
                    manualRefresh = false
                    finishRefresh()
                }
            }
        }
        viewModelScope.launch {
            InstalledAppsRepository.snapshots.filterNotNull().collect { snapshot ->
                val available = snapshot.entries.isNotEmpty()
                if (hasApps.value != available) hasApps.value = available
                updateDisplayAppList(refreshMetadata = false)
            }
        }
    }

    private fun beginRefresh() {
        if (manualRefresh) return
        spinnerJob?.cancel()
        spinnerJob = viewModelScope.launch {
            delay(180)
            isRefreshing.value = true
        }
    }

    private fun finishRefresh() {
        if (manualRefresh && InstalledAppsRepository.refreshing.value) return
        spinnerJob?.cancel()
        isRefreshing.value = false
    }

    fun postQuery(text: String, delayTime: Long = 300L) {
        queryJob?.cancel()
        if (delayTime == 0L) query.value = text
        else queryJob = viewModelScope.launch {
            delay(delayTime)
            query.value = text
        }
    }

    fun updateAppList() {
        manualRefresh = true
        spinnerJob?.cancel()
        isRefreshing.value = true
        InstalledAppsRepository.requestRefresh(force = true)
        updateDisplayAppList(refreshMetadata = false)
    }

    fun updateDisplayAppList(refreshMetadata: Boolean = true) {
        if (!screenActive) return
        if (refreshMetadata) InstalledAppsRepository.requestRefresh()
        val snapshot = InstalledAppsRepository.current ?: return
        // On the first scan, do not publish an empty firewall list before UID
        // and INTERNET eligibility have arrived. Existing rows remain visible.
        if (section == UnifiedFeature.Network && !snapshot.networkReady) return
        val key = FilterKey(snapshot, HailData.workingMode, query.value.orEmpty(),
            kind != FreezeKind.System, kind != FreezeKind.User,
            section != UnifiedFeature.Freeze || HailData.filterFrozenApps,
            section != UnifiedFeature.Freeze || HailData.filterUnfrozenApps,
            HailData.nineKeySearch, HailData.fuzzySearch, HailData.sortBy,
            rules, section, sectionFilter(section, featureFilter), section == UnifiedFeature.Network && internetOnly)
        if (inFlightKey == key && filterJob?.isActive == true) return
        filterJob?.cancel()
        inFlightKey = null
        lastProjection[key.section]?.takeIf { it.first == key }?.let {
            if (result.value !== it.second) result.value = it.second
            finishRefresh()
            return
        }
        inFlightKey = key
        filterJob = viewModelScope.launch {
            beginRefresh()
            val prior = lastProjection[key.section]
            val filtered = if (key.section == UnifiedFeature.Freeze && prior != null && prior.first.copy(rules = key.rules) == key &&
                canReuseUnifiedProjection(key.feature, prior.first.rules.locked - key.snapshot.byPackage.keys,
                    key.rules.locked - key.snapshot.byPackage.keys)) {
                // Rule-only changes reuse existing sorted metadata and identities. Only changed
                // rows are copied; DiffUtil emits the feature-specific payload.
                withContext(Dispatchers.Default) {
                    prior.second.copy(rows = prior.second.rows.map { row ->
                        coroutineContext.ensureActive()
                        projectRules(row, key)
                    })
                }
            } else filterList(key)
            lastProjection[key.section] = key to filtered
            if (result.value != filtered) result.value = filtered
            finishRefresh()
        }
    }

    private suspend fun filterList(key: FilterKey): FrostAppsResult = withContext(Dispatchers.Default) {
        val missingLocked = (if (key.section == UnifiedFeature.Lock) key.rules.locked - key.snapshot.byPackage.keys else emptySet()).map { pkg ->
            com.aistra.hail.utils.CatalogEntry(ApplicationInfo().apply { packageName = pkg }, pkg, false, false)
        }
        val matched = (key.snapshot.entries + missingLocked).mapNotNull { entry ->
            coroutineContext.ensureActive()
            val info = entry.info
            val systemApp = info.flags and ApplicationInfo.FLAG_SYSTEM != 0
            if ((!systemApp && !key.user) || (systemApp && !key.system)) return@mapNotNull null
            val label = entry.name
            val search = key.query
            if (search.isNotEmpty() && !(key.nineKey && NineKeySearch.search(search, info.packageName, label)) &&
                !FuzzySearch.search(info.packageName, search) && !FuzzySearch.search(label, search) &&
                !PinyinSearch.searchPinyinAll(label, search)) return@mapNotNull null
            if (key.internetOnly && !entry.internet) return@mapNotNull null
            projectRules(FrostAppRow(info, label,
                entry.installed && runCatching { AppManager.isSnapshotFrozen(info, key.mode) }.getOrDefault(false),
                entry.installed), key)
        }
        val visible = matched.filter {
            sectionIncludes(key.section, it.lockEligible, it.networkEligible, it.networkMask) &&
                (if (it.frozen) key.showFrozen else key.showActive) &&
                matchesUnifiedFilter(key.feature, it.frozen, it.locked, it.networkMask, it.networkEligible)
        }
        val rows = when (key.sort) {
            HailData.SORT_INSTALL, HailData.SORT_UPDATE -> {
                val dates = withContext(Dispatchers.IO) {
                    visible.map {
                        coroutineContext.ensureActive()
                        val pair = key.snapshot.packageDates(it.info.packageName)
                        it to (if (key.sort == HailData.SORT_INSTALL) pair.first else pair.second)
                    }
                }
                (if (key.sort == HailData.SORT_INSTALL) dates.sortedBy { it.second }
                else dates.sortedByDescending { it.second }).map { it.first }
            }
            else -> Collator.getInstance().let { names -> visible.sortedWith { a, b -> names.compare(a.name, b.name) } }
        }
        val frozen = matched.count { it.frozen }
        FrostAppsResult(rows, frozen, matched.size - frozen)
    }

    private fun projectRules(row: FrostAppRow, key: FilterKey): FrostAppRow {
        val pkg = row.info.packageName
        val entry = key.snapshot.byPackage[pkg]
        val locked = pkg in key.rules.locked
        val lockEligible = locked || (row.installed && pkg != context.packageName && pkg !in key.snapshot.keyboards &&
            pkg !in AppLockConstants.EXCLUDED_APPS)
        val networkEligible = key.snapshot.networkReady && entry != null && entry.installed &&
            entry.internet && entry.dedicatedUid && pkg != context.packageName &&
            com.aistra.hail.firewall.safePackageName.matches(pkg)
        val mask = key.rules.network[pkg] ?: 0
        val confirmed = key.rules.confirmed?.contains(pkg) == true
        val known = key.rules.confirmed != null &&
            (key.rules.firewallMode != FirewallMode.VPN_WITH_STALE_RULES || confirmed)
        val pending = key.rules.firewallEnabled && !known && (mask != 0 || row.networkConfirmed || row.networkPending)
        val lockReady = key.rules.protectionReady
        if (row.locked == locked && row.lockEligible == lockEligible && row.networkEligible == networkEligible &&
            row.networkMask == mask && row.networkConfirmed == confirmed && row.networkKnown == known && row.networkPending == pending &&
            row.lockProtectionReady == lockReady) return row
        return row.copy(lockEligible = lockEligible, locked = locked, networkEligible = networkEligible,
            networkMask = mask, networkConfirmed = confirmed, networkKnown = known, networkPending = pending, lockProtectionReady = lockReady)
    }
}
