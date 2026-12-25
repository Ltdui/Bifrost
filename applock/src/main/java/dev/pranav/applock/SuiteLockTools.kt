package dev.pranav.applock

import android.content.Context
import dev.pranav.applock.data.repository.LockedAppsRepository
import dev.pranav.applock.services.AppLockManager

/** Reuse App Lock's own preference format from the suite tab. */
object SuiteLockTools {
    fun removeRules(context: Context, packages: Set<String>) {
        LockedAppsRepository(context.applicationContext).removeMultipleLockedApps(packages)
        packages.forEach(AppLockManager::clearAppUnlockState)
    }

}
