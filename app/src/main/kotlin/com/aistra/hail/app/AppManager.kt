package com.aistra.hail.app

import android.content.Intent
import com.aistra.hail.BuildConfig
import com.aistra.hail.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppManager {
    val lockScreen: Boolean
        get() = when {
            HailData.workingMode.startsWith(HailData.OWNER) -> HPolicy.lockScreen
            HailData.workingMode.startsWith(HailData.DHIZUKU) -> HDhizuku.lockScreen
            HailData.workingMode.startsWith(HailData.SU) -> HShell.lockScreen
            HailData.workingMode.startsWith(HailData.SHIZUKU) -> HShizuku.lockScreen
            else -> false
        }

    fun isAppFrozen(packageName: String): Boolean = when {
        HailData.workingMode.endsWith(HailData.STOP) -> HPackages.isAppStopped(packageName)
        HailData.workingMode.endsWith(HailData.DISABLE) -> HPackages.isAppDisabled(packageName)
        HailData.workingMode.endsWith(HailData.HIDE) -> HPackages.isAppHidden(packageName)
        HailData.workingMode.endsWith(HailData.SUSPEND) -> HPackages.isAppSuspended(packageName)
        else -> HPackages.isAppDisabled(packageName)
                || HPackages.isAppHidden(packageName)
                || HPackages.isAppSuspended(packageName)
    }

    // Presentation-only snapshot; privileged operations still use the live package query.
    fun isSnapshotFrozen(info: android.content.pm.ApplicationInfo, mode: String): Boolean {
        fun hidden() = (android.content.pm.ApplicationInfo::class.java.getField("privateFlags")
            .get(info) as Int) and 1 == 1
        fun suspended() = HTarget.N && info.flags and android.content.pm.ApplicationInfo.FLAG_SUSPENDED != 0
        return when {
            mode.endsWith(HailData.STOP) -> info.flags and android.content.pm.ApplicationInfo.FLAG_STOPPED != 0
            mode.endsWith(HailData.DISABLE) -> !info.enabled
            mode.endsWith(HailData.HIDE) -> hidden()
            mode.endsWith(HailData.SUSPEND) -> suspended()
            else -> !info.enabled || hidden() || suspended()
        }
    }

    fun setListFrozen(frozen: Boolean, vararg appInfo: AppInfo): String? {
        val mode = HailData.workingMode
        val excludeMe = appInfo.distinctBy { it.packageName }.filter { it.packageName != BuildConfig.APPLICATION_ID }
        var succeeded = 0
        var failed = 0
        var name = ""
        excludeMe.forEach {
            val done = runCatching {
                mode == HailData.workingMode && (isAppFrozen(it.packageName) == frozen ||
                    (setAppFrozen(it.packageName, frozen) && isAppFrozen(it.packageName) == frozen))
            }.getOrDefault(false)
            if (done) { succeeded++; name = it.name.toString() }
            else failed++
        }
        return when {
            failed > 0 && succeeded == 0 -> null
            failed > 0 -> "$succeeded ($failed failed)"
            succeeded == 1 -> name
            else -> succeeded.toString()
        }
    }

    fun setAppFrozen(packageName: String, frozen: Boolean): Boolean =
        (packageName != BuildConfig.APPLICATION_ID && when (HailData.workingMode) {
            HailData.MODE_OWNER_HIDE -> HPolicy.setAppHidden(packageName, frozen)
            HailData.MODE_OWNER_SUSPEND -> HPolicy.setAppSuspended(packageName, frozen)
            HailData.MODE_DHIZUKU_HIDE -> HDhizuku.setAppHidden(packageName, frozen)
            HailData.MODE_DHIZUKU_SUSPEND -> HDhizuku.setAppSuspended(packageName, frozen)
            HailData.MODE_SU_STOP -> !frozen || HShell.forceStopApp(packageName)
            HailData.MODE_SU_DISABLE -> HShell.setAppDisabled(packageName, frozen)
            HailData.MODE_SU_HIDE -> HShell.setAppHidden(packageName, frozen)
            HailData.MODE_SU_SUSPEND -> HShell.setAppSuspended(packageName, frozen)
            HailData.MODE_SHIZUKU_STOP -> !frozen || HShizuku.forceStopApp(packageName)
            HailData.MODE_SHIZUKU_DISABLE -> HShizuku.setAppDisabled(packageName, frozen)
            HailData.MODE_SHIZUKU_HIDE -> HShizuku.setAppHidden(packageName, frozen)
            HailData.MODE_SHIZUKU_SUSPEND -> HShizuku.setAppSuspended(packageName, frozen)
            HailData.MODE_ISLAND_HIDE -> HIsland.setAppHidden(packageName, frozen)
            HailData.MODE_ISLAND_SUSPEND -> HIsland.setAppSuspended(packageName, frozen)
            HailData.MODE_PRIVAPP_STOP -> !frozen || HPackages.forceStopApp(packageName)
            HailData.MODE_PRIVAPP_DISABLE -> HPackages.setAppDisabled(packageName, frozen)
            else -> false
        }).also { if (it) InstalledAppsRepository.markDirty() }

    /** Owner/Dhizuku submissions are pending, not success. Only a confirmed
     * synchronous result returns true; the private receiver handles async status. */
    suspend fun uninstallApp(packageName: String): Boolean {
        val mode = HailData.workingMode
        val result = withContext(Dispatchers.IO) {
            when {
                mode.startsWith(HailData.OWNER) -> if (HPolicy.uninstallApp(packageName)) 1 else 0
                mode.startsWith(HailData.DHIZUKU) -> if (HDhizuku.uninstallApp(packageName)) 1 else 0
                mode.startsWith(HailData.SU) -> if (HShell.uninstallApp(packageName))
                    if (HPackages.isAppUninstalled(packageName)) 2 else 1 else 0
                mode.startsWith(HailData.SHIZUKU) -> if (HShizuku.uninstallApp(packageName))
                    if (HPackages.isAppUninstalled(packageName)) 2 else 1 else 0
                else -> 0
            }
        }
        if (result == 1) {
            HUI.showToast("Uninstall requested; waiting for confirmation")
            return false
        }
        if (result == 2) {
            InstalledAppsRepository.markDirty()
            InstalledAppsRepository.requestRefresh()
            return true
        }
        HUI.startActivity(Intent.ACTION_DELETE, HPackages.packageUri(packageName))
        return false
    }

    fun reinstallApp(packageName: String): Boolean = when {
        HailData.workingMode.startsWith(HailData.SU) -> HShell.reinstallApp(packageName)
        HailData.workingMode.startsWith(HailData.SHIZUKU) -> HShizuku.reinstallApp(packageName)
        else -> false
    }

    suspend fun execute(command: String): Pair<Int, String?> = withContext(Dispatchers.IO) {
        when {
            HailData.workingMode.startsWith(HailData.SU) -> HShell.execute(command, true)
            HailData.workingMode.startsWith(HailData.SHIZUKU) -> HShizuku.execute(command)
            else -> 0 to null
        }
    }
}