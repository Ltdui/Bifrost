package com.aistra.hail.backup

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.SharedPreferences
import android.view.inputmethod.InputMethodManager
import androidx.preference.PreferenceManager
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.app.AppInfo
import com.aistra.hail.app.HailData
import com.aistra.hail.firewall.FirewallPolicy
import com.aistra.hail.firewall.FirewallPrefs
import com.aistra.hail.utils.AppIconCache
import com.aistra.hail.utils.HShortcuts
import dev.pranav.applock.SingleAppLockActivity
import dev.pranav.applock.core.utils.hasUsagePermission
import dev.pranav.applock.core.utils.isAccessibilityServiceEnabled
import dev.pranav.applock.services.ShizukuAppLockService
import dev.pranav.applock.services.UsageLockService
import rikka.shizuku.Shizuku
import dev.pranav.applock.services.AppLockManager
import java.io.InputStream

internal object SettingsBackup {
    private fun lockPrefs(context: Context) = context.getSharedPreferences("app_lock_prefs", Context.MODE_PRIVATE)
    private fun lockSettings(context: Context) = context.getSharedPreferences("app_lock_settings", Context.MODE_PRIVATE)

    fun configured(): Boolean = app.appLockRepository.let {
        it.getPassword() != null || it.getPattern() != null
    }

    private fun read(prefs: SharedPreferences, specs: Map<String, BackupSchema.Spec>): Map<String, String> =
        specs.mapValues { (k, spec) ->
            prefs.all[k]?.toString()?.takeIf(spec.valid) ?: spec.default
        }

    fun snapshot(context: Context): BackupSchema.Snapshot {
        val repo = app.appLockRepository
        val policy = FirewallPrefs.policy(context)
        val locks = read(lockSettings(context), BackupSchema.lock).toMutableMap()
        locks["unlock_time_duration"] = repo.getUnlockTimeDuration().toString()
        val tags = HailData.tags.toList()
        return BackupSchema.Snapshot(
            read(PreferenceManager.getDefaultSharedPreferences(context), BackupSchema.hail),
            locks,
            HailData.checkedList.map {
                BackupSchema.Managed(it.packageName, it.pinned, it.whitelisted, it.tagIdList.toList())
            }, tags, policy.rules, policy.enabled, policy.fallback, repo.getLockedApps(),
            repo.getTriggerExcludedApps(), repo.getAntiUninstallApps(), configured()
        )
    }

    fun encode(snapshot: BackupSchema.Snapshot): ByteArray {
        val fields = BackupSchema.toFields(snapshot)
        BackupSchema.fromFields(fields) // Never write a backup we cannot parse.
        return BackupFormat.encode(fields)
    }

    fun decode(input: InputStream): BackupSchema.Snapshot = BackupSchema.fromFields(BackupFormat.decode(input))

    private fun write(prefs: SharedPreferences, values: Map<String, String>, specs: Map<String, BackupSchema.Spec>): Boolean {
        val editor = prefs.edit()
        for ((key, spec) in specs) {
            val value = values.getValue(key)
            require(spec.valid(value))
            when {
                spec.default in listOf("true", "false") -> editor.putBoolean(key, value == "true")
                key == "home_font_size_f" || key == "auto_freeze_delay_f" -> editor.putFloat(key, value.toFloat())
                key == "unlock_time_duration" -> editor.putInt(key, value.toInt())
                else -> editor.putString(key, value)
            }
        }
        return editor.commit()
    }

    private fun persist(context: Context, s: BackupSchema.Snapshot) {
        // Only the explicitly allowed keys are changed. Current PIN, password,
        // pattern, lock type, administrator and backend grants are never replaced.
        check(write(PreferenceManager.getDefaultSharedPreferences(context), s.hail, BackupSchema.hail))
        check(write(lockSettings(context), s.lock, BackupSchema.lock))
        check(lockPrefs(context).edit()
            .putStringSet("locked_apps", s.locked)
            .putStringSet("trigger_excluded_apps", s.triggerExcluded)
            .putStringSet("anti_uninstall_apps", s.antiUninstall).commit())
        check(FirewallPrefs.save(context, FirewallPolicy(s.firewallEnabled, s.firewallFallback, s.rules)))
        HailData.tags.clear(); HailData.tags.addAll(s.tags)
        HailData.checkedList.clear()
        HailData.checkedList.addAll(s.apps.map { AppInfo(it.pkg, it.pinned, it.whitelisted, it.tags.toMutableList()) })
        check(HailData.saveTags())
        check(HailData.saveApps())
    }

