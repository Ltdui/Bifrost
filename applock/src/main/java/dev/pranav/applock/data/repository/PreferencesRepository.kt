package dev.pranav.applock.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dev.pranav.applock.core.utils.SecurityUtils

/**
 * Repository for managing application preferences and settings.
 * Handles all SharedPreferences operations with proper separation of concerns.
 */
class PreferencesRepository(context: Context) {
    private val appContext = context.applicationContext

    private val appLockPrefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME_APP_LOCK, Context.MODE_PRIVATE)

    private val settingsPrefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME_SETTINGS, Context.MODE_PRIVATE)

    // All credential fields (including the active method) are committed together.
    // Legacy lock_type in settings remains read-only fallback for existing installs.
    fun setCredential(lockType: String, value: String): Boolean = synchronized(credentialGuard) {
        require(lockType in setOf(LOCK_TYPE_PIN, LOCK_TYPE_PATTERN, LOCK_TYPE_PASSWORD))
        val sanitized = SecurityUtils.sanitizePassword(value)
        if (sanitized.length < 4 || sanitized != value ||
            (lockType == LOCK_TYPE_PIN && !value.all(Char::isDigit))) return@synchronized false
        val protected = runCatching { SecurityUtils.protectCredential(value) }.getOrNull()
            ?: return@synchronized false
        val editor = appLockPrefs.edit().putString(KEY_LOCK_TYPE, lockType)
            .putInt(KEY_FAILED_ATTEMPTS, 0).putLong(KEY_COOLDOWN_UNTIL, 0L)
            .putLong(KEY_COOLDOWN_ELAPSED, 0L).putInt(KEY_COOLDOWN_BOOT, -1)
        if (lockType == LOCK_TYPE_PATTERN) {
            editor.putString(KEY_PATTERN, protected).remove(KEY_PASSWORD).remove(KEY_PIN_LENGTH)
        } else {
            editor.putString(KEY_PASSWORD, protected).remove(KEY_PATTERN)
            if (lockType == LOCK_TYPE_PIN) editor.putInt(KEY_PIN_LENGTH, value.length)
            else editor.remove(KEY_PIN_LENGTH)
        }
        editor.commit()
    }

    fun getPassword(): String? = appLockPrefs.getString(KEY_PASSWORD, null)
    fun getPattern(): String? = appLockPrefs.getString(KEY_PATTERN, null)

    fun getLockType(): String = appLockPrefs.getString(KEY_LOCK_TYPE, null)
        ?: settingsPrefs.getString(KEY_LOCK_TYPE, LOCK_TYPE_PIN) ?: LOCK_TYPE_PIN

    fun shouldAutoSubmitPin(length: Int): Boolean =
        isAutoUnlockEnabled() && getLockType() == LOCK_TYPE_PIN &&
            appLockPrefs.getInt(KEY_PIN_LENGTH, -1) == length

    fun validatePassword(input: String): Boolean = synchronized(credentialGuard) {
        val type = getLockType()
        if (type !in setOf(LOCK_TYPE_PIN, LOCK_TYPE_PASSWORD)) return@synchronized false
        verify(type, input, getPassword())
    }

    fun validatePattern(input: String): Boolean = synchronized(credentialGuard) {
        if (getLockType() != LOCK_TYPE_PATTERN) return@synchronized false
        verify(LOCK_TYPE_PATTERN, input, getPattern())
    }

    private fun verify(type: String, input: String, stored: String?): Boolean {
        if (stored.isNullOrBlank() || input.isEmpty() || input.length > SecurityUtils.MAX_PASSWORD_LENGTH) return false
        val now = System.currentTimeMillis()
        val elapsed = android.os.SystemClock.elapsedRealtime()
        val bootNow = bootCount()
        val throttle = throttle()
        val remaining = throttle.remaining(now, elapsed, bootNow)
        if (remaining > 0) {
            // Re-anchor a persisted cooldown after reboot; a rolled-back wall clock
            // must not leave a user permanently locked out or bypass the current boot.
            if ((bootNow >= 0 && throttle.boot != bootNow) ||
                throttle.wallUntil - now > CredentialThrottle.COOLDOWN_MS) {
                appLockPrefs.edit().putLong(KEY_COOLDOWN_UNTIL, now + remaining)
                    .putLong(KEY_COOLDOWN_ELAPSED, elapsed + remaining).putInt(KEY_COOLDOWN_BOOT, bootNow).commit()
            }
            return false
        }
        val sanitized = SecurityUtils.sanitizePassword(input)
        // Never compare a malformed modern credential as plaintext.
        val modern = SecurityUtils.isProtectedCredential(stored)
        val valid = when {
            modern -> SecurityUtils.verifyProtectedCredential(sanitized, stored)
            type != LOCK_TYPE_PATTERN && SecurityUtils.isSaltedHash(stored) ->
                SecurityUtils.verifyPassword(sanitized, stored)
            else -> java.security.MessageDigest.isEqual(stored.toByteArray(Charsets.UTF_8), sanitized.toByteArray(Charsets.UTF_8))
        }
        if (valid) {
            // Migrate only after a correct credential. Atomic commit clears obsolete credentials.
            // If migration fails, deny this attempt and leave the old credential intact.
            if (!modern) return setCredential(type, sanitized)
            return appLockPrefs.edit().putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_COOLDOWN_UNTIL, 0L).putLong(KEY_COOLDOWN_ELAPSED, 0L)
                .putInt(KEY_COOLDOWN_BOOT, -1).commit()
        }
        val next = throttle.reject(now, elapsed, bootNow)
        appLockPrefs.edit().putInt(KEY_FAILED_ATTEMPTS, next.failures)
            .putLong(KEY_COOLDOWN_UNTIL, next.wallUntil).putLong(KEY_COOLDOWN_ELAPSED, next.elapsedUntil)
            .putInt(KEY_COOLDOWN_BOOT, next.boot).commit()
        return false
    }

    private fun bootCount() = runCatching {
        android.provider.Settings.Global.getInt(appContext.contentResolver, android.provider.Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    private fun throttle() = CredentialThrottle(appLockPrefs.getInt(KEY_FAILED_ATTEMPTS, 0),
        appLockPrefs.getLong(KEY_COOLDOWN_UNTIL, 0L), appLockPrefs.getLong(KEY_COOLDOWN_ELAPSED, 0L),
        appLockPrefs.getInt(KEY_COOLDOWN_BOOT, -1))

    fun credentialCooldownMs(): Long = synchronized(credentialGuard) {
        throttle().remaining(System.currentTimeMillis(), android.os.SystemClock.elapsedRealtime(), bootCount())
    }

    fun setBiometricAuthEnabled(enabled: Boolean) {
        settingsPrefs.edit { putBoolean(KEY_BIOMETRIC_AUTH_ENABLED, enabled) }
    }

    fun isBiometricAuthEnabled(): Boolean {
        return settingsPrefs.getBoolean(KEY_BIOMETRIC_AUTH_ENABLED, false)
    }

    fun setUseMaxBrightness(enabled: Boolean) {
        settingsPrefs.edit { putBoolean(KEY_USE_MAX_BRIGHTNESS, enabled) }
    }

    fun shouldUseMaxBrightness(): Boolean {
        return settingsPrefs.getBoolean(KEY_USE_MAX_BRIGHTNESS, false)
    }

    fun setDisableHaptics(enabled: Boolean) {
        settingsPrefs.edit { putBoolean(KEY_DISABLE_HAPTICS, enabled) }
    }

    fun shouldDisableHaptics(): Boolean {
        return settingsPrefs.getBoolean(KEY_DISABLE_HAPTICS, false)
    }

    fun setShowSystemApps(enabled: Boolean) {
        settingsPrefs.edit { putBoolean(KEY_SHOW_SYSTEM_APPS, enabled) }
    }

    fun shouldShowSystemApps(): Boolean {
        return settingsPrefs.getBoolean(KEY_SHOW_SYSTEM_APPS, false)
    }

    fun setAntiUninstallEnabled(enabled: Boolean) {
        settingsPrefs.edit { putBoolean(KEY_ANTI_UNINSTALL, enabled) }
    }

    fun isAntiUninstallEnabled(): Boolean {
        return settingsPrefs.getBoolean(KEY_ANTI_UNINSTALL, false)
    }

    fun setProtectEnabled(enabled: Boolean) {
        settingsPrefs.edit { putBoolean(KEY_APPLOCK_ENABLED, enabled) }
    }

    fun isProtectEnabled(): Boolean {
        return settingsPrefs.getBoolean(KEY_APPLOCK_ENABLED, DEFAULT_PROTECT_ENABLED)
    }

    fun setUnlockTimeDuration(minutes: Int) {
        settingsPrefs.edit { putInt(KEY_UNLOCK_TIME_DURATION, RelockPolicy.duration(minutes)) }
    }

    fun getUnlockTimeDuration(): Int = RelockPolicy.duration(
        settingsPrefs.getInt(KEY_UNLOCK_TIME_DURATION, DEFAULT_UNLOCK_DURATION),
    )

    fun setAutoUnlockEnabled(enabled: Boolean) {
        settingsPrefs.edit { putBoolean(KEY_AUTO_UNLOCK, enabled) }
    }

    fun isAutoUnlockEnabled(): Boolean {
        return settingsPrefs.getBoolean(KEY_AUTO_UNLOCK, false)
    }

    fun setBackendImplementation(backend: BackendImplementation) {
        settingsPrefs.edit { putString(KEY_BACKEND_IMPLEMENTATION, backend.name) }
    }

    fun getBackendImplementation(): BackendImplementation {
        val backend = settingsPrefs.getString(
            KEY_BACKEND_IMPLEMENTATION,
            BackendImplementation.ACCESSIBILITY.name
        )
        return try {
            BackendImplementation.valueOf(backend ?: BackendImplementation.ACCESSIBILITY.name)
        } catch (_: IllegalArgumentException) {
            BackendImplementation.ACCESSIBILITY
        }
    }

    fun isShowCommunityLink(): Boolean {
        return !settingsPrefs.getBoolean(KEY_COMMUNITY_LINK_SHOWN, false)
    }

    fun setCommunityLinkShown(shown: Boolean) {
        settingsPrefs.edit { putBoolean(KEY_COMMUNITY_LINK_SHOWN, shown) }
    }

    fun isShowDonateLink(context: Context): Boolean {
        return settingsPrefs.getBoolean(KEY_SHOW_DONATE_LINK, false)
    }

    fun setShowDonateLink(context: Context, show: Boolean) {
        settingsPrefs.edit { putBoolean(KEY_SHOW_DONATE_LINK, show) }
    }

    fun isLoggingEnabled(): Boolean {
        return settingsPrefs.getBoolean(KEY_LOGGING_ENABLED, false)
    }

    fun setLoggingEnabled(enabled: Boolean) {
        settingsPrefs.edit { putBoolean(KEY_LOGGING_ENABLED, enabled) }
    }

    companion object {
        private const val PREFS_NAME_APP_LOCK = "app_lock_prefs"
        private const val PREFS_NAME_SETTINGS = "app_lock_settings"

        private val credentialGuard = Any()
        private const val KEY_PIN_LENGTH = "credential_pin_length"
        private const val KEY_FAILED_ATTEMPTS = "credential_failed_attempts"
        private const val KEY_COOLDOWN_UNTIL = "credential_cooldown_until"
        private const val KEY_COOLDOWN_ELAPSED = "credential_cooldown_elapsed"
        private const val KEY_COOLDOWN_BOOT = "credential_cooldown_boot"
        private const val KEY_PASSWORD = "password"
        private const val KEY_PATTERN = "pattern"
        private const val KEY_BIOMETRIC_AUTH_ENABLED = "use_biometric_auth"
        private const val KEY_DISABLE_HAPTICS = "disable_haptics"
        private const val KEY_USE_MAX_BRIGHTNESS = "use_max_brightness"
        private const val KEY_ANTI_UNINSTALL = "anti_uninstall"
        private const val KEY_UNLOCK_TIME_DURATION = "unlock_time_duration"
        private const val KEY_BACKEND_IMPLEMENTATION = "backend_implementation"
        private const val KEY_COMMUNITY_LINK_SHOWN = "community_link_shown"
        private const val KEY_SHOW_DONATE_LINK = "show_donate_link"
        private const val KEY_LOGGING_ENABLED = "logging_enabled"
        private const val LAST_VERSION_CODE = "last_version_code"
        private const val KEY_APPLOCK_ENABLED = "applock_enabled"
        private const val KEY_AUTO_UNLOCK = "auto_unlock"
        private const val KEY_SHOW_SYSTEM_APPS = "show_system_apps"
        private const val KEY_LOCK_TYPE = "lock_type"

        private const val DEFAULT_PROTECT_ENABLED = true
        private const val DEFAULT_UNLOCK_DURATION = 0

        const val LOCK_TYPE_PIN = "pin"
        const val LOCK_TYPE_PATTERN = "pattern"
        const val LOCK_TYPE_PASSWORD = "password"
    }
}
