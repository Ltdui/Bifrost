package com.aistra.hail.utils

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.widget.Toast
import com.aistra.hail.HailApp.Companion.app
import java.util.UUID

/** Only the PackageInstaller pending-intent holder can deliver to the private receiver.
 * Persist the random request token and expected package to survive process recreation. */
internal object UninstallRequests {
    private const val PREFS = "uninstall_requests"
    fun submit(packageName: String, request: (IntentSender) -> Unit): Boolean {
        val token = UUID.randomUUID().toString()
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.edit().putString(token, packageName).commit()) return false
        val intent = Intent(app, UninstallResultReceiver::class.java)
            .setData(Uri.parse("byfrost-uninstall://result/$token"))
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        val pi = PendingIntent.getBroadcast(app, 0, intent, flags)
        return runCatching { request(pi.intentSender); true }.getOrElse {
            pi.cancel()
            prefs.edit().remove(token).apply()
            false
        }
    }

    fun result(context: Context, intent: Intent) {
        val token = intent.data?.takeIf { it.scheme == "byfrost-uninstall" && it.host == "result" }
            ?.lastPathSegment ?: return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val pkg = prefs.getString(token, null) ?: return
        val reported = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME)
        if (reported != null && reported != pkg) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            // Use only the platform's explicit confirmation Intent from the private sender.
            @Suppress("DEPRECATION")
            val confirmation = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            if (confirmation != null && runCatching {
                    context.startActivity(confirmation.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
                }.getOrDefault(false)) return
            prefs.edit().remove(token).apply()
            Toast.makeText(context, "Uninstall needs confirmation; open system app details", Toast.LENGTH_LONG).show()
            return
        }
        if (!prefs.edit().remove(token).commit()) return
        if (status == PackageInstaller.STATUS_SUCCESS) {
            InstalledAppsRepository.markDirty()
            InstalledAppsRepository.requestRefresh()
            Toast.makeText(context, "Uninstall confirmed", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Uninstall canceled or failed", Toast.LENGTH_LONG).show()
        }
    }
}
class UninstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = UninstallRequests.result(context, intent)
}
