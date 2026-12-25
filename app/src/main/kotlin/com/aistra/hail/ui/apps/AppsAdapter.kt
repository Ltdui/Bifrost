package com.aistra.hail.ui.apps

import dev.pranav.applock.ui.theme.BifrostGlass
import androidx.core.content.ContextCompat
import dev.pranav.applock.R as LockR

import android.content.pm.ApplicationInfo
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.aistra.hail.R
import com.aistra.hail.app.HailData
import com.aistra.hail.databinding.ItemAppsBinding
import com.aistra.hail.utils.AppIconCache
import com.aistra.hail.utils.HPackages
import com.google.android.material.color.MaterialColors
import com.google.android.material.checkbox.MaterialCheckBox
import kotlinx.coroutines.Job

internal class AppsAdapter(
    private val feature: UnifiedFeature,
    private val onBrowse: (FrostAppRow) -> Unit,
    private val onHomeCheck: (String, Boolean) -> Unit,
    private val onBatchCheck: (String, Boolean) -> Unit,
    private val onFreeze: (FrostAppRow) -> Unit,
    private val onLock: (FrostAppRow) -> Unit,
    private val onNetwork: (FrostAppRow) -> Unit,
    private val onNetworkDetails: (FrostAppRow) -> Unit,

) : ListAdapter<FrostAppRow, AppsAdapter.ViewHolder>(DIFF) {
    private val stableIds = mutableMapOf<String, Long>()
    private var nextStableId = 0L
    private var palette: UnifiedControlPalette? = null
    init { setHasStableIds(true); stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY }
    override fun getItemId(position: Int): Long =
        stableIds.getOrPut(getItem(position).info.packageName) { nextStableId++ }
    private var mode = FrostAppsMode.Browse
    private var batch = emptySet<String>()
    private var busy = emptySet<String>()
    private var busyFeature: UnifiedFeature? = null
    fun busyPackages(packages: Set<String>, feature: UnifiedFeature? = null) {
        val changed = (busy - packages) + (packages - busy)
        busy = packages
        busyFeature = feature
        currentList.forEachIndexed { index, row ->
            if (row.info.packageName in changed) notifyItemChanged(index, CONTROLS)
        }
    }


    fun selection(value: FrostAppsMode, packages: Set<String>) {
        val new = packages.toSet()
        val old = batch
        if (mode != value) {
            mode = value
            batch = new
            notifyItemRangeChanged(0, itemCount, SELECTION)
        } else if (old != new) {
            batch = new
            val changed = (old - new) + (new - old)
            currentList.forEachIndexed { i, row ->
                if (row.info.packageName in changed) notifyItemChanged(i, SELECTION)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder = ViewHolder(
        ItemAppsBinding.inflate(LayoutInflater.from(parent.context), parent, false).apply {
            if (BifrostGlass.enabled(parent.context)) root.apply {
                setCardBackgroundColor(ContextCompat.getColor(context, LockR.color.bf_glass_card_start))
                setStrokeColor(ContextCompat.getColor(context, LockR.color.bf_glass_border))
                strokeWidth = resources.displayMetrics.density.toInt().coerceAtLeast(1)
            }
        },
        palette ?: UnifiedControlPalette(parent.context).also { palette = it },
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bindInfo(this, getItem(position))

    override fun onBindViewHolder(holder: ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty() && payloads.all { it == SELECTION || it is Int }) {
            val changes = payloads.filterIsInstance<Int>().fold(0) { a, b -> a or b }
            holder.bindPartial(getItem(position), changes, payloads.contains(SELECTION))
        } else super.onBindViewHolder(holder, position, payloads)
    }

    override fun onViewRecycled(holder: ViewHolder) {
        holder.recycle()
        super.onViewRecycled(holder)
    }

    // No captured Fragment or adapter: this holder may be reused after a tab's
    // view is destroyed. The bound adapter and row exist only while bound.
    class ViewHolder(private val binding: ItemAppsBinding, private val palette: UnifiedControlPalette) : RecyclerView.ViewHolder(binding.root) {
        private var owner: AppsAdapter? = null
        private var row: FrostAppRow? = null
        val info: ApplicationInfo? get() = row?.info
        val appName: String? get() = row?.name
        private var iconJob: Job? = null
        private var updating = false
        private var checkBox: MaterialCheckBox? = null
        private var renderedFeature: UnifiedFeature? = null
        private var renderedGlyph: SectionGlyph? = null

        init {
            binding.root.setOnClickListener {
                val adapter = owner ?: return@setOnClickListener
                val current = row ?: return@setOnClickListener
                if (bindingAdapterPosition == RecyclerView.NO_POSITION || bindingAdapter !== adapter)
                    return@setOnClickListener
                if (adapter.mode == FrostAppsMode.Browse) adapter.onBrowse(current)
                else { bindSelection(); checkBox?.toggle() }
            }
            binding.root.isLongClickable = true
            binding.sectionControl.setOnClickListener {
                withRow { adapter, value ->
                    when (adapter.feature) {
                        UnifiedFeature.Freeze -> adapter.onFreeze(value)
                        UnifiedFeature.Lock -> adapter.onLock(value)
                        UnifiedFeature.Network -> adapter.onNetwork(value)
                    }
                }
            }

        }

        private fun withRow(action: (AppsAdapter, FrostAppRow) -> Unit) {
            val adapter = owner ?: return
            val current = row ?: return
            if (bindingAdapterPosition == RecyclerView.NO_POSITION || bindingAdapter !== adapter ||
                current.info.packageName in adapter.busy || adapter.mode != FrostAppsMode.Browse) return
            action(adapter, current)
        }

        private fun ensureCheckBox(): MaterialCheckBox = checkBox ?: (
            binding.appStarStub.inflate() as MaterialCheckBox
        ).also { box ->
            checkBox = box
            box.setOnCheckedChangeListener { _, checked ->
                val adapter = owner ?: return@setOnCheckedChangeListener
                val current = row ?: return@setOnCheckedChangeListener
                if (updating || bindingAdapterPosition == RecyclerView.NO_POSITION || bindingAdapter !== adapter)
                    return@setOnCheckedChangeListener
                when (adapter.mode) {
                    FrostAppsMode.HomeList -> adapter.onHomeCheck(current.info.packageName, checked)
                    FrostAppsMode.Batch -> adapter.onBatchCheck(current.info.packageName, checked)
                    FrostAppsMode.Browse -> Unit
                }
            }
        }

        fun recycle() {
            binding.root.resetPressFeedback()
            owner = null
            row = null
            iconJob?.cancel()
            iconJob = null
            binding.appIcon.setImageDrawable(null)
            checkBox?.isVisible = false
        }

        fun bindInfo(adapter: AppsAdapter, value: FrostAppRow) {
            iconJob?.cancel()
            binding.appIcon.setImageDrawable(null)
            owner = adapter
            row = value
            if (renderedFeature != adapter.feature) {
                renderedFeature = adapter.feature
                binding.root.isLongClickable = adapter.feature == UnifiedFeature.Freeze
                binding.sectionControl.setOnLongClickListener(if (adapter.feature == UnifiedFeature.Network)
                    android.view.View.OnLongClickListener {
                        withRow { bound, current -> bound.onNetworkDetails(current) }
                        true
                    } else null)
                binding.sectionControl.isLongClickable = adapter.feature == UnifiedFeature.Network
                androidx.core.view.ViewCompat.removeAccessibilityAction(binding.sectionControl,
                    androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_LONG_CLICK.id)
                if (adapter.feature == UnifiedFeature.Network) {
                    androidx.core.view.ViewCompat.replaceAccessibilityAction(binding.sectionControl,
                        androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_LONG_CLICK,
                        binding.root.context.getString(R.string.unified_fw_options)) { _, _ ->
                        withRow { bound, current -> bound.onNetworkDetails(current) }
                        true
                    }
                }
            }
            val info = value.info
            val row = value
            val ctx = binding.root.context
            if (info.sourceDir != null) iconJob = AppIconCache.loadIconBitmapAsync(
                ctx, info, HPackages.myUserId, binding.appIcon, HailData.grayscaleIcon && row.frozen
            )
            binding.appName.text = row.name
            binding.appName.setTextColor(MaterialColors.getColor(binding.appName,
                if (!row.installed) androidx.appcompat.R.attr.colorError
                else com.google.android.material.R.attr.colorOnSurface))
            binding.appDesc.text = info.packageName

            bindControls(CONTROLS)
            bindSelection()
        }

        fun bindPartial(value: FrostAppRow, changes: Int, selection: Boolean) {
            val old = row
            row = value
            if (old?.frozen != value.frozen && HailData.grayscaleIcon && value.info.sourceDir != null) {
                iconJob?.cancel()
                iconJob = AppIconCache.loadIconBitmapAsync(binding.root.context, value.info,
                    HPackages.myUserId, binding.appIcon, value.frozen)
            }
            if (changes != 0) bindControls(changes)
            if (selection) bindSelection()
        }

        private fun bindControls(changes: Int) {
            val current = row ?: return
            val adapter = owner ?: return
            val ctx = binding.root.context
            val pkg = current.info.packageName
            val busy = pkg in adapter.busy
            fun render(view: UnifiedControlView, feature: Int, type: UnifiedFeature, state: Int, active: Boolean,
                       pending: Boolean, eligible: Boolean) {
                val glyph = sectionGlyph(type, current.frozen, current.locked, current.networkMask,
                    current.networkConfirmed, current.networkPending)
                if (glyph != renderedGlyph) {
                    renderedGlyph = glyph
                    view.setImageResource(glyph.drawable)
                }
                val working = busy && adapter.busyFeature == type
                val label = ctx.getString(if (working) R.string.unified_working else if (!eligible) R.string.unified_unavailable else state)
                view.render(palette, active, pending, eligible && !busy,
                    ctx.getString(R.string.unified_control_desc, current.name, ctx.getString(feature), label), label,
                    working = working, animateWorking = working && adapter.busy.size == 1)
            }
            if (adapter.feature == UnifiedFeature.Freeze && changes and FREEZE != 0)
                render(binding.sectionControl, R.string.suite_freeze, UnifiedFeature.Freeze,
                    if (current.frozen) R.string.frost_apps_frozen else R.string.frost_apps_active,
                    current.frozen, false, current.installed && pkg != ctx.packageName)
            if (adapter.feature == UnifiedFeature.Lock && changes and LOCK != 0)
                render(binding.sectionControl, R.string.frost_app_lock, UnifiedFeature.Lock,
                    if (current.locked && !current.lockProtectionReady) R.string.unified_lock_paused
                    else if (current.locked) R.string.unified_locked else R.string.unified_unlocked,
                    current.locked, current.locked && !current.lockProtectionReady, current.lockEligible)
            if (adapter.feature == UnifiedFeature.Network && changes and NETWORK != 0) {
                val state = when {
                    current.networkConfirmed && current.networkMask == 3 -> R.string.unified_fw_confirmed
                    current.networkConfirmed -> R.string.unified_fw_partial
                    current.networkMask != 0 -> if (current.networkKnown) R.string.unified_fw_partial else R.string.unified_fw_pending
                    !current.networkKnown -> R.string.unified_fw_unknown
                    else -> R.string.unified_rule_off
                }
                render(binding.sectionControl, R.string.hail_fw_title, UnifiedFeature.Network, state,
                    current.networkConfirmed, (current.networkMask != 0 || current.networkPending) && !current.networkConfirmed,
                    current.networkEligible)
            }
        }

        fun bindSelection() {
            val adapter = owner ?: return
            val current = row ?: return
            val browse = adapter.mode == FrostAppsMode.Browse
            binding.sectionControl.isVisible = browse
            if (browse) {
                checkBox?.isVisible = false
                return // a normal browse row never creates a hidden checkbox
            }
            updating = true
            try {
                ensureCheckBox().apply {
                    isChecked = when (adapter.mode) {
                        FrostAppsMode.HomeList -> HailData.isChecked(current.info.packageName)
                        FrostAppsMode.Batch -> current.info.packageName in adapter.batch
                        FrostAppsMode.Browse -> false
                    }
                    contentDescription = context.getString(
                        if (adapter.mode == FrostAppsMode.Batch) R.string.frost_apps_batch_check else R.string.frost_apps_home_check,
                        current.name,
                    )
                    isVisible = true
                }
            } finally { updating = false }
        }
    }

    companion object {
        private const val SELECTION = "frost_selection"
        private const val FREEZE = 1
        private const val LOCK = 2
        private const val NETWORK = 4
        private const val CONTROLS = FREEZE or LOCK or NETWORK
        private val DIFF = object : DiffUtil.ItemCallback<FrostAppRow>() {
            override fun areItemsTheSame(oldItem: FrostAppRow, newItem: FrostAppRow) =
                oldItem.info.packageName == newItem.info.packageName

            private fun sameMetadata(old: FrostAppRow, new: FrostAppRow) =
                old.name == new.name && old.installed == new.installed && old.info.icon == new.info.icon &&
                    old.info.sourceDir == new.info.sourceDir
            override fun areContentsTheSame(oldItem: FrostAppRow, newItem: FrostAppRow) =
                sameMetadata(oldItem, newItem) && changes(oldItem, newItem) == 0
            private fun changes(old: FrostAppRow, new: FrostAppRow): Int {
                var bits = 0
                if (old.frozen != new.frozen) bits = bits or FREEZE
                if (old.locked != new.locked || old.lockEligible != new.lockEligible ||
                    old.lockProtectionReady != new.lockProtectionReady) bits = bits or LOCK
                if (old.networkMask != new.networkMask || old.networkEligible != new.networkEligible ||
                    old.networkConfirmed != new.networkConfirmed || old.networkKnown != new.networkKnown ||
                    old.networkPending != new.networkPending) bits = bits or NETWORK
                return bits
            }
            override fun getChangePayload(oldItem: FrostAppRow, newItem: FrostAppRow): Any? =
                if (sameMetadata(oldItem, newItem)) changes(oldItem, newItem) else null
        }
    }
}
