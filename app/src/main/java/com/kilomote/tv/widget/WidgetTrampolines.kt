package com.kilomote.tv.widget

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import com.kilomote.tv.data.AppShortcuts
import com.kilomote.tv.net.WebOsClient
import com.kilomote.tv.ui.KiloMoteTheme

private fun vibrateBrief(context: Context) {
    context.getSystemService(Vibrator::class.java)
        ?.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
}

class PowerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vibrateBrief(this)
        val client = WebOsClient(this)
        Thread {
            if (client.tvIp.isNotBlank()) {
                val presence = client.probePresence(1200)
                if (presence is WebOsClient.Presence.On) client.turnOff()
                else client.sendWakeOnLan()
            }
            runOnUiThread { finish() }
        }.start()
    }
}

class ScreenOffActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vibrateBrief(this)
        val client = WebOsClient(this)
        Thread {
            client.turnOffScreen()
            runOnUiThread { finish() }
        }.start()
    }
}

class AppShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vibrateBrief(this)
        val appId = intent.getStringExtra("app_id") ?: ""
        if (appId.isNotEmpty()) {
            val client = WebOsClient(this)
            Thread {
                client.launchApp(appId)
                runOnUiThread { finish() }
            }.start()
        } else finish()
    }
}

class AppShortcutConfigActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        val prefs = getSharedPreferences("webos", Context.MODE_PRIVATE)
        val shortcuts = AppShortcuts.get(prefs)
        if (shortcuts.isEmpty()) {
            Toast.makeText(this, "No app shortcuts configured", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        KiloMoteTheme.applySystemBars(this, KiloMoteTheme.palette(this))
        AlertDialog.Builder(this)
            .setTitle("Choose Shortcut")
            .setItems(shortcuts.map { it.label }.toTypedArray()) { _, i ->
                val chosen = shortcuts[i]
                prefs.edit()
                    .putString("widget_app_id_$widgetId", chosen.id)
                    .putString("widget_app_label_$widgetId", chosen.label)
                    .apply()
                val mgr = AppWidgetManager.getInstance(this)
                AppShortcutWidget().onUpdate(this, mgr, intArrayOf(widgetId))
                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                finish()
            }
            .setOnCancelListener { finish() }
            .show()
    }
}
