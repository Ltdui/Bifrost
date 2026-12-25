package dev.pranav.applock.data.manager

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import dev.pranav.applock.core.utils.isAccessibilityServiceEnabled
import dev.pranav.applock.data.repository.AppLockRepository
import dev.pranav.applock.data.repository.BackendImplementation
import dev.pranav.applock.services.AppLockAccessibilityService
import dev.pranav.applock.services.ShizukuAppLockService
import dev.pranav.applock.services.UsageLockService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

/** One process-wide routing decision. All handoffs run on Android's main thread. */
class AutoBackendController(
    private val context: Context,
    private val repository: AppLockRepository,
) {
    private val main = Handler(Looper.getMainLooper())
    private val mutableStatus = MutableStateFlow(AutoBackendStatus())
    val status = mutableStatus.asStateFlow()

    private var host: ShizukuAppLockService? = null
    private var accessibility: AppLockAccessibilityService? = null
    private var monitoring = false
    private var lastStartAttempt = -10_000L
    private var initialized = false

    fun initialize() {
        if (initialized) return
        initialized = true
        Shizuku.addBinderReceivedListenerSticky { reconcile() }
        Shizuku.addBinderDeadListener { reconcile() }
        Shizuku.addRequestPermissionResultListener { _, _ -> reconcile() }
        reconcile()
    }

    fun reconcile(foregroundRetry: Boolean = false) = onMain {
        publish()
        val selected = repository.getBackendImplementation()
        val wanted = selected == BackendImplementation.AUTO && hasCredential() && repository.isProtectEnabled()
        if (selected == BackendImplementation.AUTO && UsageLockService.isServiceRunning) {
            context.stopService(Intent(context, UsageLockService::class.java))
        }
        val runningHost = host
        if (runningHost != null) {
            runningHost.refreshBackend()
        } else if (wanted) {
            val now = SystemClock.elapsedRealtime()
            if (foregroundRetry || now - lastStartAttempt >= 8_000L) {
                lastStartAttempt = now
                try {
                    // Start a single visible foreground host when Android permits it. It waits
                    // without polling for Shizuku if the binder is down.
                    ContextCompat.startForegroundService(context, Intent(context, ShizukuAppLockService::class.java))
                } catch (e: RuntimeException) {
                    // Android can forbid background FGS starts. A connected Accessibility
                    // service remains selected instead of falsely advertising Shizuku.
                    Log.w("AutoBackend", "Foreground host cannot start until an eligible app event", e)
                }
            }
        }
    }

    fun attachHost(service: ShizukuAppLockService) = onMain {
        if (host !== service) monitoring = false
        host = service
        publish()
    }

    fun detachHost(service: ShizukuAppLockService) = onMain {
        if (host === service) {
            host = null
            monitoring = false
            publish()
        }
    }

    fun setShizukuMonitoring(service: ShizukuAppLockService, ready: Boolean) = onMain {
        if (host === service && monitoring != ready) {
            monitoring = ready
            publish()
        }
    }

    fun accessibilityConnected(service: AppLockAccessibilityService) = onMain {
        accessibility = service
        reconcile()
    }

    fun accessibilityDisconnected(service: AppLockAccessibilityService) = onMain {
        if (accessibility === service) {
            accessibility = null
            publish()
        }
    }

    fun isSelected(backend: BackendImplementation): Boolean =
        if (repository.getBackendImplementation() == BackendImplementation.AUTO) {
            hasCredential() && repository.isProtectEnabled() && status.value.active == backend
        } else {
            repository.getBackendImplementation() == backend
        }

    private fun hasCredential() = repository.getPassword() != null || repository.getPattern() != null

    private fun publish() {
        val connected = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val authorized = connected && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        val overlay = Settings.canDrawOverlays(context)
        val accessibilityEnabled = context.isAccessibilityServiceEnabled()
        val accessibilityReady = accessibilityEnabled && accessibility != null
        val enabled = repository.getBackendImplementation() == BackendImplementation.AUTO &&
            hasCredential() && repository.isProtectEnabled()
        val active = selectAutoBackend(enabled, authorized && overlay, monitoring, accessibilityReady)
        val previous = mutableStatus.value
        mutableStatus.value = AutoBackendStatus(
            active, accessibilityEnabled, accessibilityReady, connected, authorized, overlay
        )

        if (previous.active != active) {
            host?.updateAutoNotification()
            if (active == BackendImplementation.ACCESSIBILITY) {
                // Check just the package of the foreground window at the handoff; wait for the
                // next event if Android does not expose a current window.
                main.post { if (status.value.active == active) accessibility?.checkCurrentAppOnHandoff() }
            }
        }
    }

    private inline fun onMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post { block() }
    }
}
