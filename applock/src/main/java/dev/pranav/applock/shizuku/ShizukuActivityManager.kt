package dev.pranav.applock.shizuku

import android.app.ActivityManager
import android.app.IActivityTaskManager
import android.app.TaskInfo
import android.content.*
import android.content.Context.RECEIVER_EXPORTED
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.Display
import android.view.IWindowManager
import dev.pranav.applock.core.utils.LogUtils
import dev.pranav.applock.data.repository.AppLockRepository
import dev.pranav.applock.data.repository.BackendImplementation
import dev.pranav.applock.services.AppLockManager
import dev.pranav.applock.services.isDeviceLocked
import dev.pranav.applock.services.foregroundPollDelay
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

class ShizukuActivityManager(
    private val context: Context,
    private val appLockRepository: AppLockRepository,
    private val onDetectionReady: (Boolean) -> Unit,
    private val onForegroundAppChanged: (String, String, Long) -> Unit
) {
    private val TAG = "ShizukuActivityManager"
    private var lastForegroundApp = ""
    private var shouldLockAppsOnReturn = false
    private var reportingReady = false
    private var homeReceiverRegistered = false
    private var running = false

    private fun reportReady(ready: Boolean) {
        if (reportingReady != ready) {
            reportingReady = ready
            onDetectionReady(ready)
        }
    }

    private val powerManager = context.getSystemService(PowerManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val checkForegroundRunnable = object : Runnable {
        override fun run() {
            if (!running || !powerManager.isInteractive) return
            try {
                checkForegroundApp()
            } catch (e: Exception) {
                reportReady(false)
                LogUtils.e(TAG, "Unhandled exception in foreground monitor", e)
            } finally {
                // No periodic callback while asleep. Screen-on and user-present
                // broadcasts restart immediately; binder changes are still observed by AutoBackend.
                foregroundPollDelay(running, powerManager.isInteractive, 175L)?.let {
                    handler.postDelayed(this, it)
                }
            }
        }
    }

    private val homeButtonReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_CLOSE_SYSTEM_DIALOGS -> {
                    if (!running || !powerManager.isInteractive ||
                        !appLockRepository.autoBackend.isSelected(BackendImplementation.SHIZUKU)) return
                    val currentTop = topActivity
                    if (currentTop != null && lastForegroundApp == currentTop.packageName && currentTop.className == "com.android.launcher3.uioverrides.QuickstepLauncher") {
                        AppLockManager.clearTemporarilyUnlockedApp()
                    }
                }

                Intent.ACTION_SCREEN_OFF -> {
                    if (!powerManager.isInteractive) {
                        shouldLockAppsOnReturn = true
                        lastForegroundApp = ""
                        handler.removeCallbacks(checkForegroundRunnable)
                    }
                }

                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    shouldLockAppsOnReturn = true
                    if (running && powerManager.isInteractive) startForegroundAppMonitoring()
                }
            }
        }
    }

    fun start(): Boolean {
        return try {
            if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) return false
            registerEventReceivers()
            running = true
            startForegroundAppMonitoring()
            true
        } catch (e: Exception) {
            Log.w(TAG, "Shizuku monitor could not start", e)
            false
        }
    }

    private fun registerEventReceivers() {
        if (homeReceiverRegistered) return
        val homeFilter = IntentFilter().apply {
            addAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }

        context.registerReceiver(homeButtonReceiver, homeFilter, RECEIVER_EXPORTED)
        homeReceiverRegistered = true

    }

    val windowManager: IWindowManager
        get() = SystemServiceHelper.getSystemService("window")
            .let(::ShizukuBinderWrapper)
            .let(IWindowManager.Stub::asInterface)

    private fun startForegroundAppMonitoring() {
        handler.removeCallbacks(checkForegroundRunnable)
        if (running && powerManager.isInteractive) handler.post(checkForegroundRunnable)
    }

    private fun checkForegroundApp() {
        if (!powerManager.isInteractive || context.isDeviceLocked()) return

        val mode = appLockRepository.getBackendImplementation()
        if (!appLockRepository.isProtectEnabled() ||
            (mode != BackendImplementation.SHIZUKU && mode != BackendImplementation.AUTO)
        ) {
            reportReady(false)
            return
        }

        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            reportReady(false)
            return
        }

        val tasks = queryTasks()
        if (tasks == null) {
            reportReady(false)
            return
        }

        // A screen may have turned off while the Binder call was in progress.
        if (!running || !powerManager.isInteractive || context.isDeviceLocked()) return
        // A live binder is not sufficient: take over only after the detector can read tasks.
        reportReady(true)
        if (!appLockRepository.autoBackend.isSelected(BackendImplementation.SHIZUKU)) return
        tasks.filterVisible().forEach {
            val activity = it.topActivity ?: return@forEach
            val packageName = activity.packageName
            val className = activity.className

            // Skip our own app and known recents classes
            if (packageName == context.packageName) return

            // Skip if app is temporarily unlocked
            if (packageName == lastForegroundApp && AppLockManager.isAppTemporarilyUnlocked(
                    packageName
                )
            ) return

            // If we should lock apps on return (home button pressed, device locked, etc.)
            // then trigger app lock for any new foreground app
            if (shouldLockAppsOnReturn && packageName != lastForegroundApp) {
                LogUtils.d(TAG, "Should lock apps on return - triggering for: $packageName")
                shouldLockAppsOnReturn = false // Reset the flag

                val timeMillis = System.currentTimeMillis()
                lastForegroundApp = packageName
                onForegroundAppChanged(packageName, className, timeMillis)
                return
            }

            // Normal app switching - only trigger if current app has changed
            if (packageName != lastForegroundApp) {
                val triggerExclusions = appLockRepository.getTriggerExcludedApps()

                // Check if previous app was in trigger exclusions
                if (lastForegroundApp in triggerExclusions) {
                    LogUtils.d(
                        TAG,
                        "Previous app $lastForegroundApp is excluded, skipping app lock for $packageName"
                    )
                    lastForegroundApp = packageName
                    return
                }
            }

            val timeMillis = System.currentTimeMillis()
            if (packageName != lastForegroundApp)
                LogUtils.d(TAG, "Foreground app changed to: $packageName, class: $className")

            lastForegroundApp = packageName
            onForegroundAppChanged(packageName, className, timeMillis)
        }
    }

    fun stop() {
        running = false
        reportReady(false)
        if (homeReceiverRegistered) {
            try {
                context.unregisterReceiver(homeButtonReceiver)
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Home receiver was already unregistered", e)
            }
            homeReceiverRegistered = false
        }

        handler.removeCallbacks(checkForegroundRunnable)
        Log.d(TAG, "ShizukuActivityManager stopped")
    }
}

