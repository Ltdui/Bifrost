package com.aistra.hail.ui.home

import dev.pranav.appintro.motion.springClickable

import com.aistra.hail.firewall.FirewallPrefs
import dev.pranav.applock.features.lockscreen.ui.SecureLaunchActivity

import com.aistra.hail.ui.main.addFrostTopScrollFade
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.*
import android.widget.EditText
import androidx.appcompat.widget.SearchView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ConcatAdapter
import rikka.shizuku.Shizuku
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.core.view.MenuHost
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.R
import com.aistra.hail.app.AppInfo
import com.aistra.hail.app.AppManager
import com.aistra.hail.app.HailApi
import com.aistra.hail.app.HailApi.addTag
import com.aistra.hail.app.HailData
import com.aistra.hail.databinding.DialogInputBinding
import com.aistra.hail.databinding.FragmentPagerBinding
import com.aistra.hail.extensions.*
import com.aistra.hail.ui.main.MainFragment
import com.aistra.hail.ui.theme.AppTheme
import com.aistra.hail.utils.*
import com.aistra.hail.work.HWork
import com.google.android.material.color.MaterialColors
import com.aistra.hail.ui.motion.SpringDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

class PagerFragment : MainFragment(), PagerAdapter.OnItemClickListener, PagerAdapter.OnItemLongClickListener,
    MenuProvider {
    private val dashboard = mutableStateOf(FrostSnapshot())
    private val homeGrid = mutableStateOf(HomeGridState())
    private var groupRows = emptyList<HomeAppRow>()
    private var allHomeCounts = HomeCounts()
    private var homeLoad: Job? = null
    private var homeRequest: HomeRequest? = null
    private var lastCompletedRequest: HomeRequest? = null
    private var submittedHomeRows: List<HomeAppRow>? = null
    private var currentWarmKey: WarmHomeKey? = null
    private data class HomeRequest(val key: WarmHomeKey, val catalog: CatalogSnapshot?, val nineKey: Boolean)
    private fun currentWarmKey(): WarmHomeKey {
        val selected = selectedList.toSet()
        val inputs = HailData.checkedList.distinctBy { it.packageName }.map {
            HomeInput(it, it.pinned, it.whitelisted, it.tagIdList.toSet(), it in selected)
        }
        return WarmHomeKey(HailData.workingMode, tag?.second, query, inputs, HailData.grayscaleIcon, HailData.homeFontSize)
    }
    private fun seedWarmHome(key: WarmHomeKey): Boolean {
        val prior = warmHomes[key] ?: return false
        val current = key.input.associateBy { it.entry.packageName }
        groupRows = prior.rows.mapNotNull { row -> current[row.info.packageName]?.let { row.copy(info = it.entry) } }
        allHomeCounts = prior.counts
        if (query.isBlank() && !multiselect) dashboard.value = prior.dashboard
        currentWarmKey = key
        return true
    }
    private var dashboardLoad: Job? = null
    private var homeMetadata: List<Pair<HomeInput, HomeAppRow>>? = null
    private var homeMetadataCatalog: CatalogSnapshot? = null
    private data class HomeInput(val entry: AppInfo, val pinned: Boolean, val whitelist: Boolean,
        val tags: Set<Int>, val selected: Boolean)
    private data class WarmHomeKey(val mode: String, val tag: Int?, val query: String,
        val input: List<HomeInput>, val grayscale: Boolean, val fontSize: Float)
    private data class WarmHome(val rows: List<HomeAppRow>, val counts: HomeCounts, val dashboard: FrostSnapshot)
    private companion object {
        // Bounded presentation-only data, no Fragment, Context, View or credentials.
        private val warmHomes = object : LinkedHashMap<WarmHomeKey, WarmHome>(5, .75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<WarmHomeKey, WarmHome>?): Boolean = size > 4
        }
    }

    private val currentHomeGroup get() = if (query.isEmpty()) {
        val id = tag?.second
        HailData.checkedList.filter { id != null && id in it.tagIdList }
    } else groupRows.map { it.info }
    private var homeFilter = HomeFilter.All
    private var holdBatchBusy = false
    private val onPermissionResult = Shizuku.OnRequestPermissionResultListener { _, _ ->
        if (isResumed) updateDashboard()
    }
    private val onBinderReceived = Shizuku.OnBinderReceivedListener { if (isResumed) updateDashboard() }
    private val onBinderDead = Shizuku.OnBinderDeadListener { if (isResumed) updateDashboard() }
    private var query: String = String()
    private var _binding: FragmentPagerBinding? = null
    private val binding get() = _binding!!
    private var dashboardItem: RecyclerView.Adapter<*>? = null
    private var dashboardItemShown: Boolean = true
    private lateinit var pagerAdapter: PagerAdapter
    private var multiselect: Boolean
        set(value) {
            (parentFragment as HomeFragment).multiselect = value
        }
        get() = (parentFragment as HomeFragment).multiselect
    private val selectedList get() = (parentFragment as HomeFragment).selectedList
    private val tabs: TabLayout? get() = (parentFragment as? HomeFragment)?.binding?.tabs
    private val adapter: HomeAdapter? get() = (parentFragment as? HomeFragment)?.binding?.pager?.adapter as? HomeAdapter
    private val tag: Pair<String, Int>? get() = tabs?.let { HailData.tags.getOrNull(it.selectedTabPosition) }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val menuHost = requireActivity() as MenuHost
        menuHost.addMenuProvider(this, viewLifecycleOwner, Lifecycle.State.RESUMED)
        _binding = FragmentPagerBinding.inflate(inflater, container, false)
        if (savedInstanceState != null) {
            query = savedInstanceState.getString("homeQuery").orEmpty()
            homeSearchExpanded = savedInstanceState.getBoolean("homeSearchExpanded", false)
        }
        homeFilter = savedInstanceState?.getString("homeFilter")?.let {
            runCatching { HomeFilter.valueOf(it) }.getOrNull()
        } ?: homeFilter
        pagerAdapter = PagerAdapter().apply {
            onItemClickListener = this@PagerFragment
            onItemLongClickListener = this@PagerFragment
        }
        // Seed the saved presentation before the outer ViewPager/RecyclerView
        // first measures its Compose dashboard. No default-count then cached-count frame.
        if (seedWarmHome(currentWarmKey())) renderHomeGrid()
        val dashboardAdapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            init { setHasStableIds(true) }
            override fun getItemId(position: Int) = 0L
            override fun getItemCount() = if (query.isBlank() && !multiselect) 1 else 0
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val content = ComposeView(parent.context).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                    setContent {
                        AppTheme {
                            FrostDashboard(dashboard.value, activity::openSettingsTab,
                                homeGrid.value, ::setHomeFilter, activity::openAppsTab,
                                activity::openFirewallTab, activity::openAppLockTab)
                        }
                    }
                }
                return object : RecyclerView.ViewHolder(content) {}
            }
            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) = Unit
        }
        binding.recyclerView.run {
            val initialWidth = if (width > 0) ((width - paddingLeft - paddingRight) / resources.displayMetrics.density).toInt()
                else resources.configuration.screenWidthDp
            val gridManager = GridLayoutManager(activity,
                homeGridColumns(initialWidth.coerceAtLeast(1), resources.configuration.fontScale, HailData.compactIcon)).apply {
                spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(position: Int) = if (position == 0 && dashboardAdapter.itemCount == 1) spanCount else 1
                }
            }
            layoutManager = gridManager
            (itemAnimator as? androidx.recyclerview.widget.SimpleItemAnimator)?.supportsChangeAnimations = false
            adapter = ConcatAdapter(ConcatAdapter.Config.Builder()
                .setStableIdMode(ConcatAdapter.Config.StableIdMode.ISOLATED_STABLE_IDS).build(),
                dashboardAdapter, pagerAdapter)
            addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
                if (right - left != oldRight - oldLeft) updateHomeColumns()
            }
            clipToPadding = false
            addFrostTopScrollFade()
            setPadding(paddingLeft, paddingTop, paddingRight, paddingBottom + activity.homeFreezeScrollClearance())
            applyDefaultInsetter { paddingRelative(isRtl, bottom = true) }
        }
        dashboardItem = dashboardAdapter
        dashboardItemShown = dashboardAdapter.itemCount == 1
        parentFragmentManager.setFragmentResultListener("frost_batch_result", viewLifecycleOwner) { _, bundle ->
            val remaining = bundle.getStringArrayList("packages").orEmpty()
            if (multiselect) {
                selectedList.retainAll { it.packageName in remaining }
                if (selectedList.isEmpty()) deselect() else {
                    updateCurrentList()
                    updateBarTitle()
                }
            }
        }

        binding.refresh.apply {
            setOnRefreshListener {
                updateCurrentList()
                binding.refresh.isRefreshing = false
            }
            applyDefaultInsetter { marginRelative(isRtl, start = !isLandscape, end = true) }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                InstalledAppsRepository.snapshots.filterNotNull().collect {
                    if (_binding != null) updateCurrentList(refreshCatalog = false)
                }
            }
        }
        return binding.root
    }

    private var appliedIconPack = HailData.iconPack

    @android.annotation.SuppressLint("NotifyDataSetChanged")
    override fun onResume() {
        super.onResume()
        val selectedPack = HailData.iconPack
        if (appliedIconPack != selectedPack) {
            appliedIconPack = selectedPack
            pagerAdapter.notifyDataSetChanged()
        }
        Shizuku.addBinderReceivedListener(onBinderReceived)
        Shizuku.addBinderDeadListener(onBinderDead)
        Shizuku.addRequestPermissionResultListener(onPermissionResult)
        updateHomeColumns()
        updateCurrentList(refreshCatalog = true)
        updateBarTitle()
        activity.appbar.setLiftOnScrollTargetView(binding.recyclerView)
        tabs?.let { tabLayout ->
            tabLayout.getTabAt(tabLayout.selectedTabPosition)?.view?.setOnLongClickListener {
                if (isResumed) showTagDialog()
                true
            }
        }
    }

    override fun onPause() {
        activity.setHomeFreezeShortcut(this, null)
        Shizuku.removeBinderReceivedListener(onBinderReceived)
        Shizuku.removeBinderDeadListener(onBinderDead)
        Shizuku.removeRequestPermissionResultListener(onPermissionResult)
        super.onPause()
    }

    private fun updateHomeColumns() {
        val rv = _binding?.recyclerView ?: return
        val grid = rv.layoutManager as? GridLayoutManager ?: return
        if (rv.width <= 0) return
        val widthDp = ((rv.width - rv.paddingLeft - rv.paddingRight) / resources.displayMetrics.density).toInt()
        val columns = homeGridColumns(widthDp, resources.configuration.fontScale, HailData.compactIcon)
        if (grid.spanCount != columns) grid.spanCount = columns
    }

    private fun updateDashboard(snapshot: HomeCounts? = null) {
        val context = context?.applicationContext ?: return
        if (_binding == null) return
        val counts = snapshot ?: allHomeCounts
        val modeKey = HailData.workingMode
        val keyAtStart = currentWarmKey
        dashboardLoad?.cancel()
        dashboardLoad = viewLifecycleOwner.lifecycleScope.launch {
            val data = withContext(Dispatchers.IO) {
                val connection = when {
                    !Shizuku.pingBinder() -> R.string.home_shizuku_disconnected
                    runCatching { Shizuku.checkSelfPermission() }.getOrNull() != android.content.pm.PackageManager.PERMISSION_GRANTED ->
                        R.string.frost_shizuku_permission
                    else -> R.string.frost_shizuku_ready
                }
                val version = if (connection == R.string.frost_shizuku_ready) runCatching {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0).versionName
                }.getOrNull()?.let { "v$it" } else null
                val mode = when (modeKey) {
                    HailData.MODE_SHIZUKU_DISABLE -> context.getString(R.string.home_shizuku_disable)
                    HailData.MODE_SHIZUKU_STOP -> context.getString(R.string.home_shizuku_stop)
                    HailData.MODE_SHIZUKU_HIDE -> context.getString(R.string.home_shizuku_hide)
                    HailData.MODE_SHIZUKU_SUSPEND -> context.getString(R.string.home_shizuku_suspend)
                    else -> context.resources.getStringArray(R.array.working_mode_entries)
                        .getOrNull(HailData.WORKING_MODE_VALUES.indexOf(modeKey)) ?: context.getString(R.string.mode_default)
                }
                val firewall = FirewallPrefs.policy(context)
                FrostSnapshot(
                    counts.frozen, counts.active,
                    mode, connection, version,
                    firewall.rules.size,
                    app.appLockRepository.getLockedApps().size,
                    firewall.enabled,
                    app.appLockRepository.isProtectEnabled(),
                )
                }
            if (_binding != null && HailData.workingMode == modeKey && currentWarmKey == keyAtStart) {
                dashboard.value = data
                currentWarmKey?.let { key ->
                    warmHomes[key]?.let { old -> warmHomes[key] = old.copy(dashboard = data) }
                }
            }
        }
    }

    private fun freezeNonWhitelistedManaged() {
        if (!isResumed || holdBatchBusy) return
        val ownPackage = requireContext().packageName
        val targets = HailData.checkedList.filter { entry ->
            isQuickFreezeTarget(entry.packageName, ownPackage, entry.whitelisted, active = { true })
        }
        if (targets.isEmpty()) HUI.showToast(R.string.nothing_here)
        else setListFrozen(true, targets, quick = true)
    }

    private fun holdFreezeIsVisible(): Boolean =
        _binding != null && isResumed && query.isBlank() && !multiselect

    private fun eligibleHoldBatch(context: android.content.Context, entries: List<AppInfo>): List<AppInfo> {
        val protected = managedFreezeProtectedPackages(context)
        return entries.distinctBy { it.packageName }.filter { entry ->
            isManagedHoldFreezeTarget(entry.packageName, protected,
                metadata = { entry.applicationInfo?.freezeMetadata() },
                active = { !AppManager.isAppFrozen(entry.packageName) })
        }
    }

    private fun freezeBothLists() {
        if (!holdFreezeIsVisible() || holdBatchBusy) return
        val mode = HailData.workingMode
        if (mode == HailData.MODE_DEFAULT) {
            HUI.showToast(R.string.msg_guide)
            return
        }
        runBothFreezeLists(mode, HailData.checkedList.mapTo(mutableSetOf()) { it.packageName })
    }

    private fun runBothFreezeLists(mode: String, approved: Set<String>, undo: Boolean = false) {
        if (!holdFreezeIsVisible() || holdBatchBusy) return
        if (HailData.workingMode != mode) {
            HUI.showToast(R.string.hold_freeze_mode_changed)
            return
        }
        val context = requireContext().applicationContext
        val current = HailData.checkedList.filter { it.packageName in approved }
        holdBatchBusy = true
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                var targetCount = approved.size
                val changed = withContext(Dispatchers.IO) {
                    val targets = if (undo) current.distinctBy { it.packageName } else
                        runCatching { eligibleHoldBatch(context, current) }.getOrNull()
                            ?: return@withContext null
                    if (!undo) targetCount = targets.size
                    buildSet<String> {
                        for (entry in targets) {
                            coroutineContext.ensureActive()
                            if (HailData.workingMode != mode) break
                            val pkg = entry.packageName
                            if (runCatching {
                                AppManager.isAppFrozen(pkg) == undo &&
                                    AppManager.setAppFrozen(pkg, !undo) &&
                                    AppManager.isAppFrozen(pkg) != undo
                            }.getOrDefault(false)) add(pkg)
                        }
                    }
                }
                if (_binding == null) return@launch
                updateCurrentList()
                if (!isResumed) return@launch
                if (changed == null) {
                    HUI.showToast(R.string.hold_freeze_safety_unavailable)
                    return@launch
                }
                if (targetCount == 0) {
                    HUI.showToast(R.string.nothing_here)
                    return@launch
                }
                // No persistent white success snackbar. Actual failures still notify
                // the user after the backend has reported the confirmed count.
                val unsuccessful = targetCount - changed.size
                if (unsuccessful > 0) {
                    HUI.showToast(getString(if (undo) R.string.hold_unfreeze_result else R.string.hold_freeze_result,
                        changed.size, unsuccessful), isLengthLong = false)
                }
            } finally {
                holdBatchBusy = false
            }
        }
    }

    private fun runManagedAction(freeze: Boolean) {
        if (freeze) {
            freezeNonWhitelistedManaged()
            return
        }
        val targets = HailData.checkedList.filter {
            it.packageName != requireContext().packageName && it.state == AppInfo.State.FROZEN
        }
        if (targets.isEmpty()) {
            HUI.showToast(R.string.nothing_here)
            return
        }
        SpringDialogBuilder(requireContext()).setTitle(R.string.action_unfreeze_all)
            .setMessage(getString(R.string.frost_confirm_managed, targets.size))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.action_unfreeze_all) { _, _ -> setListFrozen(false, targets) }
            .show()
    }

    private fun showFrostBatch() {
        if (selectedList.isNotEmpty())
            activity.openFrostPanel(R.id.nav_batch_actions, bundleOf("packages" to ArrayList(selectedList.map { it.packageName })))
    }

    private fun AppInfo.State.toHomeState(): HomeAppState = when (this) {
        AppInfo.State.FROZEN -> HomeAppState.Frozen
        AppInfo.State.UNFROZEN -> HomeAppState.Active
        AppInfo.State.NOT_FOUND -> HomeAppState.Unavailable
    }

    private fun setHomeFilter(filter: HomeFilter) {
        if (homeFilter == filter || !isResumed || query.isNotBlank() || multiselect) return
        homeFilter = filter
        renderHomeGrid()
    }

    private fun renderHomeGrid() {
        // Text search keeps its original scope, even when a Home chip was selected.
        val filtered = if (query.isNotEmpty()) groupRows else groupRows.filter { homeFilter.matches(it.state) }
        if (query.isEmpty()) homeGrid.value = HomeGridState(
            homeFilter, homeGridCounts(groupRows.map { it.state }), filtered.size,
        )
        binding.empty.isVisible = filtered.isEmpty() && (query.isNotBlank() || multiselect)
        if (submittedHomeRows != filtered) {
            submittedHomeRows = filtered
            pagerAdapter.submitList(filtered)
        }
    }

    private fun updateCurrentList(searching: Boolean = false, refreshCatalog: Boolean = true) {
        if (_binding == null) return
        InstalledAppsRepository.start(app)
        if (refreshCatalog && !searching) InstalledAppsRepository.requestRefresh()
        val warmKey = currentWarmKey()
        val search = warmKey.query
        val show = search.isBlank() && !multiselect
        val tagId = warmKey.tag
        val inputs = warmKey.input
        val mode = warmKey.mode
        val nineKey = HailData.nineKeySearch
        val grayscale = warmKey.grayscale
        val fontSize = warmKey.fontSize
        val request = HomeRequest(warmKey, InstalledAppsRepository.current, nineKey)
        // STARTED catalog collection and RESUMED can request the same projection
        // within a few ms. Keep the first job; a new snapshot/key supersedes it.
        val decision = homeProjectionDecision(homeRequest == request, homeLoad?.isActive == true,
            lastCompletedRequest == request, searching)
        if (decision == HomeProjectionDecision.Compute) {
            if (groupRows.isEmpty() && seedWarmHome(warmKey)) renderHomeGrid()
            homeLoad?.cancel()
            if (!searching) { homeMetadata = null; homeMetadataCatalog = null }
            val cached = if (searching && homeMetadataCatalog === request.catalog)
                homeMetadata?.takeIf { rows -> rows.map { it.first } == inputs } else null
            homeRequest = request
            homeLoad = viewLifecycleOwner.lifecycleScope.launch {
            if (searching) delay(100)
            val snapshot = request.catalog
            val rows = cached ?: withContext(if (snapshot == null) Dispatchers.IO else Dispatchers.Default) {
                inputs.map { input ->
                    coroutineContext.ensureActive()
                    val entry = input.entry
                    val cachedEntry = snapshot?.byPackage?.get(entry.packageName)
                    val info = if (snapshot == null) HPackages.getApplicationInfoOrNull(entry.packageName) else cachedEntry?.info
                    val name = cachedEntry?.name ?: if (snapshot == null) info?.loadLabel(app.packageManager)?.toString() ?: entry.packageName else entry.packageName
                    val state = when {
                        info == null -> HomeAppState.Unavailable
                        AppManager.isSnapshotFrozen(info, mode) -> HomeAppState.Frozen
                        else -> HomeAppState.Active
                    }
                    input to HomeAppRow(entry, info, name, state, input.selected, input.whitelist, grayscale, fontSize)
                }
            }
            val group = withContext(Dispatchers.Default) {
                val collator = java.text.Collator.getInstance()
                rows.filter { (input, row) ->
                    coroutineContext.ensureActive()
                    if (search.isEmpty()) tagId != null && tagId in input.tags
                    else (nineKey && NineKeySearch.search(search, row.info.packageName, row.name)) ||
                        FuzzySearch.search(row.info.packageName, search) || FuzzySearch.search(row.name, search) ||
                        PinyinSearch.searchPinyinAll(row.name, search)
                }.sortedWith { a, b ->
                    if (a.first.pinned != b.first.pinned) if (a.first.pinned) -1 else 1
                    else collator.compare(a.second.name, b.second.name)
                }.map { it.second }
            }
            if (_binding == null || mode != HailData.workingMode) return@launch
            homeMetadata = rows
            homeMetadataCatalog = snapshot
            groupRows = group
            allHomeCounts = homeGridCounts(rows.map { it.second.state })
            currentWarmKey = warmKey
            lastCompletedRequest = request
            warmHomes[warmKey] = WarmHome(groupRows, allHomeCounts, dashboard.value.copy(
                frozen = allHomeCounts.frozen, active = allHomeCounts.active))
            if (show) updateDashboard(allHomeCounts)
            renderHomeGrid()
            if (!searching) app.reconcileAutoFreezeFromHome()
            }
        } else if (decision == HomeProjectionDecision.ReusePresentation && refreshCatalog) {
            if (show) updateDashboard(allHomeCounts)
            // Preserve the original live security/service reconciliation, even
            // when the cached UI projection itself does not need to rerun.
            viewLifecycleOwner.lifecycleScope.launch { app.reconcileAutoFreezeFromHome() }
        }
        if (isResumed) {
            activity.setHomeFreezeShortcut(this, if (show) ({
                if (isResumed && query.isBlank() && !multiselect) freezeNonWhitelistedManaged()
            }) else null, if (show) ::freezeBothLists else null)
        }
        if (show != dashboardItemShown) {
            dashboardItemShown = show
            if (show) dashboardItem?.notifyItemInserted(0) else dashboardItem?.notifyItemRemoved(0)
        }

    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("homeFilter", homeFilter.name)
        outState.putString("homeQuery", query)
        outState.putBoolean("homeSearchExpanded", homeSearchExpanded)
        super.onSaveInstanceState(outState)
    }

    private fun updateBarTitle() {
        activity.pinHomeHeader(multiselect || homeSearchExpanded)
        activity.supportActionBar?.title =
            if (multiselect) getString(R.string.msg_selected, selectedList.size.toString())
            else getString(R.string.app_name)
    }

    override fun onItemClick(info: AppInfo) {
        if (multiselect) {
            if (info in selectedList) selectedList.remove(info)
            else selectedList.add(info)
            updateCurrentList()
            updateBarTitle()
            return
        }
        if (info.applicationInfo == null) {
            Snackbar.make(activity.fab, R.string.app_not_installed, Snackbar.LENGTH_LONG).setAnchorView(requireActivity().findViewById<android.view.View>(R.id.bottom_nav))
                .setAction(R.string.action_remove_home) { removeCheckedApp(info.packageName) }.show()
            return
        }
        launchApp(info.packageName)
    }

    override fun onItemLongClick(info: AppInfo): Boolean {
        if (info.applicationInfo == null && (!multiselect || info !in selectedList)) {
            exportToClipboard(listOf(info))
            return true
        }
        if (info in selectedList) {
            showFrostBatch()
            return true
        }
        val pkg = info.packageName
        val frozen = AppManager.isAppFrozen(pkg)
        val action = getString(if (frozen) R.string.action_unfreeze else R.string.action_freeze)
        SpringDialogBuilder(activity).setTitle(info.name).setItems(
            resources.getStringArray(R.array.home_action_entries).filter {
                (it != getString(R.string.action_freeze) || !frozen) && (it != getString(R.string.action_unfreeze) || frozen) && (it != getString(
                    R.string.action_pin
                ) || !info.pinned) && (it != getString(R.string.action_unpin) || info.pinned) && (it != getString(
                    R.string.action_whitelist
                ) || !info.whitelisted) && (it != getString(R.string.action_remove_whitelist) || info.whitelisted) && (it != getString(
                    R.string.action_unfreeze_remove_home
                ) || frozen)
            }.toTypedArray()
        ) { _, which ->
            when (which) {
                0 -> launchApp(pkg)
                1 -> setListFrozen(!frozen, listOf(info))
                2 -> {
                    val values = resources.getIntArray(R.array.deferred_task_values)
                    val entries = arrayOfNulls<String>(values.size)
                    values.forEachIndexed { i, it ->
                        entries[i] = resources.getQuantityString(R.plurals.deferred_task_entry, it, it)
                    }
                    SpringDialogBuilder(activity).setTitle(R.string.action_deferred_task)
                        .setItems(entries) { _, i ->
                            HWork.setDeferredFrozen(pkg, !frozen, values[i].toLong())
                            Snackbar.make(
                                activity.fab, resources.getQuantityString(
                                    R.plurals.msg_deferred_task, values[i], values[i], action, info.name
                                ), Snackbar.LENGTH_INDEFINITE
                            ).setAnchorView(requireActivity().findViewById<android.view.View>(R.id.bottom_nav)).setAction(R.string.action_undo) { HWork.cancelWork(pkg) }.show()
                        }.setNegativeButton(android.R.string.cancel, null).show()
                }

                3 -> {
                    info.pinned = !info.pinned
                    HailData.saveApps()
                    updateCurrentList()
                }

                4 -> {
                    info.whitelisted = !info.whitelisted
                    HailData.saveApps()
                    updateCurrentList()
                }

                5 -> tagDialog(info)

                6 -> tabs?.takeIf { it.tabCount > 1 }?.let {
                    SpringDialogBuilder(requireActivity()).setTitle(R.string.action_unfreeze_tag)
                        .setItems(HailData.tags.map { it.first }.toTypedArray()) { _, index ->
                            HShortcuts.addPinShortcut(
                                info,
                                pkg,
                                info.name,
                                HailApi.getIntentForPackage(HailApi.ACTION_LAUNCH, pkg).addTag(HailData.tags[index].first)
                            )
                        }.setPositiveButton(R.string.action_skip) { _, _ ->
                            HShortcuts.addPinShortcut(
                                info, pkg, info.name, HailApi.getIntentForPackage(HailApi.ACTION_LAUNCH, pkg)
                            )
                        }.setNegativeButton(android.R.string.cancel, null).show()
                } ?: HShortcuts.addPinShortcut(
                    info, pkg, info.name, HailApi.getIntentForPackage(HailApi.ACTION_LAUNCH, pkg)
                )

                7 -> exportToClipboard(listOf(info))
                8 -> removeCheckedApp(pkg)
                9 -> {
                    if (holdBatchBusy || HailData.workingMode == HailData.MODE_DEFAULT) return@setItems
                    val mode = HailData.workingMode
                    holdBatchBusy = true
                    viewLifecycleOwner.lifecycleScope.launch {
                        try {
                            val removed = withContext(Dispatchers.IO) {
                                mode == HailData.workingMode && (!AppManager.isAppFrozen(pkg) ||
                                    (AppManager.setAppFrozen(pkg, false) && !AppManager.isAppFrozen(pkg)))
                            }
                            if (removed) removeCheckedApp(pkg)
                            else HUI.showToast(R.string.permission_denied)
                        } finally { holdBatchBusy = false }
                    }
                }
            }
        }.setNeutralButton(R.string.suite_app_controls) { _, _ ->
            activity.openSuiteApp(pkg)
        }.setNegativeButton(android.R.string.cancel, null).show()
        return true
    }

    private fun tagDialog(info: AppInfo) {
        val checkedItems = BooleanArray(HailData.tags.size) { index ->
            HailData.tags[index].second in info.tagIdList
        }
        SpringDialogBuilder(activity).setTitle(R.string.action_tag_set).setMultiChoiceItems(
            HailData.tags.map { it.first }.toTypedArray(), checkedItems
        ) { _, index, isChecked ->
            checkedItems[index] = isChecked
        }.setPositiveButton(android.R.string.ok) { _, _ ->
            info.tagIdList.clear()
            checkedItems.forEachIndexed { index, checked ->
                if (checked) info.tagIdList.add(HailData.tags[index].second)
            }
            if (info.tagIdList.isEmpty()) {
                removeCheckedApp(info.packageName, false)
            }
            HailData.saveApps()
            updateCurrentList()
        }.setNeutralButton(R.string.action_tag_add) { _, _ ->
            showTagDialog(listOf(info))
        }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun deselect(update: Boolean = true) {
        selectedList.clear()
        if (!update) return
        updateCurrentList()
        updateBarTitle()
    }

    private fun onMultiSelect() {
        SpringDialogBuilder(activity).setTitle(
            getString(
                R.string.msg_selected, selectedList.size.toString()
            )
        ).setItems(
            intArrayOf(
                R.string.action_freeze,
                R.string.action_unfreeze,
                R.string.action_tag_set,
                R.string.action_export_clipboard,
                R.string.action_remove_home,
                R.string.action_unfreeze_remove_home
            ).map { getString(it) }.toTypedArray()
        ) { _, which ->
            when (which) {
                0 -> {
                    setListFrozen(true, selectedList.toList())
                    deselect()
                }

                1 -> {
                    setListFrozen(false, selectedList.toList())
                    deselect()
                }

                2 -> triStateTagDialog()

                3 -> {
                    exportToClipboard(selectedList)
                    deselect()
                }

                4 -> {
                    selectedList.forEach { removeCheckedApp(it.packageName, false) }
                    HailData.saveApps()
                    deselect()
                }

                5 -> {
                    if (holdBatchBusy || HailData.workingMode == HailData.MODE_DEFAULT) return@setItems
                    val packages = selectedList.map { it.packageName }
                    val mode = HailData.workingMode
                    holdBatchBusy = true
                    viewLifecycleOwner.lifecycleScope.launch {
                        try {
                            val removed = withContext(Dispatchers.IO) {
                                packages.filter { pkg ->
                                    mode == HailData.workingMode &&
                                        (!AppManager.isAppFrozen(pkg) ||
                                            (AppManager.setAppFrozen(pkg, false) && !AppManager.isAppFrozen(pkg)))
                                }
                            }
                            removed.forEach { removeCheckedApp(it, false) }
                            HailData.saveApps()
                            if (removed.size != packages.size) HUI.showToast("${packages.size - removed.size} operations failed", true)
                            deselect()
                        } finally { holdBatchBusy = false }
                    }
                }
            }
        }.setNegativeButton(R.string.action_deselect) { _, _ ->
            deselect()
        }.setNeutralButton(R.string.action_select_all) { _, _ ->
            selectedList.addAll(pagerAdapter.visibleApps.filterNot { it in selectedList })
            updateCurrentList()
            updateBarTitle()
            onMultiSelect()
        }.show()
    }

    private fun triStateTagDialog() {
        val initialStates = Array(HailData.tags.size) { index ->
            val tagId = HailData.tags[index].second
            when (selectedList.count { tagId in it.tagIdList }) {
                selectedList.size -> ToggleableState.On
                0 -> ToggleableState.Off
                else -> ToggleableState.Indeterminate
            }
        }
        val states = mutableStateListOf(*initialStates)
        SpringDialogBuilder(activity).setTitle(R.string.action_tag_set).setView(ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { AppTheme { TriStateTagList(initialStates, states) } }
        }).setPositiveButton(android.R.string.ok) { _, _ ->
            selectedList.forEach {
                states.forEachIndexed { index, state ->
                    val tagId = HailData.tags[index].second
                    when (state) {
                        ToggleableState.On -> {
                            if (tagId !in it.tagIdList) it.tagIdList.add(tagId)
                        }

                        ToggleableState.Off -> it.tagIdList.remove(tagId)
                        ToggleableState.Indeterminate -> {}
                    }
                }
                if (it.tagIdList.isEmpty()) removeCheckedApp(it.packageName, false)
            }
            HailData.saveApps()
            deselect()
        }.setNeutralButton(R.string.action_tag_add) { _, _ ->
            showTagDialog(selectedList)
        }.setNegativeButton(android.R.string.cancel, null).show()
    }

    @Composable
    private fun TriStateTagList(initialStates: Array<ToggleableState>, states: MutableList<ToggleableState>) = Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        HailData.tags.forEachIndexed { index, tag ->
            Row(modifier = Modifier.fillMaxWidth().springClickable {
                states[index] = if (initialStates[index] == ToggleableState.Indeterminate) when (states[index]) {
                    ToggleableState.On -> ToggleableState.Off
                    ToggleableState.Off -> ToggleableState.Indeterminate
                    ToggleableState.Indeterminate -> ToggleableState.On
                }
                else if (states[index] == ToggleableState.On) ToggleableState.Off
                else ToggleableState.On
            }.padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                TriStateCheckbox(
                    state = states[index],
                    onClick = null,
                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.secondary)
                )
                Spacer(modifier = Modifier.width(24.dp))
                Text(
                    text = tag.first,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }

    private fun launchApp(packageName: String) {
        startActivity(HailApi.getIntentForPackage(HailApi.ACTION_LAUNCH, packageName))
    }

    private fun setListFrozen(
        frozen: Boolean, list: List<AppInfo> = HailData.checkedList, quick: Boolean = false
    ) {
        if (holdBatchBusy) return
        if (HailData.workingMode == HailData.MODE_DEFAULT) {
            SpringDialogBuilder(activity).setMessage(R.string.msg_guide)
                .setPositiveButton(android.R.string.ok, null).show()
            return
        } else if (HailData.workingMode == HailData.MODE_SHIZUKU_HIDE) {
            runCatching { HShizuku.isRoot }.onSuccess {
                if (!it) {
                    SpringDialogBuilder(activity).setMessage(R.string.shizuku_hide_adb)
                        .setPositiveButton(android.R.string.ok, null).show()
                    return
                }
            }
        }
        run {
            val mode = HailData.workingMode
            val snapshot = list.toList()
            holdBatchBusy = true
            val progress = SpringDialogBuilder(requireContext()).setView(R.layout.dialog_progress)
                .setCancelable(false).show()
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val outcome = withContext(Dispatchers.IO) {
                        if (mode != HailData.workingMode) return@withContext Pair(false, null)
                        val filtered = snapshot.filter {
                            coroutineContext.ensureActive()
                            (!quick || it.applicationInfo != null) && AppManager.isAppFrozen(it.packageName) != frozen
                        }
                        if (quick && filtered.isEmpty()) Pair(true, null)
                        else Pair(false, AppManager.setListFrozen(frozen, *filtered.toTypedArray()))
                    }
                    if (outcome.first) HUI.showToast(R.string.nothing_here)
                    else if (outcome.second == null) HUI.showToast(R.string.permission_denied)
                    else HUI.showToast(if (frozen) R.string.msg_freeze else R.string.msg_unfreeze, outcome.second!!)
                    updateCurrentList()
                } finally {
                    progress.dismiss()
                    holdBatchBusy = false
                }
            }
            return
        }

    }

    private fun showTagDialog(list: List<AppInfo>? = null) {
        val tabLayout = tabs ?: return  // The view has been destroyed; return directly.
        val homeAdapter = adapter ?: return

        val binding = DialogInputBinding.inflate(layoutInflater)
        binding.inputLayout.setHint(R.string.tag)
        list ?: binding.editText.setText(tag?.first ?: "")
        SpringDialogBuilder(activity).setTitle(if (list != null) R.string.action_tag_add else R.string.action_tag_set)
            .setView(binding.root).setPositiveButton(android.R.string.ok) { _, _ ->
                val tagName = binding.editText.text.toString()
                val tagId = if (list != null) HailData.nextTagId() else
                    HailData.tags.getOrNull(tabLayout.selectedTabPosition)?.second ?: return@setPositiveButton
                if (tagName.isBlank() || HailData.tags.any { it.first == tagName && (list != null || it.second != tagId) }) return@setPositiveButton
                if (list != null) { // Add tag
                    HailData.tags.add(tagName to tagId)
                    homeAdapter.notifyItemInserted(homeAdapter.itemCount - 1)
                    if (query.isEmpty() && tabLayout.tabCount == 2) tabLayout.isVisible = true
                    if (list == selectedList) triStateTagDialog() else tagDialog(list.first())
                } else { // Rename tag
                    val position = tabLayout.selectedTabPosition
                    val defaultTab = position == 0
                    val oldTagId = HailData.tags[position].second
                    HailData.tags[position] = tagName to if (defaultTab) 0 else tagId
                    if (!defaultTab) {
                        currentHomeGroup.forEach {
                            val index = it.tagIdList.indexOf(oldTagId)
                            if (index != -1) it.tagIdList[index] = tagId
                        }
                        HailData.saveApps()
                    }
                    homeAdapter.notifyItemChanged(position)
                }
                HailData.saveTags()
            }.apply {
                val position = tabLayout.selectedTabPosition
                if (list != null || position == 0) return@apply
                setNeutralButton(R.string.action_tag_remove) { _, _ ->
                    val tagIdToRemove = HailData.tags[position].second
                    currentHomeGroup.forEach {
                        if (it.tagIdList.remove(tagIdToRemove) && it.tagIdList.isEmpty()) {
                            removeCheckedApp(it.packageName, false)
                        }
                    }
                    HailData.tags.removeAt(position)
                    homeAdapter.notifyItemRemoved(position)
                    if (tabLayout.tabCount == 1) tabLayout.isVisible = false
                    HailData.saveApps()
                    HailData.saveTags()
                }
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun exportToClipboard(list: List<AppInfo>) {
        if (list.isEmpty()) return
        HUI.copyText(if (list.size > 1) JSONArray().run {
            list.forEach { put(it.packageName) }
            toString()
        } else list[0].packageName)
        HUI.showToast(
            R.string.msg_exported, if (list.size > 1) list.size.toString() else list[0].name
        )
    }

    private fun importFromClipboard() = runCatching {
        val str = HUI.pasteText() ?: throw IllegalArgumentException()
        val json = if (str.contains('[')) JSONArray(
            str.substring(
                str.indexOf('[')..str.indexOf(']', str.indexOf('['))
            )
        )
        else JSONArray().put(str)
        var i = 0
        for (index in 0 until json.length()) {
            val pkg = json.getString(index)
            if (HPackages.getApplicationInfoOrNull(pkg) != null && !HailData.isChecked(pkg)) {
                HailData.addCheckedApp(pkg, tag?.second ?: 0, false)
                i++
            }
        }
        if (i > 0) {
            HailData.saveApps()
            updateCurrentList()
        }
        HUI.showToast(getString(R.string.msg_imported, i.toString()))
    }

    private suspend fun importFrozenApp() = withContext(Dispatchers.IO) {
        HPackages.getInstalledApplications().map { it.packageName }
            .filter { AppManager.isAppFrozen(it) && !HailData.isChecked(it) }
            .onEach { HailData.addCheckedApp(it, tag?.second ?: 0, false) }.size
    }

    private fun removeCheckedApp(packageName: String, saveApps: Boolean = true) {
        HailData.removeCheckedApp(packageName, saveApps)
        if (saveApps) updateCurrentList()
    }

    private fun MenuItem.updateIcon() = icon?.setTint(
        MaterialColors.getColor(
            activity.findViewById(R.id.toolbar),
            if (multiselect) androidx.appcompat.R.attr.colorPrimary else com.google.android.material.R.attr.colorOnSurface
        )
    )

    override fun onMenuItemSelected(item: MenuItem): Boolean {
        // Do not act on stale results while a new search is loading.
        if (query.isNotEmpty() && homeLoad?.isActive == true && item.itemId in setOf(
            R.id.action_freeze_current, R.id.action_unfreeze_current, R.id.action_export_current
        )) return true
        when (item.itemId) {
            R.id.action_multiselect -> {
                multiselect = !multiselect
                item.updateIcon()
                if (multiselect) {
                    updateCurrentList()
                    updateBarTitle()
                    HUI.showToast(R.string.tap_to_select)
                } else deselect()
            }

            R.id.frost_home_batch -> if (selectedList.isNotEmpty()) onMultiSelect()
            R.id.frost_home_batch_panel -> showFrostBatch()
            R.id.action_freeze_current -> setListFrozen(true, currentHomeGroup.filterNot { it.whitelisted })

            R.id.action_unfreeze_current -> setListFrozen(false, currentHomeGroup)
            R.id.action_freeze_all -> setListFrozen(true)
            R.id.action_unfreeze_all -> setListFrozen(false)
            R.id.action_freeze_non_whitelisted -> setListFrozen(true, HailData.checkedList.filterNot { it.whitelisted })

            R.id.action_import_clipboard -> importFromClipboard()
            R.id.action_import_frozen -> lifecycleScope.launch {
                val size = importFrozenApp()
                if (size > 0) {
                    HailData.saveApps()
                    updateCurrentList()
                }
                HUI.showToast(getString(R.string.msg_imported, size.toString()))
            }

            R.id.action_export_current -> exportToClipboard(currentHomeGroup)
            R.id.action_export_all -> exportToClipboard(HailData.checkedList)
        }
        return false
    }

    private var homeSearchExpanded = false

    override fun onCreateMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.menu_home, menu)
        menu.add(0, R.id.frost_home_batch_panel, 0, R.string.frost_batch)
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        menu.add(0, R.id.frost_home_batch, 0, R.string.frost_selection_options)
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        val searchItem = menu.findItem(R.id.action_search)
        searchItem.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem): Boolean {
                homeSearchExpanded = true
                updateBarTitle()
                return true
            }
            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                homeSearchExpanded = false
                updateBarTitle()
                return true
            }
        })
        val searchView = searchItem.actionView as SearchView
        if (HailData.nineKeySearch) {
            val editText = searchView.findViewById<EditText>(androidx.appcompat.R.id.search_src_text)
            editText.inputType = InputType.TYPE_CLASS_PHONE
        }
        val restoredSearch = homeSearchExpanded || query.isNotBlank()
        if (restoredSearch) {
            val restoredQuery = query
            searchItem.expandActionView()
            searchView.setQuery(restoredQuery, false)
            searchView.clearFocus()
            query = restoredQuery
        }
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            private var inited = restoredSearch
            override fun onQueryTextChange(newText: String): Boolean {
                if (inited) {
                    query = newText
                    tabs?.run {
                        isVisible = query.isEmpty() && tabCount > 1
                    }
                    updateCurrentList(searching = true)
                } else inited = true
                return true
            }

            override fun onQueryTextSubmit(query: String): Boolean = true
        })
        menu.findItem(R.id.action_multiselect).updateIcon()
    }

    override fun onDestroyView() {
        (activity as? com.aistra.hail.ui.main.MainActivity)?.setHomeFreezeShortcut(this, null)
        homeLoad?.cancel()
        dashboardLoad?.cancel()
        homeMetadata = null
        homeMetadataCatalog = null
        submittedHomeRows = null
        homeRequest = null
        lastCompletedRequest = null
        currentWarmKey = null
        binding.recyclerView.adapter = null
        dashboardItem = null
        pagerAdapter.onDestroy()
        super.onDestroyView()
        _binding = null
    }
}