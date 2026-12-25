package com.aistra.hail.ui.apps

import android.content.Context
import android.view.inputmethod.InputMethodManager
import com.aistra.hail.app.AppManager
import com.aistra.hail.app.HailData
import com.aistra.hail.utils.HPackages
import com.aistra.hail.utils.HShizuku
import com.aistra.hail.utils.InstalledAppsRepository
import dev.pranav.applock.SingleAppLockActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class UnifiedResult(val confirmed: Int, val failed: Int)

/** Revalidate against Android immediately before each operation; cached rows never authorize. */
internal suspend fun updateFrozen(context: Context, packages: Set<String>, frozen: Boolean): UnifiedResult =
    withContext(Dispatchers.IO) {
        val mode = HailData.workingMode
        if (mode == HailData.MODE_DEFAULT || (mode == HailData.MODE_SHIZUKU_HIDE &&
                runCatching { !HShizuku.isRoot }.getOrDefault(true))) return@withContext UnifiedResult(0, packages.size)
        var ok = 0
        for (pkg in packages) {
            if (runCatching {
                    HailData.workingMode == mode && pkg != context.packageName &&
                        !HPackages.isAppUninstalled(pkg) &&
                        (AppManager.isAppFrozen(pkg) == frozen ||
                            (AppManager.setAppFrozen(pkg, frozen) && AppManager.isAppFrozen(pkg) == frozen))
                }.getOrDefault(false)) ok++
        }
        InstalledAppsRepository.markDirty()
        InstalledAppsRepository.requestRefresh(force = true)
        UnifiedResult(ok, packages.size - ok)
    }

internal suspend fun eligibleForLock(context: Context, packages: Set<String>): Set<String> =
    withContext(Dispatchers.IO) {
        val keyboards = context.getSystemService(InputMethodManager::class.java)
            ?.inputMethodList.orEmpty().mapTo(hashSetOf()) { it.packageName }
        packages.filterTo(hashSetOf()) { it !in keyboards && SingleAppLockActivity.isEligible(context, it) }
    }
