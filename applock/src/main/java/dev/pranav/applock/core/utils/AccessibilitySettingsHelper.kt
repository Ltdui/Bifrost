package dev.pranav.applock.core.utils

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import dev.pranav.applock.services.AppLockAccessibilityService

fun Context.isAccessibilityServiceEnabled(): Boolean {
    val component = ComponentName(this, AppLockAccessibilityService::class.java)
    val enabledServices = Settings.Secure.getString(
        contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    )
    return enabledServices?.split(':')?.any { ComponentName.unflattenFromString(it) == component } == true
}

fun openAccessibilitySettings(context: Context) {
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
    context.startActivity(intent)
}

