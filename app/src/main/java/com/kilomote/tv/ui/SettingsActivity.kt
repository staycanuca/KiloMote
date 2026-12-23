package com.kilomote.tv.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.kilomote.tv.data.AppShortcuts
import com.kilomote.tv.data.TvStore
import com.kilomote.tv.net.WebOsClient
import com.kilomote.tv.ui.KiloMoteTheme.dp
import com.kilomote.tv.ui.KiloMoteTheme.dpf
import com.kilomote.tv.ui.KiloMoteTheme.enableExpressivePress

class SettingsActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("webos", Context.MODE_PRIVATE) }
    private val client by lazy { WebOsClient(this) }

    companion object {
        const val EXTRA_PICK_SHORTCUTS = "pick_shortcuts"
    }

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_PICK_SHORTCUTS, false)) pickAppShortcuts()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val p = KiloMoteTheme.palette(this)
        KiloMoteTheme.applySystemBars(this, p)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.bg)
            setPadding(dp(this@SettingsActivity, 18), dp(this@SettingsActivity, 16), dp(this@SettingsActivity, 18), dp(this@SettingsActivity, 24))
        }

        root.addView(KiloMoteTheme.heading(this, "Settings", p))

        fun section(title: String) {
            root.addView(TextView(this).apply {
                text = title; textSize = 13f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                letterSpacing = 0.04f; setTextColor(p.accent)
                setPadding(dp(this@SettingsActivity, 6), dp(this@SettingsActivity, 16), 0, dp(this@SettingsActivity, 8))
            })
        }

        fun cardGroup(build: LinearLayout.() -> Unit) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = KiloMoteTheme.rippleSurface(p.surface, dpf(this@SettingsActivity, 20f), p.border)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            }
            card.build()
            root.addView(card)
        }

        fun divider(): View = View(this).apply {
            setBackgroundColor(p.border)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                marginStart = dp(this@SettingsActivity, 16); marginEnd = dp(this@SettingsActivity, 16)
            }
        }

        fun toggleRow(parent: LinearLayout, title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(this@SettingsActivity, 16), dp(this@SettingsActivity, 14), dp(this@SettingsActivity, 16), dp(this@SettingsActivity, 14))
            }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this).apply { text = title; textSize = 15.5f; setTextColor(p.ink) })
            if (subtitle != null) col.addView(TextView(this).apply { text = subtitle; textSize = 12f; setTextColor(p.inkMuted) })
            val sw = Switch(this).apply {
                contentDescription = title
                isChecked = checked
                setOnCheckedChangeListener { _, v -> onChange(v) }
            }
            row.addView(col); row.addView(sw)
            row.setOnClickListener { sw.toggle() }
            parent.addView(row)
        }

        fun navRow(parent: LinearLayout, title: String, subtitle: String? = null, trailing: String? = "›", onClick: () -> Unit) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(this@SettingsActivity, 16), dp(this@SettingsActivity, 14), dp(this@SettingsActivity, 16), dp(this@SettingsActivity, 14))
                enableExpressivePress(0.98f)
                setOnClickListener { KiloMoteTheme.haptic(it); onClick() }
            }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this).apply { text = title; textSize = 15.5f; setTextColor(p.ink) })
            if (subtitle != null) col.addView(TextView(this).apply { text = subtitle; textSize = 12f; setTextColor(p.inkMuted) })
            row.addView(col)
            if (trailing != null) row.addView(TextView(this).apply { text = trailing; textSize = 16f; setTextColor(p.inkMuted) })
            parent.addView(row)
        }

        section("Saved TVs")
        val tvs = TvStore.list(prefs)
        val activeId = TvStore.activeId(prefs)
        cardGroup {
            tvs.forEach { tv ->
                navRow(this, tv.name, tv.ip, if (tv.id == activeId) "Active ›" else "›") {
                    startActivity(Intent(this@SettingsActivity, TvDetailActivity::class.java).putExtra("tv_id", tv.id))
                }
                addView(divider())
            }
            navRow(this, "Add a TV", "Discover or enter IP manually") {
                startActivity(Intent(this@SettingsActivity, SetupActivity::class.java).putExtra("add_tv", true))
            }
        }

        section("Remote")
        cardGroup {
            toggleRow(this, "Touchpad instead of D-pad", "Pointer pad in the center", prefs.getBoolean("touchpad_instead_of_dpad", false)) {
                prefs.edit().putBoolean("touchpad_instead_of_dpad", it).apply()
            }
            addView(divider())
            toggleRow(this, "Keep screen on", null, prefs.getBoolean("keep_screen_on", false)) {
                prefs.edit().putBoolean("keep_screen_on", it).apply()
            }
            addView(divider())
            val shortcuts = AppShortcuts.get(prefs)
            navRow(this, "App Shortcuts (${shortcuts.size}/8)", shortcuts.joinToString(" · ") { it.label }.ifEmpty { "Tap to load from TV" }) {
                pickAppShortcuts()
            }
        }

        section("Appearance")
        cardGroup {
            toggleRow(this, "Light Theme", "Off = AMOLED Black · On = Light", prefs.getBoolean(KiloMoteTheme.PREF_LIGHT, false)) {
                prefs.edit().putBoolean(KiloMoteTheme.PREF_LIGHT, it).apply()
                recreate()
            }
            if (Build.VERSION.SDK_INT >= 31) {
                addView(divider())
                toggleRow(this, "Dynamic M3 Color", "Match wallpaper accent", prefs.getBoolean(KiloMoteTheme.PREF_DYNAMIC, KiloMoteTheme.DYNAMIC_DEFAULT)) {
                    prefs.edit().putBoolean(KiloMoteTheme.PREF_DYNAMIC, it).apply()
                    recreate()
                }
            }
        }

        section("About")
        val ver = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrDefault("1.0.0")
        cardGroup {
            navRow(
                this,
                "KiloMote v$ver",
                "Local network only · No ads · No tracking\n\nKiloMote is independent of LG Electronics. LG and webOS are trademarks of LG Electronics.",
                null
            ) {}
            addView(divider())
            navRow(this, "Privacy policy") { openPrivacyPolicy() }
        }

        setContentView(ScrollView(this).apply { setBackgroundColor(p.bg); addView(root) })
    }

    private fun pickAppShortcuts() {
        Toast.makeText(this, "Loading TV apps…", Toast.LENGTH_SHORT).show()
        Thread {
            val apps = client.listApps()
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (apps.isEmpty()) {
                    Toast.makeText(this, "Could not load apps from TV", Toast.LENGTH_SHORT).show()
                    return@runOnUiThread
                }
                val current = AppShortcuts.get(prefs).map { it.id }.toMutableSet()
                val titles = apps.map { it.title }.toTypedArray()
                val checked = apps.map { it.id in current }.toBooleanArray()
                AlertDialog.Builder(this)
                    .setTitle("App Shortcuts (max 8)")
                    .setMultiChoiceItems(titles, checked) { _, which, isChecked ->
                        if (isChecked) {
                            if (current.size >= 8) {
                                checked[which] = false
                                Toast.makeText(this, "Maximum 8 shortcuts", Toast.LENGTH_SHORT).show()
                            } else current.add(apps[which].id)
                        } else current.remove(apps[which].id)
                    }
                    .setPositiveButton("Save") { _, _ ->
                        val selected = apps.filter { it.id in current }.map { AppShortcuts.Shortcut(it.id, it.title) }
                        AppShortcuts.set(prefs, selected)
                        if (intent.getBooleanExtra(EXTRA_PICK_SHORTCUTS, false)) finish() else render()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }.start()
    }
}