    data class RestoreResult(val skipped: Int, val serviceWarnings: Boolean)

    private fun backendAvailable(context: Context, backend: String): Boolean {
        fun shizuku() = runCatching { Shizuku.pingBinder() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
        fun accessibility() = runCatching { context.isAccessibilityServiceEnabled() }.getOrDefault(false)
        return when (backend) {
            "AUTO" -> shizuku() || accessibility()
            "SHIZUKU" -> shizuku()
            "USAGE_STATS" -> runCatching { context.hasUsagePermission() }.getOrDefault(false)
            "ACCESSIBILITY" -> accessibility()
            else -> false
        }
    }

    /**
     * Call on main only, after the existing App Lock credential gate (or on a
     * genuinely unconfigured installation with no protected rules in the file).
     * Parse and validate the entire file before this method is called.
     */
    fun restore(context: Context, s: BackupSchema.Snapshot, credentialVerified: Boolean): RestoreResult {
        val hasCredential = configured()
        require(BackupSchema.mayRestore(s, hasCredential, credentialVerified)) {
            "App Lock setup or current credential verification required"
        }
        // Reject unexpected or malformed snapshots at the write boundary as well.
        BackupSchema.fromFields(BackupSchema.toFields(s))
        val old = snapshot(context)
        val keyboardPackages = context.getSystemService(InputMethodManager::class.java)
            ?.inputMethodList.orEmpty().map { it.packageName }.toSet()
        val safeLocks = s.locked.filterTo(mutableSetOf()) {
            it !in keyboardPackages && SingleAppLockActivity.isEligible(context, it)
        }
        val skipped = s.locked.size - safeLocks.size
        val h = s.hail.toMutableMap()
        // On a different backend, permission grants must be requested through
        // Settings. Keep the current working mode rather than silently switching.
        if (h["working_mode"] != old.hail["working_mode"] &&
            h["working_mode"] != HailData.MODE_DEFAULT) h["working_mode"] = old.hail.getValue("working_mode")
        val lock = s.lock.toMutableMap()
        if (!hasCredential) lock["applock_enabled"] = "false"
        val requestedLockBackend = lock.getValue("backend_implementation")
        if (requestedLockBackend != old.lock["backend_implementation"] &&
            !backendAvailable(context, requestedLockBackend)) {
            lock["backend_implementation"] = old.lock.getValue("backend_implementation")
        }
        val changedMode = h["working_mode"] != s.hail["working_mode"]
        if (changedMode) h["auto_freeze_after_lock"] = "false"
        val safe = s.copy(
            hail = h, lock = lock, locked = safeLocks,
            apps = s.apps.filter { it.pkg != context.packageName },
            rules = s.rules.filterKeys { it != context.packageName }
        )
        try {
            persist(context, safe)
        } catch (original: Exception) {
            // Roll back the prior snapshot if a store failed; never report success.
            val rollback = runCatching { persist(context, old) }
            if (rollback.isFailure) throw IllegalStateException("Restore failed; previous settings may need recovery", original)
            throw IllegalStateException("Restore failed; previous settings restored", original)
        }
        var warning = changedMode || lock["backend_implementation"] != requestedLockBackend
        fun sync(action: () -> Unit) { if (runCatching(action).isFailure) warning = true }
        sync {
            AppLockManager.clearAllUnlockState()
            val backend = lock.getValue("backend_implementation")
            if (hasCredential && lock["applock_enabled"] == "true") {
                if (!backendAvailable(context, backend)) warning = true
                else when (backend) {
                    "SHIZUKU" -> context.startService(Intent(context, ShizukuAppLockService::class.java))
                    "USAGE_STATS" -> context.startService(Intent(context, UsageLockService::class.java))
                }
            }
            app.appLockRepository.autoBackend.reconcile(foregroundRetry = true)
        }
        sync { if (!FirewallPrefs.request(context)) warning = true }
        sync { app.setAutoFreezeService(context = context) }
        sync { AppIconCache.clear() }
        sync {
            HShortcuts.removeAllDynamicShortcuts()
            if (!HailData.biometricLogin) HShortcuts.addDynamicShortcutAction(HailData.dynamicShortcutAction)
        }
        return RestoreResult(skipped, warning)
    }
}
