package com.aistra.hail.work

import android.content.Context
import androidx.work.CoroutineWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.work.WorkerParameters
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.app.AppManager
import com.aistra.hail.app.HailData
import com.aistra.hail.services.AutoFreezeService
import com.aistra.hail.utils.HSystem

class AutoFreezeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val mode = HailData.workingMode
        val screenOff = inputData.getBoolean(HailData.ACTION_LOCK, true)
        if (screenOff && !HailData.autoFreezeAfterLock) return@withContext Result.success()
        if (screenOff && HSystem.isInteractive(applicationContext)) return@withContext Result.success() // new screen-off event schedules again
        if (HailData.skipWhileCharging && HSystem.isCharging(applicationContext)) return@withContext Result.retry()
        val notifying = if (HailData.skipNotifyingApp) AutoFreezeService.notifyingPackages() ?: return@withContext Result.retry()
            else emptySet()
        val snapshot = withContext(Dispatchers.Main.immediate) { HailData.checkedList.map { it.packageName to it.whitelisted } }
        var pending = false
        for ((pkg, whitelist) in snapshot) {
            if (isStopped || HailData.workingMode != mode) return@withContext Result.retry()
            if (pkg == applicationContext.packageName || whitelist ||
                AppManager.isAppFrozen(pkg) || pkg in notifying) continue
            if (screenOff && (HSystem.isInteractive(applicationContext) || !HailData.autoFreezeAfterLock))
                return@withContext Result.success()
            if (HailData.skipWhileCharging && HSystem.isCharging(applicationContext)) return@withContext Result.retry()
            if (HailData.skipForegroundApp && HSystem.isForegroundApp(applicationContext, pkg)) continue
            // Respect a whitelist/selection change since the work snapshot.
            if (!withContext(Dispatchers.Main.immediate) { HailData.checkedList.any { it.packageName == pkg && !it.whitelisted } }) continue
            if (!runCatching { AppManager.setAppFrozen(pkg, true) && AppManager.isAppFrozen(pkg) }.getOrDefault(false)) pending = true
        }
        withContext(Dispatchers.Main.immediate) { app.reconcileAutoFreezeFromHome() }
        return@withContext if (pending) {
            if (runAttemptCount < 4) Result.retry() else Result.failure()
        } else Result.success()
    }
}
