package com.aistra.hail.receiver

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.aistra.hail.R
import com.aistra.hail.utils.SuiteEntrypoints

class SuiteAccessWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_suite_access).apply {
            setOnClickPendingIntent(R.id.widget_freeze, SuiteEntrypoints.pendingActivity(
                context, SuiteEntrypoints.OPEN_FREEZE))
            setOnClickPendingIntent(R.id.widget_firewall, SuiteEntrypoints.pendingActivity(
                context, SuiteEntrypoints.OPEN_FIREWALL))
            setOnClickPendingIntent(R.id.widget_app_lock, SuiteEntrypoints.pendingActivity(
                context, SuiteEntrypoints.OPEN_APP_LOCK))
        }
        manager.updateAppWidget(ids, views)
    }
}
