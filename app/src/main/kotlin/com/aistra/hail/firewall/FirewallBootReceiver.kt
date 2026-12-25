package com.aistra.hail.firewall

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class FirewallBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val policy = FirewallPrefs.policy(context)
        if (bootNeedsFirewall(policy.enabled, FirewallPrefs.applied(context).isNotEmpty())) {
            FirewallPrefs.request(context)
        }
    }
}
