package com.aistra.hail.ui.apps

import com.aistra.hail.ui.main.addFrostTopScrollFade
import android.os.Bundle
import android.os.Build
import android.os.Process
import android.app.AppOpsManager
import android.app.Activity
import android.net.VpnService
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Job
import com.aistra.hail.ui.main.VpnConsentUi
import com.aistra.hail.ui.main.showVpnSetup
import android.provider.Settings
import android.view.*
import android.content.pm.ApplicationInfo
import androidx.appcompat.widget.PopupMenu
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.ui.res.stringResource
import com.aistra.hail.firewall.FirewallPrefs
import com.aistra.hail.firewall.ALL_NETWORK_RULES
import com.aistra.hail.firewall.WIFI_RULE
import com.aistra.hail.firewall.MOBILE_RULE
import com.aistra.hail.firewall.FirewallMode
import com.aistra.hail.firewall.label
import dev.pranav.applock.AppLockApplication
import dev.pranav.applock.MainActivity as AppLockActivity
import dev.pranav.applock.SuiteLockTools
import dev.pranav.applock.ui.components.AppLockCredentialDialog
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import com.aistra.hail.ui.main.frostTopHeaderSpace
import androidx.core.os.bundleOf
import com.aistra.hail.ui.theme.AppTheme
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.R
import com.aistra.hail.app.AppManager
import com.aistra.hail.app.HailData
import com.aistra.hail.databinding.FragmentAppsBinding
import com.aistra.hail.extensions.*
import com.aistra.hail.ui.main.MainFragment
import com.aistra.hail.utils.HFiles
import com.aistra.hail.utils.HPackages
import com.aistra.hail.utils.HPolicy
import com.aistra.hail.utils.HUI
import com.aistra.hail.views.HRecyclerView
import com.google.android.material.appbar.AppBarLayout
import com.aistra.hail.ui.motion.SpringDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileInputStream

open class AppsFragment : MainFragment() {
    internal open val feature: UnifiedFeature = UnifiedFeature.Freeze

