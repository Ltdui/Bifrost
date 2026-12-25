package com.aistra.hail.ui.home

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.VpnService
import android.provider.Settings
import android.telecom.TelecomManager
import android.provider.Telephony.Sms
import android.view.accessibility.AccessibilityManager
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.inputmethod.InputMethodManager

internal fun ApplicationInfo.freezeMetadata() = ManagedFreezeMetadata(
    installed = flags and ApplicationInfo.FLAG_INSTALLED != 0,
    system = flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0,
    uid = uid,
)

/** Computed again at execution time: protective roles can change after the dialog opens. */
@Suppress("DEPRECATION")
internal fun managedFreezeProtectedPackages(context: Context): Set<String> = buildSet {
    add(context.packageName)
    addAll(listOf(
        "com.aistra.hail", "com.aistra.hail.suitepreview",
        "moe.shizuku.privileged.api", "moe.shizuku.redirectstorage",
        "com.rosan.dhizuku", "com.oasisfeng.island",
        "com.topjohnwu.magisk", "me.weishu.kernelsu", "me.bmax.apatch",
    ))
    val pm = context.packageManager
    // Protect every launch-capable Home app, not only the current Settings default.
    pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
        .mapNotNullTo(this) { it.activityInfo?.packageName }
    pm.queryIntentServices(Intent(VpnService.SERVICE_INTERFACE), 0).mapNotNullTo(this) { it.serviceInfo?.packageName }
    context.getSystemService(InputMethodManager::class.java)?.enabledInputMethodList.orEmpty()
        .mapTo(this) { it.packageName }
    Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        ?.substringBefore('/')?.takeIf(String::isNotBlank)?.let(::add)
    context.getSystemService(AccessibilityManager::class.java)
        ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).orEmpty()
        .mapNotNullTo(this) { it.resolveInfo?.serviceInfo?.packageName }
    context.getSystemService(DevicePolicyManager::class.java)?.activeAdmins.orEmpty()
        .mapTo(this) { it.packageName }
    context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let(::add)
    Sms.getDefaultSmsPackage(context)?.let(::add)
}
