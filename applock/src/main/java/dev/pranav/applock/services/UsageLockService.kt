package dev.pranav.applock.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.admin.DevicePolicyManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.inputmethod.InputMethodManager
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import dev.pranav.applock.R
import dev.pranav.applock.core.broadcast.DeviceAdmin
import dev.pranav.applock.core.utils.LogUtils
import dev.pranav.applock.core.utils.appLockRepository
import dev.pranav.applock.core.utils.hasUsagePermission
import dev.pranav.applock.data.repository.AppLockRepository
import dev.pranav.applock.data.repository.AppLockRepository.Companion.shouldStartService
import dev.pranav.applock.data.repository.BackendImplementation
import dev.pranav.applock.features.lockscreen.ui.PasswordOverlayActivity
import java.util.Timer
import kotlin.concurrent.timerTask

class UsageLockService: Service() {
    private val TAG = "UsageLockService"
    private val NOTIFICATION_ID = 113
    private val CHANNEL_ID = "UsageLockServiceChannel"

    companion object {
        @Volatile
        var isServiceRunning = false
    }

    private val appLockRepository: AppLockRepository by lazy { applicationContext.appLockRepository() }
    private val usageStatsManager: UsageStatsManager by lazy { getSystemService()!! }
    private val notificationManager: NotificationManager by lazy { getSystemService()!! }
    private val biometricAuthStarted by lazy { AppLockAccessibilityService.BiometricState.AUTH_STARTED.toString() }

    private val powerManager by lazy { getSystemService<PowerManager>()!! }
    private val monitorMain = Handler(Looper.getMainLooper())
    private var timer: Timer? = null
    @Volatile private var monitorGeneration = 0L
    @Volatile private var previousForegroundPackage = ""
    private var receiverRegistered = false