    private val model: AppsViewModel by viewModels {
        object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                check(modelClass == AppsViewModel::class.java)
                return AppsViewModel(requireActivity().application, feature) as T
            }
        }
    }

    private var _binding: FragmentAppsBinding? = null
    private val binding get() = _binding!!
    private lateinit var appsAdapter: AppsAdapter

    private var contextApp: ApplicationInfo? = null
    private data class LockRequest(val packages: Set<String>, val lock: Boolean, val epoch: Int)
    private val pendingLock = mutableStateOf<LockRequest?>(null)
    private var editorEpoch = 0
    private var busy = false
    private var firewallPowerBusy = false
    private var vpnConsentUi = VpnConsentUi.Checking
    private var vpnConsentCheck: Job? = null
    private var lastVpnObservation: Pair<FirewallMode, Boolean>? = null
    private var activeDialog: androidx.appcompat.app.AlertDialog? = null
    private val lockRepo get() = (requireActivity().application as AppLockApplication).appLockRepository

    private fun canEdit() = isResumed && _binding != null && !busy && !firewallPowerBusy && pendingLock.value == null

    private fun runOperation(packages: Set<String>, feature: UnifiedFeature, action: suspend () -> Unit) {
        if (!canEdit() || packages.isEmpty()) return
        busy = true
        updateHeader()
        appsAdapter.busyPackages(packages, feature)
        viewLifecycleOwner.lifecycleScope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { if (isAdded) HUI.showToast(R.string.operation_failed, e.localizedMessage ?: "Unknown") }
            finally {
                busy = false
                if (_binding != null) { appsAdapter.busyPackages(emptySet()); updateHeader() }
                model.refreshRules()
                model.updateDisplayAppList(refreshMetadata = false)
            }
        }
    }

    /** Master setting: reflect saved policy, not an optimistic enforcement claim. */
    private fun writeFirewallPreferences(enabled: Boolean? = null, fallback: Boolean? = null) {
        if (feature != UnifiedFeature.Network || !canEdit() || model.ruleStatus.value?.loaded != true) return
        val ctx = requireContext().applicationContext
        firewallPowerBusy = true
        updateHeader()
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    val current = FirewallPrefs.policy(ctx)
                    if ((enabled == null || enabled == current.enabled) &&
                        (fallback == null || fallback == current.fallback)) true
                    else FirewallPrefs.setPreferences(ctx, enabled, fallback)
                }
                if (!saved && isAdded) HUI.showToast(R.string.hail_fw_write_error)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (isAdded) HUI.showToast(R.string.hail_fw_write_error) }
            finally {
                firewallPowerBusy = false
                model.refreshRules()
                if (_binding != null) updateHeader()
            }
        }
    }

    // v84 read-only presentation hint for this app's own VPN consent. Never
    // invoke VpnService.prepare just to decide whether a menu item is visible.
    @Suppress("DEPRECATION")
    private fun refreshVpnConsent() {
        if (feature != UnifiedFeature.Network) return
        val owner = context?.applicationContext ?: return
        vpnConsentCheck?.cancel()
        vpnConsentCheck = lifecycleScope.launch {
            vpnConsentUi = withContext(Dispatchers.IO) {
                runCatching {
                    val ops = requireNotNull(owner.getSystemService(AppOpsManager::class.java))
                    val operation = "android:activate_vpn"
                    val mode = if (Build.VERSION.SDK_INT >= 29)
                        ops.unsafeCheckOpNoThrow(operation, Process.myUid(), owner.packageName)
                    else ops.checkOpNoThrow(operation, Process.myUid(), owner.packageName)
                    if (mode == AppOpsManager.MODE_ALLOWED) VpnConsentUi.Granted
                    else VpnConsentUi.Needed
                }.getOrDefault(VpnConsentUi.Unknown)
            }
        }
    }

    private val firewallVpnConsent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (feature != UnifiedFeature.Network) return@registerForActivityResult
        val ctx = context?.applicationContext ?: return@registerForActivityResult
        if (result.resultCode == Activity.RESULT_OK) {
            vpnConsentUi = VpnConsentUi.Granted
            lifecycleScope.launch(Dispatchers.IO) {
                if (FirewallPrefs.policy(ctx).enabled) FirewallPrefs.request(ctx)
            }
        }
        refreshVpnConsent()
    }

    private fun authorizeFirewallVpn() {
        if (feature != UnifiedFeature.Network || !canEdit()) return
        val ctx = context ?: return
        val intent = VpnService.prepare(ctx)
        if (intent == null) {
            vpnConsentUi = VpnConsentUi.Granted
            val owner = ctx.applicationContext
            lifecycleScope.launch(Dispatchers.IO) {
                if (FirewallPrefs.policy(owner).enabled) FirewallPrefs.request(owner)
            }
            refreshVpnConsent()
        } else firewallVpnConsent.launch(intent)
    }

    private fun result(confirmed: Int, failed: Int) {
        if (isAdded) android.widget.Toast.makeText(requireContext(), getString(R.string.unified_result, confirmed, failed),
            android.widget.Toast.LENGTH_LONG).show()
    }

    private fun freeze(packages: Set<String>, frozen: Boolean) {
        if (!canEdit()) return
        if (HailData.workingMode == HailData.MODE_DEFAULT) {
            activeDialog = SpringDialogBuilder(activity).setMessage(R.string.msg_guide)
                .setPositiveButton(R.string.title_settings) { _, _ -> activity.openSettingsTab() }
                .setNegativeButton(android.R.string.cancel, null).show()
            return
        }
        val ctx = requireContext().applicationContext
        runOperation(packages, UnifiedFeature.Freeze) {
            val report = updateFrozen(ctx, packages, frozen)
            result(report.confirmed, report.failed)
        }
    }

    private fun lock(packages: Set<String>, enable: Boolean) {
        if (!canEdit() || packages.isEmpty()) return
        if (lockRepo.getPassword() == null && lockRepo.getPattern() == null) {
            activeDialog = SpringDialogBuilder(activity).setTitle(R.string.unified_lock_setup)
                .setMessage(R.string.frost_lock_choose)
                .setPositiveButton(R.string.frost_lock_start) { _, _ ->
                    if (isResumed) startActivity(AppLockActivity.setupIntent(requireContext()))
                }.setNegativeButton(android.R.string.cancel, null).show()
            return
        }
        pendingLock.value = LockRequest(packages.toSet(), enable, editorEpoch)
    }

    private fun verifiedLock(request: LockRequest) {
        if (pendingLock.value !== request || request.epoch != editorEpoch || !isResumed) return
        pendingLock.value = null
        val ctx = requireContext().applicationContext
        val repo = lockRepo
        runOperation(request.packages, UnifiedFeature.Lock) {
            val eligible = if (request.lock) eligibleForLock(ctx, request.packages) else request.packages
            // A verified action is consumed once. A paused/replaced screen cannot commit it.
            if (!managementRequestCurrent(isResumed, editorEpoch, request.epoch,
                    repo.getPassword() != null || repo.getPattern() != null)) return@runOperation
            val old = repo.getLockedApps()
            val targets = if (request.lock) eligible - old else eligible.intersect(old)
            if (request.lock) repo.addMultipleLockedApps(targets) else SuiteLockTools.removeRules(ctx, targets)
            val actual = repo.getLockedApps()
            val success = request.packages.count { (it in actual) == request.lock }
            repo.autoBackend.reconcile(foregroundRetry = true)
            if (isAdded) android.widget.Toast.makeText(requireContext(),
                getString(R.string.unified_lock_saved, success, request.packages.size - success),
                android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private fun network(packages: Set<String>, mask: Int, blocked: Boolean) {
        val ctx = requireContext().applicationContext
        runOperation(packages, UnifiedFeature.Network) {
            val report = withContext(Dispatchers.IO) { FirewallPrefs.setRules(ctx, packages, mask, blocked) }
            if (!report.saved) result(0, packages.size)
            else if (isAdded) {
                android.widget.Toast.makeText(requireContext(), getString(R.string.unified_rules_saved, report.eligible, report.skipped),
                    android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun networkDetails(row: FrostAppRow) {
        if (!canEdit()) return
        val pkg = row.info.packageName
        val original = row.networkMask
        val checked = booleanArrayOf(original and WIFI_RULE != 0, original and MOBILE_RULE != 0)
        activeDialog = SpringDialogBuilder(activity).setTitle(row.name)
            .setMultiChoiceItems(arrayOf(getString(R.string.hail_fw_wifi), getString(R.string.hail_fw_mobile)),
                checked) { _, index, value -> checked[index] = value }
            .setPositiveButton(android.R.string.ok) { _, _ ->
                if (!canEdit()) return@setPositiveButton
                val ctx = requireContext().applicationContext
                val selected = (if (checked[0]) WIFI_RULE else 0) or (if (checked[1]) MOBILE_RULE else 0)
                runOperation(setOf(pkg), UnifiedFeature.Network) {
                    val report = withContext(Dispatchers.IO) { FirewallPrefs.replaceRule(ctx, pkg, selected) }
                    if (!report) result(0, 1)
                    else if (isAdded) android.widget.Toast.makeText(requireContext(),
                        getString(R.string.unified_rules_saved, 1, 0), android.widget.Toast.LENGTH_LONG).show()
                }
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    internal fun consumeDashboardFilter() {
        val filter = activity.consumeAppsFilter(feature.destination) ?: return
        model.featureFilter = sectionFilter(feature, filter)
        model.internetOnly = false
        model.searchExpanded = false
        model.searchText = ""
        model.postQuery("", 0L)
        model.mode = FrostAppsMode.Browse
        model.batchPackages.clear()
        if (_binding != null && ::appsAdapter.isInitialized) appsAdapter.selection(model.mode, model.batchPackages)
        // Dashboard shortcuts show matching entries from both app kinds.
        model.kind = FreezeKind.All
        if (feature == UnifiedFeature.Freeze) {
            HailData.changeAppsFilter(HailData.FILTER_USER_APPS, true)
            HailData.changeAppsFilter(HailData.FILTER_SYSTEM_APPS, true)
            HailData.changeAppsFilter(HailData.FILTER_FROZEN_APPS, filter != FreezeState.Active)
            HailData.changeAppsFilter(HailData.FILTER_UNFROZEN_APPS, filter != FreezeState.Frozen)
        }
        if (_binding != null) {
            updateHeader()
            model.updateDisplayAppList(refreshMetadata = false)
        }
    }


    private var exportApkPkg: String? = null
    private val exportApk =
        registerForActivityResult(CreateDocument("application/vnd.android.package-archive")) { uri ->
            val exportApkPkg = exportApkPkg
            this.exportApkPkg = null
            if (exportApkPkg == null || uri == null) return@registerForActivityResult
            lifecycleScope.launch {
                val applicationInfo = HPackages.getApplicationInfoOrNull(exportApkPkg) ?: return@launch
                val dialog =
                    SpringDialogBuilder(activity).setView(R.layout.dialog_progress).setCancelable(false).show()
                runCatching {
                    withContext(Dispatchers.IO) {
                        FileInputStream(applicationInfo.sourceDir).use { source ->
                            activity.contentResolver.openOutputStream(uri, "rwt").use { target ->
                                if (target == null) return@withContext
                                HFiles.copy(source, target)
                            }
                        }
                    }
                }.onSuccess {
                    HUI.showToast(R.string.msg_extract_apk, uri.toString())
                }.onFailure {
                    HUI.showToast(R.string.operation_failed, it.localizedMessage ?: "Unknown", true)
                }
                dialog.dismiss()
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAppsBinding.inflate(inflater, container, false)
        savedInstanceState?.let { saved ->
            model.kind = saved.getString("sectionKind")?.let { runCatching { FreezeKind.valueOf(it) }.getOrNull() } ?: model.kind
            model.featureFilter = saved.getString("unifiedFeature")?.let {
                runCatching { FreezeState.valueOf(it) }.getOrNull()
            } ?: FreezeState.All
            model.internetOnly = saved.getBoolean("unifiedInternetOnly")
            model.searchText = saved.getString("frostAppsQuery").orEmpty()
            model.searchExpanded = saved.getBoolean("frostAppsSearchOpen")
            model.postQuery(model.searchText, 0L)
            model.mode = saved.getString("frostAppsMode")?.let {
                runCatching { FrostAppsMode.valueOf(it) }.getOrNull()
            } ?: FrostAppsMode.Browse
            model.batchPackages.clear()
            model.batchPackages.addAll(saved.getStringArrayList("frostAppsBatch").orEmpty())
        }
        model.featureFilter = sectionFilter(feature, model.featureFilter)
        if (feature != UnifiedFeature.Freeze && model.mode == FrostAppsMode.HomeList) model.mode = FrostAppsMode.Browse
        appsAdapter = AppsAdapter(
            feature = feature,
            onFreeze = { row -> if (canEdit()) freeze(setOf(row.info.packageName), !row.frozen) },
            onLock = { row -> lock(setOf(row.info.packageName), !row.locked) },
            onNetwork = { row -> if (canEdit()) network(setOf(row.info.packageName), ALL_NETWORK_RULES, row.networkMask != ALL_NETWORK_RULES) },
            onNetworkDetails = ::networkDetails,
            onBrowse = { row ->
                when (feature) {
                    UnifiedFeature.Freeze -> activity.openSuiteApp(row.info.packageName)
                    UnifiedFeature.Lock -> if (row.lockEligible) lock(setOf(row.info.packageName), !row.locked)
                    UnifiedFeature.Network -> if (row.networkEligible) networkDetails(row)
                }
            },
            onHomeCheck = { pkg, checked ->
                if (checked && !HailData.isChecked(pkg)) HailData.addCheckedApp(pkg)
                else if (!checked) HailData.removeCheckedApp(pkg)
            },
            onBatchCheck = { pkg, checked ->
                if (checked) model.batchPackages.add(pkg) else model.batchPackages.remove(pkg)
                applySelection()
            },
        )
        binding.refresh.apply {
            setOnRefreshListener { updateAppList() }
            applyDefaultInsetter { marginRelative(isRtl, start = !isLandscape, end = true) }
        }
        binding.recyclerView.apply {
            activity.appbar.setLiftOnScrollTargetView(this)
            layoutManager = GridLayoutManager(activity, resources.getInteger(R.integer.apps_span))
            setRecycledViewPool(activity.freezeRowPool)
            swapAdapter(appsAdapter, true)
            (itemAnimator as? androidx.recyclerview.widget.SimpleItemAnimator)?.supportsChangeAnimations = false
            clipToPadding = false
            addFrostTopScrollFade()
            setPadding(paddingLeft, paddingTop, paddingRight, paddingBottom + activity.frostScrollClearance())
            applyDefaultInsetter { paddingRelative(isRtl, bottom = true) }
            if (feature == UnifiedFeature.Freeze) registerForContextMenu(this)
        }
        binding.freezeAppBar.apply {
            background = null
            stateListAnimator = null
            elevation = 0f
            statusBarForeground = null
        }
        updateHeader()
        binding.appsHeader.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppTheme {
                    Column(Modifier.padding(top = frostTopHeaderSpace())) {
                        FrostFreezeHeader(
                            state = header.value,
                            onSearch = ::toggleSearch,
                            onQuery = ::updateQuery,
                            onSelect = { setMode(if (model.mode == FrostAppsMode.Batch) FrostAppsMode.Browse else FrostAppsMode.Batch) },
                            onCancel = { setMode(FrostAppsMode.Browse) },
                            onKind = ::applyKind,
                            onState = ::toggleStateFilter,
                            onMore = { showFilterMenu(binding.appsHeader) },
                            onSelectShown = ::toggleShownSelection,
                            onBatch = ::openBatch,
                            onInternetOnly = { model.internetOnly = !model.internetOnly; updateHeader(); updateDisplayAppList() },
                            onFirewallPower = { writeFirewallPreferences(enabled = it) },

                        )
                    }
                    pendingLock.value?.let { request ->
                        key(request) {
                            AppLockCredentialDialog(repository = lockRepo,
                                title = stringResource(R.string.suite_lock_tab_confirm),
                                message = stringResource(if (request.lock) R.string.suite_lock_tab_lock_confirm else
                                    R.string.suite_lock_tab_unlock_confirm, request.packages.size),
                                onDismiss = { if (pendingLock.value === request) pendingLock.value = null },
                                onVerified = { verifiedLock(request) })
                        }
                    }
                }
            }
        }
        model.ruleStatus.observe(viewLifecycleOwner) { status ->
            updateHeader()
            if (feature == UnifiedFeature.Network && status.loaded) {
                val observation = status.firewallMode to status.firewallFallback
                if (observation != lastVpnObservation) {
                    lastVpnObservation = observation
                    refreshVpnConsent()
                }
            }
        }
        binding.appsEmpty.apply {
            isVisible = model.result.value == null
            setText(R.string.unified_loading)
        }
        model.isRefreshing.observe(viewLifecycleOwner) { binding.refresh.isRefreshing = it }
        model.hasApps.observe(viewLifecycleOwner) { updateHeader() }
        model.query.observe(viewLifecycleOwner) { model.updateDisplayAppList(refreshMetadata = false) }
        model.result.observe(viewLifecycleOwner) {
            appsAdapter.submitList(it.rows)
            binding.appsEmpty.setText(R.string.frost_apps_empty)
            binding.appsEmpty.isVisible = it.rows.isEmpty()
            if (model.mode == FrostAppsMode.Batch) {
                val visible = it.rows.mapTo(hashSetOf()) { row -> row.info.packageName }
                if (model.batchPackages.retainAll(visible)) {
                    appsAdapter.selection(model.mode, model.batchPackages)
                }
            }
            updateHeader(it)
        }
        consumeDashboardFilter()
        model.activateScreen()
        model.updateDisplayAppList(refreshMetadata = false)
        model.result.value?.let { warm ->
            appsAdapter.submitList(warm.rows)
            binding.appsEmpty.setText(R.string.frost_apps_empty)
            binding.appsEmpty.isVisible = warm.rows.isEmpty()
        }
        applySelection()
        updateHeader()
        return binding.root
    }

    private var appliedIconPack = HailData.iconPack

    @android.annotation.SuppressLint("NotifyDataSetChanged")
    override fun onResume() {
        super.onResume()
        model.activateScreen()
        consumeDashboardFilter()
        model.refreshRules()
        model.retryLockBackendIfNeeded()
        refreshVpnConsent()
        // Keep v82 startup recovery for every Apps section; the mode check avoids duplicate starts.
        val ctx = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val shouldStart = withContext(Dispatchers.IO) { FirewallPrefs.policy(ctx).enabled && FirewallPrefs.mode.value == FirewallMode.OFF }
            if (shouldStart && isResumed) withContext(Dispatchers.IO) {
                if (FirewallPrefs.policy(ctx).enabled && FirewallPrefs.mode.value == FirewallMode.OFF) FirewallPrefs.request(ctx)
            }
        }
        val selectedPack = HailData.iconPack
        if (appliedIconPack != selectedPack) {
            appliedIconPack = selectedPack
            appsAdapter.notifyDataSetChanged()
        }
        // A details/batch action can change frozen states without changing the installed package list.
        if (_binding != null) updateDisplayAppList()
    }

    private val header = mutableStateOf(FrostFreezeHeaderState())

    private fun toggleSearch() {
        model.searchExpanded = !model.searchExpanded
        if (!model.searchExpanded) updateQuery("") else updateHeader()
    }

    private fun updateQuery(query: String) {
        model.searchText = query
        model.postQuery(query, if (query.isEmpty()) 0L else 300L)
        updateHeader()
    }

    private fun setMode(value: FrostAppsMode) {
        if (value != FrostAppsMode.Batch) model.batchPackages.clear()
        model.mode = value
        applySelection()
    }

    private fun applySelection() {
        appsAdapter.selection(model.mode, model.batchPackages)
        updateHeader()
    }

    private fun openBatch(feature: UnifiedFeature) {
        if (feature != this.feature || !canEdit() || model.mode != FrostAppsMode.Batch || model.batchPackages.isEmpty()) return
        val packages = model.batchPackages.toSet()
        val options = batchFeatureActions(feature)
        val title = when (feature) {
            UnifiedFeature.Freeze -> R.string.unified_batch_freeze
            UnifiedFeature.Lock -> R.string.unified_batch_lock
            UnifiedFeature.Network -> R.string.unified_batch_network
        }
        val labels = options.map { action -> getString(when (action) {
            BatchFeatureAction.Freeze -> R.string.action_freeze
            BatchFeatureAction.Unfreeze -> R.string.action_unfreeze
            BatchFeatureAction.EnableLock -> R.string.unified_lock_enable
            BatchFeatureAction.DisableLock -> R.string.unified_lock_disable
            BatchFeatureAction.BlockInternet -> R.string.unified_block
            BatchFeatureAction.AllowInternet -> R.string.unified_allow
            BatchFeatureAction.NetworkOptions -> R.string.unified_fw_options
        }) }.toTypedArray()
        activeDialog = SpringDialogBuilder(activity).setTitle(title)
            .setItems(labels) { _, which ->
                if (!canEdit() || !batchMenuCurrent(model.mode == FrostAppsMode.Batch, model.batchPackages, packages)) return@setItems
                when (options.getOrNull(which)) {
                    BatchFeatureAction.Freeze -> freeze(packages, true)
                    BatchFeatureAction.Unfreeze -> freeze(packages, false)
                    BatchFeatureAction.EnableLock -> lock(packages, true)
                    BatchFeatureAction.DisableLock -> lock(packages, false)
                    BatchFeatureAction.BlockInternet -> network(packages, ALL_NETWORK_RULES, true)
                    BatchFeatureAction.AllowInternet -> network(packages, ALL_NETWORK_RULES, false)
                    BatchFeatureAction.NetworkOptions -> openNetworkBatch(packages)
                    null -> Unit
                }
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun openMoreBatch() {
        if (!canEdit() || model.mode != FrostAppsMode.Batch || model.batchPackages.isEmpty()) return
        val packages = model.batchPackages.toSet()
        setMode(FrostAppsMode.Browse)
        activity.openFrostPanel(R.id.nav_batch_actions, bundleOf("packages" to ArrayList(packages)))
    }

    private fun openNetworkBatch(packages: Set<String>) {
        val labels = arrayOf(
            getString(R.string.unified_block) + " · " + getString(R.string.hail_fw_wifi),
            getString(R.string.unified_allow) + " · " + getString(R.string.hail_fw_wifi),
            getString(R.string.unified_block) + " · " + getString(R.string.hail_fw_mobile),
            getString(R.string.unified_allow) + " · " + getString(R.string.hail_fw_mobile))
        activeDialog = SpringDialogBuilder(activity).setTitle(R.string.unified_fw_options)
            .setItems(labels) { _, index ->
                if (canEdit() && batchMenuCurrent(model.mode == FrostAppsMode.Batch, model.batchPackages, packages))
                    network(packages, if (index < 2) WIFI_RULE else MOBILE_RULE, index % 2 == 0)
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun toggleShownSelection() {
        if (model.mode != FrostAppsMode.Batch) return
        val shown = model.result.value?.rows.orEmpty().map { it.info.packageName }.toSet()
        if (shown.isEmpty()) return
        val next = toggleShownBatchSelection(model.batchPackages, shown)
        model.batchPackages.clear()
        model.batchPackages.addAll(next)
        applySelection()
    }

    private fun applyKind(kind: FreezeKind) {
        val system = kind != FreezeKind.User
        val user = kind != FreezeKind.System
        fun update() {
            model.kind = kind
            if (kind == FreezeKind.All) {
                model.featureFilter = FreezeState.All
                model.internetOnly = false
            }
            if (feature == UnifiedFeature.Freeze) {
                if (kind == FreezeKind.All) {
                    HailData.changeAppsFilter(HailData.FILTER_FROZEN_APPS, true)
                    HailData.changeAppsFilter(HailData.FILTER_UNFROZEN_APPS, true)
                }
                HailData.changeAppsFilter(HailData.FILTER_USER_APPS, user)
                HailData.changeAppsFilter(HailData.FILTER_SYSTEM_APPS, system)
            }
            updateHeader()
            updateDisplayAppList()
        }
        if (feature == UnifiedFeature.Freeze && system && model.kind == FreezeKind.User) {
            SpringDialogBuilder(activity).setMessage(R.string.freeze_system_app)
                .setPositiveButton(R.string.action_continue) { _, _ -> update() }
                .setNegativeButton(android.R.string.cancel, null).show()
        } else update()
    }

    private fun toggleStateFilter(state: FreezeState) {
        val current = header.value.state
        val updated = if (state == current) FreezeState.All else state
        model.featureFilter = sectionFilter(feature, updated)
        if (feature == UnifiedFeature.Freeze) {
            HailData.changeAppsFilter(HailData.FILTER_FROZEN_APPS, updated != FreezeState.Active)
            HailData.changeAppsFilter(HailData.FILTER_UNFROZEN_APPS, updated != FreezeState.Frozen)
        }
        updateHeader()
        updateDisplayAppList()
    }

    private fun updateHeader(result: FrostAppsResult? = model.result.value) {
        _binding?.let { current ->
            val pinned = model.searchExpanded || model.mode == FrostAppsMode.Batch
            val lp = current.appsHeader.layoutParams as AppBarLayout.LayoutParams
            val flags = if (pinned) 0 else AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL or
                AppBarLayout.LayoutParams.SCROLL_FLAG_ENTER_ALWAYS
            if (lp.scrollFlags != flags) {
                if (pinned) current.freezeAppBar.setExpanded(true, false)
                lp.scrollFlags = flags
                current.appsHeader.layoutParams = lp
            }
        }
        val frozen = HailData.filterFrozenApps
        val active = HailData.filterUnfrozenApps
        val shown = result?.rows.orEmpty()
        header.value = FrostFreezeHeaderState(
            query = model.searchText,
            searchOpen = model.searchExpanded,
            mode = model.mode,
            feature = feature,
            kind = model.kind,
            state = if (feature != UnifiedFeature.Freeze) model.featureFilter else when {
                frozen && active -> FreezeState.All
                frozen -> FreezeState.Frozen
                active -> FreezeState.Active
                else -> FreezeState.None
            },
            selected = model.batchPackages.size,
            selectionEnabled = model.hasApps.value == true,
            hasShown = shown.isNotEmpty(),
            shownSelected = shown.isNotEmpty() && shown.all { it.info.packageName in model.batchPackages },
            firewallEnabled = model.ruleStatus.value?.firewallEnabled == true,
            firewallPowerReady = feature == UnifiedFeature.Network && model.ruleStatus.value?.loaded == true &&
                !busy && !firewallPowerBusy,
            warningLabel = model.ruleStatus.value?.takeIf { it.loaded }?.let { status ->
                when (feature) {
                    UnifiedFeature.Freeze -> null
                    UnifiedFeature.Network -> status.firewallMode.label.takeIf {
                        com.aistra.hail.ui.main.showFirewallStatus(status.firewallMode, status.firewallEnabled, onList = false)
                    }
                    UnifiedFeature.Lock -> if (status.protectionReady) null else
                        if (status.configured) R.string.unified_lock_paused else R.string.unified_lock_setup
                }
            },
            internetOnly = model.internetOnly,

        )
    }

    private fun showFilterMenu(anchor: View) {
        PopupMenu(activity, anchor, Gravity.END).apply {
            menuInflater.inflate(R.menu.menu_apps, menu)
            prepareFilters(menu)
            if (feature == UnifiedFeature.Freeze) menu.add(0, MENU_HOME_LIST, 100, R.string.frost_apps_manage_home)
            if (feature != UnifiedFeature.Freeze) {
                menu.findItem(R.id.filter_frozen_apps).isVisible = false
                menu.findItem(R.id.filter_unfrozen_apps).isVisible = false
            }
            menu.add(0, MENU_BATCH, 101, R.string.frost_apps_start_batch)
            if (feature == UnifiedFeature.Freeze && model.mode == FrostAppsMode.Batch) {
                menu.add(0, MENU_BATCH_MORE, 102, R.string.unified_more).isEnabled = model.batchPackages.isNotEmpty()
            }
            if (feature == UnifiedFeature.Network) {
                val status = model.ruleStatus.value
                if (status?.loaded == true) {
                    menu.add(0, MENU_VPN_FALLBACK, 103, R.string.hail_fw_fallback).apply {
                        isCheckable = true
                        isChecked = status.firewallFallback
                        isEnabled = canEdit()
                    }
                    if (showVpnSetup(status.firewallFallback, vpnConsentUi, status.firewallMode))
                        menu.add(0, MENU_VPN_SETUP, 104, R.string.hail_fw_vpn_permission).isEnabled = canEdit()
                }
                menu.add(0, MENU_FW_INFO, 105, R.string.hail_fw_title)
            }
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    MENU_HOME_LIST -> { setMode(FrostAppsMode.HomeList); true }
                    MENU_BATCH -> { setMode(FrostAppsMode.Batch); true }
                    MENU_BATCH_MORE -> { openMoreBatch(); true }
                    MENU_VPN_FALLBACK -> { writeFirewallPreferences(fallback = !item.isChecked); true }
                    MENU_VPN_SETUP -> { authorizeFirewallVpn(); true }
                    MENU_FW_INFO -> {
                        activeDialog = SpringDialogBuilder(activity).setTitle(R.string.hail_fw_title)
                            .setMessage(getString(R.string.hail_fw_scope) + "\n\n" + getString(R.string.hail_fw_reboot))
                            .setPositiveButton(android.R.string.ok, null).show()
                        true
                    }
                    else -> onLocalMenuSelected(item)
                }
            }
            show()
        }
    }

    override fun onCreateContextMenu(
        menu: ContextMenu, v: View, menuInfo: ContextMenu.ContextMenuInfo?
    ) {
        val holder = (menuInfo as? HRecyclerView.RecyclerViewContextMenuInfo)?.viewHolder as? AppsAdapter.ViewHolder
            ?: return
        val info = holder.info ?: return
        contextApp = info
        menu.setHeaderTitle(holder.appName ?: info.packageName)
        activity.menuInflater.inflate(R.menu.menu_apps_action, menu)
        super.onCreateContextMenu(menu, v, menuInfo)
    }

    override fun onContextItemSelected(item: MenuItem): Boolean {
        val info = contextApp ?: return super.onContextItemSelected(item)
        val name = model.result.value?.rows?.firstOrNull { it.info.packageName == info.packageName }?.name ?: info.packageName
        val pkg = info.packageName
        when (item.itemId) {
            R.id.action_details -> HUI.startActivity(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS, HPackages.packageUri(pkg)
            )

            R.id.action_export_clipboard -> {
                HUI.copyText(pkg)
                HUI.showToast(R.string.msg_text_copied, pkg)
            }

            R.id.action_extract_apk -> extractApk(pkg)
            R.id.action_uninstall -> uninstallApp(name, pkg)
            R.id.action_reinstall -> {
                if (AppManager.reinstallApp(pkg)) updateAppList()
                else HUI.showToast(R.string.operation_failed, name)
            }

            else -> return super.onContextItemSelected(item)
        }
        return true
    }

    private fun extractApk(pkg: String) {
        exportApkPkg = pkg
        exportApk.launch(HPackages.getUnhiddenPackageInfoOrNull(pkg)?.exportFileName ?: pkg)
    }

    private fun uninstallApp(name: CharSequence, pkg: String) {
        when {
            HPackages.isAppUninstalled(pkg) -> HUI.showToast(R.string.app_not_installed)

            pkg == app.packageName -> {
                when {
                    HPolicy.isDeviceOwnerActive -> activity.ownerRemoveDialog()
                    HPolicy.isProfileOwner -> HPolicy.removeProfileOwner()
                    HPolicy.isAdminActive -> HPolicy.removeActiveAdmin()
                    else -> showUninstallDialog(name, pkg)
                }
            }

            HailData.workingMode == HailData.MODE_DEFAULT -> viewLifecycleOwner.lifecycleScope.launch { AppManager.uninstallApp(pkg) }
            else -> showUninstallDialog(name, pkg)
        }
    }

    private fun showUninstallDialog(name: CharSequence, pkg: String) {
        SpringDialogBuilder(activity).setTitle(name).setMessage(R.string.msg_uninstall)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch { if (AppManager.uninstallApp(pkg)) updateAppList() }
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun prepareFilters(menu: Menu) {
        menu.findItem(
            when (HailData.sortBy) {
                HailData.SORT_INSTALL -> R.id.sort_by_install
                HailData.SORT_UPDATE -> R.id.sort_by_update
                else -> R.id.sort_by_name
            }
        ).isChecked = true
        menu.findItem(when (header.value.kind) {
            FreezeKind.All -> R.id.filter_all_freeze_apps
            FreezeKind.User -> R.id.filter_user_apps
            FreezeKind.System -> R.id.filter_system_apps
        }).isChecked = true
        menu.findItem(R.id.filter_frozen_apps).isChecked = HailData.filterFrozenApps
        menu.findItem(R.id.filter_unfrozen_apps).isChecked = HailData.filterUnfrozenApps
    }

    private fun onLocalMenuSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.sort_by_name -> changeAppsSort(HailData.SORT_NAME, item)
            R.id.sort_by_install -> changeAppsSort(HailData.SORT_INSTALL, item)
            R.id.sort_by_update -> changeAppsSort(HailData.SORT_UPDATE, item)
            R.id.filter_all_freeze_apps -> applyKind(FreezeKind.All)
            R.id.filter_user_apps -> applyKind(FreezeKind.User)
            R.id.filter_system_apps -> applyKind(FreezeKind.System)

            R.id.filter_frozen_apps -> changeAppsFilter(HailData.FILTER_FROZEN_APPS, item)
            R.id.filter_unfrozen_apps -> changeAppsFilter(HailData.FILTER_UNFROZEN_APPS, item)
            else -> return false
        }
        return true
    }

    private fun changeAppsSort(sort: String, item: MenuItem) {
        item.isChecked = true
        HailData.changeAppsSort(sort)
        updateDisplayAppList()
    }

    private fun changeAppsFilter(filter: String, item: MenuItem) {
        model.featureFilter = FreezeState.All
        HailData.changeAppsFilter(filter, !item.isChecked)
        updateHeader()
        updateDisplayAppList()
    }

    private fun updateAppList() = model.updateAppList()
    private fun updateDisplayAppList() = model.updateDisplayAppList()

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("sectionKind", model.kind.name)
        outState.putString("unifiedFeature", model.featureFilter.name)
        outState.putBoolean("unifiedInternetOnly", model.internetOnly)
        outState.putString("frostAppsQuery", model.searchText)
        outState.putBoolean("frostAppsSearchOpen", model.searchExpanded)
        outState.putString("frostAppsMode", model.mode.name)
        outState.putStringArrayList("frostAppsBatch", ArrayList(model.batchPackages))
        super.onSaveInstanceState(outState)
    }

    override fun onPause() {
        editorEpoch++
        model.deactivateScreen()
        pendingLock.value = null
        activeDialog?.dismiss()
        activeDialog = null
        super.onPause()
    }

    override fun onDestroyView() {
        model.deactivateScreen()
        vpnConsentCheck?.cancel()
        // Compatible view type; release callbacks and recycle into Activity-owned pool.
        binding.recyclerView.swapAdapter(null, true)
        contextApp = null
        _binding = null
        super.onDestroyView()
    }

    private companion object {
        const val MENU_HOME_LIST = 10_001
        const val MENU_BATCH = 10_002
        const val MENU_BATCH_MORE = 10_003
        const val MENU_VPN_FALLBACK = 10_004
        const val MENU_VPN_SETUP = 10_005
        const val MENU_FW_INFO = 10_006
    }
}


// Distinct Fragment classes are intentional: NavController restores each tab's
// own ViewModel and scroll/search/selection state, while sharing installed data.
class FirewallSectionFragment : AppsFragment() {
    internal override val feature = UnifiedFeature.Network
}
class LockSectionFragment : AppsFragment() {
    internal override val feature = UnifiedFeature.Lock
}
