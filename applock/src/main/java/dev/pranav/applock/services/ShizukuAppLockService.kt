package dev.pranav.applock.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.pranav.applock.R
import dev.pranav.applock.core.broadcast.DeviceAdmin
import dev.pranav.applock.core.utils.LogUtils
import dev.pranav.applock.core.utils.appLockRepository
import dev.pranav.applock.data.repository.AppLockRepository
import dev.pranav.applock.data.repository.AppLockRepository.Companion.shouldStartService
import dev.pranav.applock.data.repository.BackendImplementation
import dev.pranav.applock.features.lockscreen.ui.PasswordOverlayActivity
import dev.pranav.applock.shizuku.ShizukuActivityManager
import rikka.shizuku.Shizuku

class ShizukuAppLockService : Service() {
    private val appLockRepository: AppLockRepository by lazy { applicationContext.appLockRepository() }
    private var shizukuActivityManager: ShizukuActivityManager? = null
    private var previousForegroundPackage = ""
    private var lastNotificationText: String? = null

    private val notificationManager: NotificationManager by lazy {
        getSystemService(NotificationManager::class.java)
    }

    companion object {
        private const val TAG = "ShizukuAppLockService"
        private const val NOTIFICATION_ID = 112
        private const val CHANNEL_ID = "ShizukuAppLockServiceChannel"

        @Volatile
        var isServiceRunning = false
    }

    override fun onCreate() {
        super.onCreate()
        if ((application as? dev.pranav.applock.AppLockApplication)?.repositoryReady != true) {
            stopSelf(); return
        }
        startForegroundService()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if ((application as? dev.pranav.applock.AppLockApplication)?.repositoryReady != true) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!shouldStartService(appLockRepository, this::class.java) &&
            appLockRepository.getBackendImplementation() != BackendImplementation.AUTO
        ) {
            stopSelf()
            return START_NOT_STICKY
        }