    private val screenStateReceiver = object: android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                if (!powerManager.isInteractive) {
                    stopMonitoringTimer()
                    AppLockManager.isLockScreenShown.set(false)
                    previousForegroundPackage = ""
                }
            } else if (intent?.action == Intent.ACTION_SCREEN_ON || intent?.action == Intent.ACTION_USER_PRESENT) {
                if (isServiceRunning && powerManager.isInteractive) startMonitoringTimer()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if ((application as? dev.pranav.applock.AppLockApplication)?.repositoryReady != true) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!shouldStartService(appLockRepository, this::class.java) || !hasUsagePermission()) {
            Log.e(TAG, "Permissions missing or service not needed. Stopping service.")
            stopSelf()
            return START_NOT_STICKY
        }

        isServiceRunning = true
        appLockRepository.setActiveBackend(BackendImplementation.USAGE_STATS)
        AppLockManager.stopAllOtherServices(this, this::class.java)
        AppLockManager.isLockScreenShown.set(false)

        if (!receiverRegistered) {
            val filter = android.content.IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            registerReceiver(screenStateReceiver, filter)
            receiverRegistered = true
        }

        startMonitoringTimer()
        startForegroundService()

        return START_STICKY
    }

    override fun onDestroy() {
        isServiceRunning = false
        stopMonitoringTimer()
        LogUtils.d(TAG, "Service destroyed")

        if (receiverRegistered) {
            try {
                unregisterReceiver(screenStateReceiver)
            } catch (_: IllegalArgumentException) {
                Log.w(TAG, "Receiver not registered or already unregistered")
            }
            receiverRegistered = false
        }

        AppLockManager.isLockScreenShown.set(false)
        notificationManager.cancel(NOTIFICATION_ID)
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if ((application as? dev.pranav.applock.AppLockApplication)?.repositoryReady != true) return
        if (shouldStartService(appLockRepository, this::class.java)) {
            try {
                val startIntent = Intent(this, UsageLockService::class.java)
                ContextCompat.startForegroundService(this, startIntent)
                Log.d(TAG, "Re-started ExperimentalAppLockService after task removal")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to restart service after task removal", e)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopMonitoringTimer() {
        monitorGeneration++
        monitorMain.removeCallbacksAndMessages(null)
        timer?.cancel()
        timer = null
    }

    private fun startMonitoringTimer() {
        stopMonitoringTimer()
        if (foregroundPollDelay(isServiceRunning, powerManager.isInteractive, 250L) == null) return
        val generation = monitorGeneration
        timer = Timer("AppLockUsageStatsMonitor", true)
        timer?.schedule(timerTask {
            safeMonitorForegroundApp(generation)
        }, 0, 250)
    }

    private fun monitorCurrent(generation: Long): Boolean {
        if (!isServiceRunning || !powerManager.isInteractive || generation != monitorGeneration) return false
        return usageMonitorCurrent(isServiceRunning, powerManager.isInteractive, applicationContext.isDeviceLocked(),
            generation, monitorGeneration) &&
            appLockRepository.autoBackend.isSelected(BackendImplementation.USAGE_STATS) &&
            appLockRepository.isProtectEnabled()
    }

    private fun safeMonitorForegroundApp(generation: Long) {
        try {
            if (!monitorCurrent(generation)) return

            val foregroundApp = getCurrentForegroundAppPackage() ?: return
            if (!monitorCurrent(generation)) return
            val currentPackage = foregroundApp.first
            val triggeringPackage = previousForegroundPackage
            previousForegroundPackage = currentPackage

            if (currentPackage != triggeringPackage)
                LogUtils.d(TAG, "Foreground changed: $currentPackage")

            if (isExclusionApp(currentPackage)) return

            if (triggeringPackage in appLockRepository.getTriggerExcludedApps()) {
                return
            }

            if (currentPackage != triggeringPackage &&
                AppLockManager.isAppTemporarilyUnlocked(triggeringPackage) &&
                currentPackage !in appLockRepository.getTriggerExcludedApps()
            ) {
                AppLockManager.clearTemporarilyUnlockedApp()
            }

            if (AppLockManager.isAppTemporarilyUnlocked(currentPackage)) return

            if (!monitorCurrent(generation) || !appLockRepository.isAppLocked(currentPackage) ||
                AppLockManager.isLockScreenShown.get()) return
            // Launch decision shares the main thread used for screen events. A
            // canceled timer cannot consume a new session or launch a stale overlay.
            monitorMain.post {
                if (monitorCurrent(generation) && previousForegroundPackage == currentPackage)
                    checkAndLockApp(currentPackage, triggeringPackage, generation)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error in Usage Stats monitoring task", e)
        }
    }

    private fun isExclusionApp(packageName: String): Boolean {
        val keyboardPackages = getSystemService<InputMethodManager>()
            ?.enabledInputMethodList
            ?.map { it.packageName }
            ?: emptyList()

        return packageName == this.packageName ||
                packageName in keyboardPackages ||
                packageName in AppLockConstants.EXCLUDED_APPS
    }

    /**
     * Returns the foreground package name and class name, or null if filtered.
     */
    private fun getCurrentForegroundAppPackage(): Pair<String, String>? {
        val time = System.currentTimeMillis()
        val events = usageStatsManager.queryEvents(time - 3000, time)
        val event = UsageEvents.Event()
        var recentApp: Pair<String, String>? = null
        var recentAppTime = 0L

        while (events.hasNextEvent()) {
            events.getNextEvent(event)

            if (event.eventType != UsageEvents.Event.ACTIVITY_RESUMED && event.eventType != UsageEvents.Event.USER_INTERACTION) continue

            if (event.packageName == baseContext.packageName || event.className in AppLockConstants.KNOWN_RECENTS_CLASSES) {
                recentApp = null
                continue
            }

            if (event.className == "com.android.launcher3.uioverrides.QuickstepLauncher" && event.timeStamp != recentAppTime) {
                recentApp = null
                AppLockManager.clearTemporarilyUnlockedApp()
                continue
            }

            if (recentAppTime == event.timeStamp && recentApp?.first != null && appLockRepository.isAppLocked(
                    recentApp!!.first
                )
            ) {
                continue
            }

            recentAppTime = event.timeStamp
            recentApp = Pair(event.packageName, event.className)
        }
        return recentApp
    }

    private fun checkAndLockApp(packageName: String, triggeringPackage: String, generation: Long) {
        if (!monitorCurrent(generation)) return
        val lockedApps = appLockRepository.getLockedApps()
        if (packageName !in lockedApps) return

        if (AppLockManager.enterUsingTimedUnlock(packageName, appLockRepository.getUnlockTimeDuration())) return

        if (!monitorCurrent(generation) ||
            AppLockManager.currentBiometricState.toString() == biometricAuthStarted ||
            !AppLockManager.isLockScreenShown.compareAndSet(false, true)) return

        LogUtils.d(TAG, "Locked app: $packageName. Showing overlay.")

        val intent = Intent(this, PasswordOverlayActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_FROM_BACKGROUND or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra("locked_package", packageName)
            putExtra("triggering_package", triggeringPackage)
        }

        try {
            if (!monitorCurrent(generation)) {
                AppLockManager.isLockScreenShown.set(false)
                return
            }
            startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Error starting overlay for: $packageName", e)
            AppLockManager.isLockScreenShown.set(false)
        }
    }

    private fun startForegroundService() {
        createNotificationChannel()
        val notification = createNotification()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, determineForegroundServiceType())
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun determineForegroundServiceType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0

    private fun createNotificationChannel() {
        val serviceChannel = NotificationChannel(
            CHANNEL_ID,
            "AppLock Service (Usage Stats)",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        notificationManager.createNotificationChannel(serviceChannel)
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("App Lock")
            .setContentText("Protecting your apps")
            .setSmallIcon(R.drawable.baseline_shield_24)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
    }
}