val topActivity: ComponentName?
    get() = getTasksWrapper().firstOrNull()?.topActivity

private fun getTasksWrapper(): List<ActivityManager.RunningTaskInfo> = queryTasks().orEmpty()

private fun queryTasks(): List<ActivityManager.RunningTaskInfo>? = runCatching {
    // Resolve via the current Shizuku connection rather than keeping an old proxy across restarts.
    val manager = IActivityTaskManager.Stub.asInterface(
        ShizukuBinderWrapper(SystemServiceHelper.getSystemService("activity_task"))
    )
    if (Build.VERSION.SDK_INT < 31) manager.getTasks(8)
    else manager.getTasks(8, false, false, Display.INVALID_DISPLAY)
}.getOrNull()

private fun List<ActivityManager.RunningTaskInfo>.filterVisible(): List<ActivityManager.RunningTaskInfo> {
    return filter {
        it.isRunning && it.isVisible
    }
}

fun TaskInfo.isFreeform(): Boolean {
    try {
        return HiddenApiBypass.invoke(TaskInfo::class.java, this, "isFreeform") as Boolean
    } catch (e: Throwable) {
        e.printStackTrace()
        return false
    }
}

fun TaskInfo.isFocused(): Boolean {
    try {
        return HiddenApiBypass.getInstanceFields(TaskInfo::class.java)
            .firstOrNull { it.name == "isFocused" }!!
            .getBoolean(this)
    } catch (e: Throwable) {
        e.printStackTrace()
        return false
    }
}
