package com.aistra.hail.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import com.aistra.hail.firewall.FirewallPrefs
import com.aistra.hail.app.AppManager
import com.aistra.hail.app.HailData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Presentation metadata only. Never use this cache to authorize freeze, network or lock operations. */
internal data class CatalogEntry(
    val info: ApplicationInfo, val name: String, val internet: Boolean, val dedicatedUid: Boolean,
    val icon: CatalogIcon = CatalogIcon(info),
) {
    // Called only in background presentation projections; never used for enforcement.
    fun frozenIn(mode: String): Boolean = runCatching { AppManager.isSnapshotFrozen(info, mode) }.getOrDefault(false)
    val installed get() = info.flags and ApplicationInfo.FLAG_INSTALLED != 0
    val system get() = info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
}
internal class CatalogSnapshot(
    val entries: List<CatalogEntry>, val keyboards: Set<String>, val locale: String, val networkReady: Boolean = true,
) {
    val byPackage = entries.associateBy { it.info.packageName }
    private val dates = ConcurrentHashMap<String, Pair<Long, Long>>()
    // Called only on IO for optional install/update-time sorting.
    fun packageDates(pkg: String): Pair<Long, Long> = dates.getOrPut(pkg) {
        val info = HPackages.getUnhiddenPackageInfoOrNull(pkg)
        (info?.firstInstallTime ?: 0L) to (info?.lastUpdateTime ?: 0L)
    }
}

/**
 * Process-scoped, application-context-only cache. One background load at a time.
 * A refresh never clears the last successful snapshot. Package broadcasts and local
 * operations invalidate the presentation data; permission/security decisions stay live.
 */
internal object InstalledAppsRepository {
    private val state = MutableStateFlow<CatalogSnapshot?>(null)
    val snapshots = state.asStateFlow()
    private val loading = MutableStateFlow(false)
    val refreshing = loading.asStateFlow()
    val current get() = state.value
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val guard = Any()
    private val policy = CatalogRefreshPolicy()
    @Volatile private var context: Context? = null

    fun start(owner: Context) {
        val initialized = synchronized(guard) {
            if (context == null) {
                val app = owner.applicationContext
                context = app
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context, intent: Intent) {
                        if (intent.data?.schemeSpecificPart == app.packageName) return
                        markDirty()
                        requestRefresh()
                    }
                }
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_PACKAGE_ADDED)
                    addAction(Intent.ACTION_PACKAGE_REMOVED)
                    addAction(Intent.ACTION_PACKAGE_REPLACED)
                    addAction(Intent.ACTION_PACKAGE_CHANGED)
                    addDataScheme("package")
                }
                runCatching { ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED) }
                runCatching {
                    ContextCompat.registerReceiver(app, receiver, IntentFilter(Intent.ACTION_LOCALE_CHANGED),
                        ContextCompat.RECEIVER_NOT_EXPORTED)
                }
                true
            } else false
        }
        // A failed/partial cold scan may retry on another consumer start; a
        // complete warm cache is not refreshed just for screen initialization.
        if (initialized || state.value?.networkReady != true) requestRefresh()
    }

    fun markDirty() { synchronized(guard) { policy.invalidate() } }

    fun requestRefresh(force: Boolean = false) {
        val app = context ?: return
        val first = synchronized(guard) {
            policy.begin(SystemClock.elapsedRealtime(), force)?.also { loading.value = true }
        } ?: return
        scope.launch {
            var ticket: Long? = first
            while (ticket != null) {
                val active = ticket ?: break
                val result = runCatching {
                    android.os.Trace.beginSection("Bifrost:catalog-scan")
                    try { read(app, state.value) } finally { android.os.Trace.endSection() }
                }.getOrNull()
                if (result != null) state.value = result
                ticket = synchronized(guard) {
                    policy.finish(active, SystemClock.elapsedRealtime(), result != null)
                        .also { if (it == null) loading.value = false }
                }
            }
        }
    }

    private fun read(app: Context, previous: CatalogSnapshot?): CatalogSnapshot {
        val pm = app.packageManager
        val locale = Locale.getDefault().toLanguageTag()
        val basic = HPackages.getInstalledApplications().map { info ->
            val old = previous?.takeIf { it.locale == locale }?.byPackage?.get(info.packageName)
            val name = old?.takeIf {
                it.info.sourceDir == info.sourceDir && it.info.labelRes == info.labelRes &&
                    it.info.nonLocalizedLabel == info.nonLocalizedLabel
            }?.name ?: runCatching { info.loadLabel(pm).toString() }.getOrDefault(info.packageName)
            val icon = old?.takeIf { it.info.sourceDir == info.sourceDir &&
                it.info.icon == info.icon && it.info.uid == info.uid }?.icon ?: CatalogIcon(info)
            CatalogEntry(info, name, false, false, icon)
        }.sortedBy { it.name.lowercase() }
        val keyboards = runCatching<Set<String>> {
            app.getSystemService(InputMethodManager::class.java)?.inputMethodList.orEmpty()
                .mapTo(hashSetOf()) { it.packageName }
        }.getOrDefault(emptySet<String>())
        // Cold start: Home/Freeze/Lock can show labels immediately without waiting for
        // firewall-specific UID and INTERNET permission checks. On a warm refresh,
        // preserve the previous complete snapshot until the new one is ready.
        if (previous == null) state.value = CatalogSnapshot(basic, keyboards, locale, networkReady = false)
        val uidChecks = mutableMapOf<Int, Boolean>()
        val entries = basic.map { entry ->
            val info = entry.info
            val internet = entry.installed && runCatching {
                pm.checkPermission(android.Manifest.permission.INTERNET, info.packageName) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            val dedicated = entry.installed && uidChecks.getOrPut(info.uid) {
                runCatching { FirewallPrefs.isDedicatedAppUid(pm, info.uid) }.getOrDefault(false)
            }
            entry.copy(internet = internet, dedicatedUid = dedicated)
        }
        return CatalogSnapshot(entries, keyboards, locale)
    }
}
