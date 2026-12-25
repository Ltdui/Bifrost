package dev.pranav.applock.data.manager

import dev.pranav.applock.data.repository.BackendImplementation

/** Only usable, connected detectors are candidates; a settings toggle alone is not readiness. */
internal fun selectAutoBackend(
    enabled: Boolean,
    shizukuAllowed: Boolean,
    shizukuMonitoring: Boolean,
    accessibilityConnected: Boolean,
): BackendImplementation? = when {
    !enabled -> null
    shizukuAllowed && shizukuMonitoring -> BackendImplementation.SHIZUKU
    accessibilityConnected -> BackendImplementation.ACCESSIBILITY
    else -> null
}

data class AutoBackendStatus(
    val active: BackendImplementation? = null,
    val accessibilityEnabled: Boolean = false,
    val accessibilityConnected: Boolean = false,
    val shizukuConnected: Boolean = false,
    val shizukuPermission: Boolean = false,
    val overlayPermission: Boolean = false,
)