        isServiceRunning = true
        AppLockManager.stopAllOtherServices(this, this::class.java)
        appLockRepository.autoBackend.attachHost(this)
        return if (refreshBackend()) START_STICKY else START_NOT_STICKY
    }

    /** Reconcile detector readiness without restarting the lock activity or clearing unlock grants. */
    fun refreshBackend(): Boolean {
        val selected = appLockRepository.getBackendImplementation()
        val automatic = selected == BackendImplementation.AUTO
        if ((!automatic && selected != BackendImplementation.SHIZUKU) ||
            (automatic && !appLockRepository.isProtectEnabled())
        ) {
            stopDetector()
            stopSelf()
            return false
        }

        if (!isShizukuAvailable() || (automatic && !Settings.canDrawOverlays(this))) {
            stopDetector()
            if (automatic) {
                updateAutoNotification()
                // Stay idle without polling. The controller listens for binder return.
                return true
            }
            stopSelf()
            return false
        }

        if (shizukuActivityManager == null) {
            setupShizukuActivityManager()
            if (shizukuActivityManager?.start() != true) {
                stopDetector()
                if (!automatic) stopSelf()
                updateAutoNotification()
                return automatic
            }
        }

        if (!automatic) appLockRepository.setActiveBackend(BackendImplementation.SHIZUKU)
        updateAutoNotification()
        return true
    }

    private fun stopDetector() {
        shizukuActivityManager?.stop()
        shizukuActivityManager = null
        previousForegroundPackage = ""
        appLockRepository.autoBackend.setShizukuMonitoring(this, false)
    }

    override fun onDestroy() {
        if ((application as? dev.pranav.applock.AppLockApplication)?.repositoryReady == true) {
            stopDetector()
            appLockRepository.autoBackend.detachHost(this)
        }
        isServiceRunning = false
        notificationManager.cancel(NOTIFICATION_ID)
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if ((application as? dev.pranav.applock.AppLockApplication)?.repositoryReady != true) return
        if (appLockRepository.getBackendImplementation() == BackendImplementation.AUTO) return
        if (shouldStartService(appLockRepository, this::class.java)) {
            try {
                val startIntent = Intent(this, ShizukuAppLockService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(this, startIntent)
                } else {
                    startService(startIntent)
                }
                LogUtils.d(TAG, "Re-started ShizukuAppLockService after task removal")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to restart service after task removal", e)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onUnbind(intent: Intent?): Boolean {
        LogUtils.d(TAG, "ShizukuAppLockService unbound.")
        return super.onUnbind(intent)
    }

    private fun isShizukuAvailable(): Boolean {
        return runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun startForegroundService() {
        createNotificationChannel()
        val message = notificationText()
        val notification = createNotification(message)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val type = determineForegroundServiceType()
            startForeground(NOTIFICATION_ID, notification, type)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        lastNotificationText = message
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun determineForegroundServiceType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0

    private fun createNotificationChannel() {
        val serviceChannel = NotificationChannel(
            CHANNEL_ID,
            "AppLock Service",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        notificationManager.createNotificationChannel(serviceChannel)
    }

    private fun notificationText(): String =
        if (appLockRepository.getBackendImplementation() == BackendImplementation.AUTO) {
            getString(when (appLockRepository.autoBackend.status.value.active) {
                BackendImplementation.SHIZUKU -> R.string.auto_active_shizuku
                BackendImplementation.ACCESSIBILITY -> R.string.auto_active_accessibility
                else -> R.string.auto_protection_inactive
            })
        } else "Protecting your apps with Shizuku"

    private fun createNotification(message: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("AppLock")
            .setContentText(message)
            .setSmallIcon(R.drawable.baseline_shield_24)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    fun updateAutoNotification() {
        if (!isServiceRunning) return
        val message = notificationText()
        if (message == lastNotificationText) return
        runCatching { notificationManager.notify(NOTIFICATION_ID, createNotification(message)) }
            .onSuccess { lastNotificationText = message }
    }

    private fun setupShizukuActivityManager() {
        shizukuActivityManager = ShizukuActivityManager(
            this,
            appLockRepository,
            onDetectionReady = { ready -> appLockRepository.autoBackend.setShizukuMonitoring(this, ready) },
        ) { packageName, _, _ ->
                if (!appLockRepository.autoBackend.isSelected(BackendImplementation.SHIZUKU)) {
                    return@ShizukuActivityManager
                }
                val triggeringPackage = previousForegroundPackage
                previousForegroundPackage = packageName

                if (triggeringPackage != packageName &&
                    AppLockManager.isAppTemporarilyUnlocked(triggeringPackage) &&
                    packageName !in AppLockConstants.EXCLUDED_APPS &&
                    packageName !in appLockRepository.getTriggerExcludedApps()
                ) {
                    AppLockManager.clearTemporarilyUnlockedApp()
                }

                if (AppLockManager.isLockScreenShown.get() || packageName == this.packageName ||
                    AppLockManager.isAppTemporarilyUnlocked(packageName)
                ) {
                    return@ShizukuActivityManager
                }

                val triggerExclusions = appLockRepository.getTriggerExcludedApps()
                if (triggeringPackage in triggerExclusions) {
                    if (triggeringPackage != packageName) LogUtils.d(
                        TAG,
                        "Trigger app $triggeringPackage is excluded, skipping lock for $packageName"
                    )
                    return@ShizukuActivityManager
                }

                if (triggeringPackage != packageName)
                    LogUtils.d(TAG, "Current package=$packageName, trigger=$triggeringPackage")
                checkAndLockApp(packageName, triggeringPackage)
            }
    }

    private fun checkAndLockApp(packageName: String, triggeringPackage: String) {
        val lockedApps = appLockRepository.getLockedApps()

        if (packageName !in lockedApps) return

        if (AppLockManager.enterUsingTimedUnlock(packageName, appLockRepository.getUnlockTimeDuration())) return

        if (AppLockManager.currentBiometricState == AppLockAccessibilityService.BiometricState.AUTH_STARTED ||
            !AppLockManager.isLockScreenShown.compareAndSet(false, true)
        ) return

        LogUtils.d(TAG, "Locked app detected: $packageName. Showing overlay.")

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
            startActivity(intent)
        } catch (e: Exception) {
            AppLockManager.isLockScreenShown.set(false)
            Log.e(TAG, "Failed to start password overlay: ${e.message}", e)
        }
    }
}
