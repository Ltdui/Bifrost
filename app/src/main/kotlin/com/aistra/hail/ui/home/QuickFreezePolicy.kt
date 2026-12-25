package com.aistra.hail.ui.home

/** Short-circuit excluded entries before consulting their current backend state. */
internal inline fun isQuickFreezeTarget(
    packageName: String,
    ownPackage: String,
    whitelisted: Boolean,
    active: () -> Boolean,
): Boolean = packageName != ownPackage && !whitelisted && active()

/** Long press intentionally ignores the whitelist; Android safety exclusions do not. */
internal fun isManagedHoldFreezeTarget(
    packageName: String,
    protectedPackages: Set<String>,
    metadata: () -> ManagedFreezeMetadata?,
    active: () -> Boolean,
): Boolean {
    if (packageName in protectedPackages) return false
    val app = metadata() ?: return false
    return app.installed && !app.system && app.uid >= 10_000 && active()
}

internal data class ManagedFreezeMetadata(
    val installed: Boolean,
    val system: Boolean,
    val uid: Int,
)
