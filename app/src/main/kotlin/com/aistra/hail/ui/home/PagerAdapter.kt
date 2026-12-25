package com.aistra.hail.ui.home

import android.content.pm.ApplicationInfo
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.aistra.hail.R
import com.aistra.hail.app.AppInfo
import com.aistra.hail.app.AppManager
import com.aistra.hail.app.HailData
import com.aistra.hail.utils.AppIconCache
import com.aistra.hail.utils.HPackages.myUserId
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as MaterialR
import kotlinx.coroutines.Job

// Freeze/selection state is captured on submission, not read from mutable models on DiffUtil's worker.
internal data class HomeAppRow(
    val info: AppInfo,
    val application: ApplicationInfo?,
    val name: String,
    val state: HomeAppState,
    val selected: Boolean,
    val whitelisted: Boolean,
    val grayscale: Boolean,
    val fontSize: Float,
) {
    companion object {
        fun from(info: AppInfo, selected: Boolean, application: ApplicationInfo?,
            name: String): HomeAppRow {
            val st = when {
                application == null -> HomeAppState.Unavailable
                AppManager.isAppFrozen(info.packageName) -> HomeAppState.Frozen
                else -> HomeAppState.Active
            }
            return HomeAppRow(info, application, name, st, selected, info.whitelisted,
                HailData.grayscaleIcon, HailData.homeFontSize)
        }
    }
}

internal class PagerAdapter : ListAdapter<HomeAppRow, PagerAdapter.ViewHolder>(HomeDiff) {
    private val ids = mutableMapOf<String, Long>()
    private var nextId = 0L
    private val holders = mutableSetOf<ViewHolder>()
    val visibleApps: List<AppInfo> get() = currentList.map { it.info }
    lateinit var onItemClickListener: OnItemClickListener
    lateinit var onItemLongClickListener: OnItemLongClickListener

    init { setHasStableIds(true); stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY }

    override fun getItemId(position: Int): Long =
        ids.getOrPut(getItem(position).info.packageName) { nextId++ }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder = ViewHolder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_home, parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val row = getItem(position)
        holder.job?.cancel()
        holders.add(holder)
        val item = holder.itemView
        val frozen = row.state == HomeAppState.Frozen
        val active = row.state == HomeAppState.Active
        item.setOnClickListener { onItemClickListener.onItemClick(row.info) }
        item.setOnLongClickListener { onItemLongClickListener.onItemLongClick(row.info) }
        item.isSelected = row.selected
        item.contentDescription = if (row.whitelisted)
            item.context.getString(R.string.home_whitelisted_app, row.name) else row.name
        ViewCompat.setStateDescription(item, item.context.getString(when (row.state) {
            HomeAppState.Frozen -> R.string.frost_frozen
            HomeAppState.Active -> R.string.frost_active
            HomeAppState.Unavailable -> R.string.frost_not_installed
        }))
        holder.image.clearColorFilter()
        holder.image.setImageDrawable(item.context.packageManager.defaultActivityIcon)
        holder.job = row.application?.let {
            AppIconCache.loadIconBitmapAsync(item.context, it, myUserId, holder.image,
                row.grayscale && frozen)
        }
        holder.label.text = if (row.whitelisted) "🔒 ${row.name}" else row.name
        holder.label.setTextColor(MaterialColors.getColor(item, when {
            row.selected -> androidx.appcompat.R.attr.colorPrimary
            row.state == HomeAppState.Unavailable -> androidx.appcompat.R.attr.colorError
            else -> MaterialR.attr.colorOnSurface
        }))
        holder.label.setTextSize(TypedValue.COMPLEX_UNIT_SP, row.fontSize)
        holder.status.isVisible = active || frozen
        if (holder.status.isVisible) {
            holder.status.setImageResource(if (frozen) R.drawable.ic_round_frozen else R.drawable.ic_home_active)
            holder.status.imageTintList = ColorStateList.valueOf(MaterialColors.getColor(item,
                if (frozen) MaterialR.attr.colorOnPrimaryContainer else MaterialR.attr.colorOnSecondaryContainer))
            holder.status.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(MaterialColors.getColor(item,
                    if (frozen) MaterialR.attr.colorPrimaryContainer else MaterialR.attr.colorSecondaryContainer))
            }
        }
    }

    override fun onViewRecycled(holder: ViewHolder) {
        holder.job?.cancel()
        holder.job = null
        (holder.itemView as HomeAppPressView).resetPressFeedback()
        holders.remove(holder)
        super.onViewRecycled(holder)
    }

    fun onDestroy() {
        holders.forEach { it.job?.cancel() }
        holders.clear()
    }

    private object HomeDiff : DiffUtil.ItemCallback<HomeAppRow>() {
        override fun areItemsTheSame(oldItem: HomeAppRow, newItem: HomeAppRow) =
            oldItem.info.packageName == newItem.info.packageName

        override fun areContentsTheSame(oldItem: HomeAppRow, newItem: HomeAppRow) =
            oldItem.name == newItem.name && oldItem.state == newItem.state &&
                oldItem.selected == newItem.selected && oldItem.whitelisted == newItem.whitelisted &&
                oldItem.grayscale == newItem.grayscale && oldItem.fontSize == newItem.fontSize &&
                oldItem.application?.sourceDir == newItem.application?.sourceDir
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.app_icon)
        val label: TextView = view.findViewById(R.id.app_name)
        val status: ImageView = view.findViewById(R.id.home_app_status)
        var job: Job? = null
    }

    interface OnItemClickListener { fun onItemClick(info: AppInfo) }
    interface OnItemLongClickListener { fun onItemLongClick(info: AppInfo): Boolean }
}
