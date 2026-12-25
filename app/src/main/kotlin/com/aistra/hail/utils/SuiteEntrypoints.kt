package com.aistra.hail.utils

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.aistra.hail.ui.main.MainActivity

/** External shortcuts are navigation only and never perform a protected operation. */
object SuiteEntrypoints {
    const val OPEN_FREEZE = "com.aistra.hail.action.OPEN_FREEZE"
    const val OPEN_FIREWALL = "com.aistra.hail.action.OPEN_FIREWALL"
    const val OPEN_APP_LOCK = "com.aistra.hail.action.OPEN_APP_LOCK"

    fun intent(context: Context, action: String): Intent =
        Intent(context, MainActivity::class.java).setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    // Android includes the Intent's action in the PendingIntent identity, so each
    // button remains distinct even when the product is installed in more than one flavor.
    fun pendingActivity(context: Context, action: String): PendingIntent =
        PendingIntent.getActivity(context, 0, intent(context, action), PendingIntent.FLAG_IMMUTABLE)
}
