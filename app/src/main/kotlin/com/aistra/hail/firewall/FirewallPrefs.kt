package com.aistra.hail.firewall

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class FirewallPolicy(val enabled: Boolean, val fallback: Boolean, val rules: Map<String, Int>)

internal object FirewallPrefs {
    private const val PREF = "hail_firewall_local_v1"
    private val state = MutableStateFlow(FirewallMode.OFF)
    val mode = state.asStateFlow()
    // Presentation only: the service publishes exact targets after a successful apply.
    // Null means enforcement cannot currently be confirmed.
    data class Confirmation(val policy: FirewallPolicy, val targets: Set<String>)
    private val confirmedState = MutableStateFlow<Confirmation?>(null)
    val confirmedTargets = confirmedState.asStateFlow()
    fun confirmTargets(targets: Set<String>?, policy: FirewallPolicy? = null) {
        confirmedState.value = if (targets != null && policy != null) Confirmation(policy, targets.toSet()) else null
    }

    private val policyVersion = MutableStateFlow(0)
    val policyChanges = policyVersion.asStateFlow()

    fun isDedicatedAppUid(pm: PackageManager, uid: Int): Boolean =
        uid % 100000 >= 10000 && pm.getPackagesForUid(uid)?.size == 1

    fun canEditRule(context: Context, pkg: String): Boolean = runCatching {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val info = pm.getApplicationInfo(pkg, 0)
        pkg != context.packageName && safePackageName.matches(pkg) &&
            info.flags and ApplicationInfo.FLAG_INSTALLED != 0 &&
            isDedicatedAppUid(pm, info.uid) &&
            pm.checkPermission(android.Manifest.permission.INTERNET, pkg) == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /** Evaluate direction from the latest saved bits, then commit both transports together. */
    @Synchronized
    fun toggleRule(context: Context, pkg: String, mask: Int): Boolean {
        if (mask !in 1..ALL_NETWORK_RULES || !canEditRule(context, pkg)) return false
        val current = policy(context)
        val update = flipNetworkRule(current.rules, pkg, mask)
        if (!save(context, current.copy(rules = update))) return false
        request(context)
        return true
    }

    data class BatchResult(val saved: Boolean, val eligible: Int, val changed: Int, val skipped: Int)

    /** One preference commit and one request, even for a long list. */
    fun setRules(context: Context, packages: Collection<String>, mask: Int, blocked: Boolean): BatchResult {
        val unique = packages.toSet()
        if (mask !in 1..ALL_NETWORK_RULES) return BatchResult(false, 0, 0, unique.size)
        val eligible = unique.filter { canEditRule(context, it) }
        return synchronized(this) {
        val current = policy(context)
        val update = applyNetworkRules(current.rules, eligible, mask, blocked)
        if (update.changed > 0) {
            if (!save(context, current.copy(rules = update.rules)))
                return BatchResult(false, eligible.size, 0, unique.size - eligible.size)
            request(context)
        }
        BatchResult(true, eligible.size, update.changed, unique.size - eligible.size)
        }
    }

    @Synchronized
    fun replaceRule(context: Context, pkg: String, mask: Int): Boolean {
        if (mask !in 0..ALL_NETWORK_RULES || !canEditRule(context, pkg)) return false
        val current = policy(context)
        val update = current.rules.toMutableMap()
        if (mask == 0) update.remove(pkg) else update[pkg] = mask
        if (update == current.rules) return true
        if (!save(context, current.copy(rules = update))) return false
        request(context)
        return true
    }

    @Synchronized
    fun setPreferences(context: Context, enabled: Boolean? = null, fallback: Boolean? = null): Boolean {
        val current = policy(context)
        val updated = current.copy(enabled = enabled ?: current.enabled, fallback = fallback ?: current.fallback)
        if (!save(context, updated)) return false
        request(context)
        return true
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
    fun policy(context: Context) = prefs(context).let {
        FirewallPolicy(it.getBoolean("enabled", false), it.getBoolean("fallback", true),
            if (it.contains("network_rules")) it.getStringSet("network_rules", emptySet()).orEmpty().mapNotNull(::parseRule).toMap()
            else it.getStringSet("blocked", emptySet()).orEmpty().filter(safePackageName::matches)
                .associateWith { ALL_NETWORK_RULES })
    }

    @Synchronized
    fun save(context: Context, policy: FirewallPolicy): Boolean = prefs(context).edit()
        .putBoolean("enabled", policy.enabled)
        .putBoolean("fallback", policy.fallback)
        .putStringSet("network_rules", policy.rules.filter { (pkg, mask) ->
            pkg != context.packageName && safePackageName.matches(pkg) && mask in 1..ALL_NETWORK_RULES
        }.map { (pkg, mask) -> "$pkg:$mask" }.toSet())
        .remove("blocked")
        .commit().also { if (it) policyVersion.value += 1 }

    private fun bootCount(context: Context): Int = if (Build.VERSION.SDK_INT >= 24)
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1) else -1

    fun applied(context: Context): Set<String> = prefs(context).let {
        val recorded = it.getInt("privileged_boot", -1)
        val boot = bootCount(context)
        if (boot >= 0 && recorded >= 0 && boot != recorded) emptySet()
        else it.getStringSet("privileged", emptySet()).orEmpty().toSet()
    }

    fun saveApplied(context: Context, packages: Set<String>): Boolean = prefs(context).edit()
        .putStringSet("privileged", packages).putInt("privileged_boot", bootCount(context)).commit()

    fun updateMode(mode: FirewallMode) {
        if (mode !in setOf(FirewallMode.SHIZUKU, FirewallMode.VPN, FirewallMode.VPN_WITH_STALE_RULES, FirewallMode.NO_RULES))
            confirmTargets(null)
        state.value = mode
    }

    fun request(context: Context): Boolean {
        val wanted = policy(context)
        if (!bootNeedsFirewall(wanted.enabled, applied(context).isNotEmpty())) {
            context.stopService(Intent(context, HailFirewallService::class.java))
            updateMode(FirewallMode.OFF)
            return true
        }
        updateMode(FirewallMode.STARTING)
        return runCatching {
            ContextCompat.startForegroundService(context, Intent(context, HailFirewallService::class.java)
                .setAction(HailFirewallService.APPLY))
            true
        }.getOrElse { updateMode(FirewallMode.ERROR); false }
    }
}
