package com.kilomote.tv.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.lgcast.player.R

private fun pendingFlags(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    else PendingIntent.FLAG_UPDATE_CURRENT

private fun bindPillWidget(
    context: Context,
    mgr: AppWidgetManager,
    id: Int,
    label: String,
    intent: Intent
) {
    val views = RemoteViews(context.packageName, R.layout.km_widget_pill)
    views.setTextViewText(R.id.widget_label, label)
    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, id, intent, pendingFlags()))
    mgr.updateAppWidget(id, views)
}

class PowerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            bindPillWidget(context, appWidgetManager, id, "Power", Intent(context, PowerActivity::class.java))
        }
    }
}

class ScreenOffWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            bindPillWidget(context, appWidgetManager, id, "Screen Off", Intent(context, ScreenOffActivity::class.java))
        }
    }
}

class AppShortcutWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences("webos", Context.MODE_PRIVATE)
        appWidgetIds.forEach { id ->
            val appId = prefs.getString("widget_app_id_$id", "") ?: ""
            val label = prefs.getString("widget_app_label_$id", "App") ?: "App"
            val i = Intent(context, AppShortcutActivity::class.java).putExtra("app_id", appId)
            bindPillWidget(context, appWidgetManager, id, label, i)
        }
    }
}
