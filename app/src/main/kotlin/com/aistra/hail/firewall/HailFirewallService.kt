package com.aistra.hail.firewall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.aistra.hail.R
import com.aistra.hail.ui.main.MainActivity
import com.aistra.hail.utils.HPackages
import com.aistra.hail.utils.HShizuku
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import rikka.shizuku.Shizuku
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class HailFirewallService : VpnService() {
    companion object {
        internal const val APPLY = "com.aistra.hail.firewall.APPLY"
        private const val ID = 17792
        private const val CHANNEL = "hail_firewall"
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val reconcile = Channel<Unit>(Channel.CONFLATED)
    private val binderReceived = Shizuku.OnBinderReceivedListener { reconcile.trySend(Unit) }
    private val binderDead = Shizuku.OnBinderDeadListener { reconcile.trySend(Unit) }
    private val manager by lazy { getSystemService(NotificationManager::class.java) }
    private val publicationLock = Any()
    private var lastNotificationMode: FirewallMode? = null
    private val capabilitySnapshots = ConcurrentHashMap<Network, NetworkRuleFingerprint>()
    @Volatile private var vpnRevoked = false
    private val vpnLock = Any()
    @Volatile private var tunnel: ParcelFileDescriptor? = null
    private var tunnelPackages = emptySet<String>()
    private var drain: Thread? = null
    private var stopped = false
    private var privilegedSession = false
    private val connection by lazy { getSystemService(ConnectivityManager::class.java) }
    private var watching = false
    private val networks = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            capabilitySnapshots.remove(network)
            reconcile.trySend(Unit)
        }
        override fun onLost(network: Network) {
            capabilitySnapshots.remove(network)
            reconcile.trySend(Unit)
        }
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            val current = NetworkRuleFingerprint(
                internet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                wifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                cellular = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
                vpn = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN),
                validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                captivePortal = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL),
                unmetered = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
                notSuspended = Build.VERSION.SDK_INT < 28 ||
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED),
            )
            val previous = capabilitySnapshots.put(network, current)
            val mode = FirewallPrefs.mode.value
            // A duplicate event is dispensable only if the backend is still live.
            val confirmed = FirewallPrefs.confirmedTargets.value != null &&
                (previous != current || when (mode) {
                    FirewallMode.SHIZUKU -> hasShizuku()
                    FirewallMode.VPN -> tunnel != null && !vpnRevoked
                    FirewallMode.NO_RULES -> true
                    else -> false
                })
            if (reconcileCapabilityEvent(previous, current, mode, confirmed)) reconcile.trySend(Unit)
        }
    }

    @Suppress("DEPRECATION")
    private fun activePaths(): Int = connection.allNetworks.fold(0) { all, network ->
        val caps = connection.getNetworkCapabilities(network) ?: return@fold all
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return@fold all
        val paths = networkPathMask(
            wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
            cellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
        )
        all or paths
    }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.hail_fw_title), NotificationManager.IMPORTANCE_LOW)
        )
        Shizuku.addBinderReceivedListener(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        watching = runCatching {
            connection.registerNetworkCallback(NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(), networks)
            true
        }.getOrDefault(false)
        scope.launch {
            for (event in reconcile) {
                try { applyPolicy() } catch (e: CancellationException) { throw e }
                catch (_: Exception) { publish(FirewallMode.ERROR) }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Only a revoked tunnel needs this additional consent read. A normal
        // Shizuku reapply must not prepare or displace another app's VPN.
        if (intent?.action == APPLY && vpnRevoked && !otherVpn() &&
            VpnService.prepare(this) == null) vpnRevoked = false
        try {
            synchronized(publicationLock) {
                ServiceCompat.startForeground(this, ID, notification(FirewallMode.STARTING),
                    if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)
                lastNotificationMode = FirewallMode.STARTING
            }
        } catch (_: RuntimeException) {
            FirewallPrefs.updateMode(FirewallMode.ERROR)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        reconcile.trySend(Unit)
        return START_STICKY
    }

    private fun notification(mode: FirewallMode): Notification {
        val openApp = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_outline_lock)
            .setContentTitle(getString(R.string.hail_fw_title))
            .setContentText(getString(mode.label))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun publish(mode: FirewallMode, confirmed: Set<String>? = null, policy: FirewallPolicy? = null) {
        synchronized(publicationLock) {
            // Confirmation publication is never deduplicated or skipped.
            FirewallPrefs.confirmTargets(confirmed, policy)
            FirewallPrefs.updateMode(mode)
            if (refreshFirewallNotification(lastNotificationMode, mode)) {
                runCatching { manager.notify(ID, notification(mode)) }
                    .onSuccess { lastNotificationMode = mode }
            }
        }
    }

    private fun hasShizuku(): Boolean = Build.VERSION.SDK_INT >= 33 && HPackages.myUserId == 0 &&
        runCatching { Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }
            .getOrDefault(false)

    // Uses the same permission-gated Android Connectivity service path as de1984.
    // Only package names from the current installed-app inventory are accepted.
    private fun connectCommand(subcommand: String): Pair<Int, String?> =
        HShizuku.execute("cmd connectivity $subcommand", root = false)

    private fun installedTargets(names: Set<String>): Set<String> = names.filterTo(linkedSetOf()) { name ->
        name != packageName && safePackageName.matches(name) && HPackages.getApplicationInfoOrNull(name)?.let {
            (it.uid % 100000) >= 10000 && it.flags and ApplicationInfo.FLAG_INSTALLED != 0 &&
                packageManager.getPackagesForUid(it.uid)?.size == 1
        } == true
    }

    private fun restorePrivileged(keep: Set<String>): Boolean {
        var ledger = FirewallPrefs.applied(this)
        if (ledger.all(keep::contains)) return true
        if (!hasShizuku()) return false
        for (name in ledger - keep) {
            if (!safePackageName.matches(name) || HPackages.getApplicationInfoOrNull(name) == null) {
                ledger = ledger - name
            } else {
                val (code, message) = connectCommand("set-package-networking-enabled true $name")
                if (code != 0 && message?.contains("sUidOwnerMap does not have entry for uid") != true) continue
                ledger = ledger - name
            }
            if (!FirewallPrefs.saveApplied(this, ledger)) return false
        }
        return ledger.all(keep::contains)
    }

    private fun applyShizuku(blocked: Set<String>): Boolean {
        if (!hasShizuku()) { privilegedSession = false; return false }
        if (!privilegedSession) {
            val (_, message) = connectCommand("help")
            if (message?.contains("set-package-networking-enabled") != true ||
                !message.contains("set-chain3-enabled")) return false
            if (connectCommand("set-chain3-enabled true").first != 0) return false
        }
        var ledger = FirewallPrefs.applied(this)
        for (name in if (privilegedSession) blocked - ledger else blocked) {
            // Save the cleanup record before asking Android to deny networking.
            ledger = ledger + name
            if (!FirewallPrefs.saveApplied(this, ledger)) return false
            if (connectCommand("set-package-networking-enabled false $name").first != 0) {
                privilegedSession = false
                return false
            }
        }
        privilegedSession = true
        return restorePrivileged(blocked)
    }

    @Suppress("DEPRECATION")
    private fun otherVpn(): Boolean {
        if (tunnel != null) return false
        val cm = getSystemService(ConnectivityManager::class.java)
        return cm.allNetworks.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
    }

    private fun applyPolicy() {
        FirewallPrefs.confirmTargets(null)
        val config = FirewallPrefs.policy(this)
        val paths = if (watching) activePaths() else 0
        val blocked = installedTargets(config.rules.filterValues { deniedOn(it, paths) }.keys)
        if (!config.enabled) {
            closeVpn()
            if (restorePrivileged(emptySet())) {
                stopped = true
                FirewallPrefs.updateMode(FirewallMode.OFF)
                stopSelf()
            } else publish(FirewallMode.CLEANUP_PENDING)
            return
        }
        if (blocked.isEmpty()) {
            closeVpn()
            if (restorePrivileged(emptySet())) publish(FirewallMode.NO_RULES, emptySet(), config) else publish(FirewallMode.CLEANUP_PENDING)
            return
        }
        if (applyShizuku(blocked)) {
            // Traffic remains on the existing local filter until native blocking is applied.
            closeVpn()
            vpnRevoked = false
            publish(FirewallMode.SHIZUKU, blocked, config)
            return
        }
        if (!config.fallback) {
            closeVpn()
            publish(if (restorePrivileged(emptySet())) FirewallMode.FALLBACK_OFF else FirewallMode.CLEANUP_PENDING)
            return
        }
        if (otherVpn()) { publish(FirewallMode.OTHER_VPN); return }
        if (vpnRevoked || VpnService.prepare(this) != null) { publish(FirewallMode.NEED_CONSENT); return }
        if (!replaceVpn(blocked)) { publish(FirewallMode.ERROR); return }
        // Replacing the privileged rules is safe only after the equivalent local filter is up.
        publish(if (restorePrivileged(emptySet())) FirewallMode.VPN else FirewallMode.VPN_WITH_STALE_RULES, blocked, config)
    }

    private fun replaceVpn(targets: Set<String>): Boolean = synchronized(vpnLock) {
        if (tunnel != null && tunnelPackages == targets) return true
        if (vpnRevoked || otherVpn()) return false
        val builder = Builder().setSession("Hail Firewall").setMtu(1500).setBlocking(true)
            .addAddress("10.25.0.1", 32).addRoute("0.0.0.0", 0)
            .addAddress("fd00:ca:1::1", 128).addRoute("::", 0)
        for (name in targets) builder.addAllowedApplication(name)
        val next = builder.establish() ?: return false
        val input = ParcelFileDescriptor.AutoCloseInputStream(next)
        val previous = tunnel
        val oldDrain = drain
        tunnel = next
        tunnelPackages = targets
        // Only selected apps enter this interface. Packets are discarded locally,
        // with no proxy, DNS handling, external gateway, or packet logging.
        drain = Thread({
            try {
                val buf = ByteArray(1600)
                while (!Thread.currentThread().isInterrupted && input.read(buf) != -1) { /* drop */ }
            } catch (_: IOException) {
                // Expected when a tunnel is replaced, revoked or stopped.
            } finally {
                runCatching { input.close() }
                if (tunnel === next) {
                    tunnel = null
                    publish(FirewallMode.ERROR)
                }
            }
        }, "Hail-local-filter").also { it.isDaemon = true; it.start() }
        runCatching { previous?.close() }
        oldDrain?.interrupt()
        return true
    }

    private fun closeVpn() = synchronized(vpnLock) {
        val fd = tunnel
        tunnel = null
        tunnelPackages = emptySet()
        runCatching { fd?.close() }
        drain?.interrupt()
        drain = null
    }

    override fun onRevoke() {
        vpnRevoked = true
        FirewallPrefs.confirmTargets(null)
        closeVpn()
        reconcile.trySend(Unit)
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderReceived)
        Shizuku.removeBinderDeadListener(binderDead)
        if (watching) runCatching { connection.unregisterNetworkCallback(networks) }
        capabilitySnapshots.clear()
        scope.cancel()
        closeVpn()
        if (!stopped && FirewallPrefs.policy(this).enabled) FirewallPrefs.updateMode(FirewallMode.ERROR)
        super.onDestroy()
    }
}
