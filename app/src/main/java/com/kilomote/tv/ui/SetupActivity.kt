package com.kilomote.tv.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.kilomote.tv.data.TvStore
import com.kilomote.tv.net.TvDiscovery
import com.kilomote.tv.net.WebOsClient
import com.kilomote.tv.ui.KiloMoteTheme.dp
import com.kilomote.tv.ui.KiloMoteTheme.dpf
import com.kilomote.tv.ui.KiloMoteTheme.enableExpressivePress

class SetupActivity : Activity() {

    private val client by lazy { WebOsClient(this) }
    private val prefs by lazy { getSharedPreferences("webos", Context.MODE_PRIVATE) }
    private lateinit var listBox: LinearLayout
    private lateinit var statusLabel: TextView
    private lateinit var spinner: ProgressBar
    private var addingExtra = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addingExtra = intent.getBooleanExtra("add_tv", false)
        if (addingExtra) TvStore.beginAdd(prefs)

        val p = KiloMoteTheme.palette(this)
        KiloMoteTheme.applySystemBars(this, p)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.bg)
            setPadding(dp(this@SetupActivity, 20), dp(this@SetupActivity, 24), dp(this@SetupActivity, 20), dp(this@SetupActivity, 20))
        }

        root.addView(KiloMoteTheme.heading(this, if (addingExtra) "Add another TV" else "Find your LG TV", p))

        statusLabel = TextView(this).apply {
            text = "Scanning local network…"
            textSize = 14f
            setTextColor(p.inkMuted)
            accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
            setPadding(dp(context, 16), dp(context, 16), dp(context, 16), dp(context, 16))
        }
        spinner = ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(p.accent)
        }
        root.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = KiloMoteTheme.rippleSurface(p.surface, dpf(context, 16f), p.border)
            addView(statusLabel, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(spinner, LinearLayout.LayoutParams(dp(context, 24), dp(context, 24)).apply {
                marginEnd = dp(context, 16)
            })
        })

        listBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(context, 12), 0, 0)
        }
        root.addView(ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            addView(listBox)
        })

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(this@SetupActivity, 12), 0, 0)
        }
        btnRow.addView(actionButton("Rescan", p.surface, p.ink, p) { scan() })
        btnRow.addView(actionButton("Enter IP", p.accent, p.onAccent, p) { promptManualIp() }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(this@SetupActivity, 10)
        })
        root.addView(btnRow)
        root.addView(actionButton("Privacy policy", p.surface, p.ink, p) { openPrivacyPolicy() }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 48)).apply {
                topMargin = dp(context, 8)
            }
        })

        setContentView(root)
        scan()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (addingExtra) TvStore.cancelAdd(prefs)
        super.onBackPressed()
    }

    private fun actionButton(label: String, bg: Int, fg: Int, p: Palette, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(fg)
            background = KiloMoteTheme.rippleSurface(bg, dpf(this@SetupActivity, 14f), p.border)
            layoutParams = LinearLayout.LayoutParams(0, dp(this@SetupActivity, 52), 1f)
            enableExpressivePress()
            setOnClickListener { KiloMoteTheme.haptic(it); onClick() }
        }

    private fun scan() {
        spinner.visibility = View.VISIBLE
        statusLabel.text = "Scanning Wi-Fi & hotspot for LG webOS TVs…"
        listBox.removeAllViews()
        Thread {
            val found = TvDiscovery.discoverDetailed(this)
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                spinner.visibility = View.GONE
                statusLabel.text = if (found.isEmpty()) "No TVs found automatically. Make sure the TV is on, or enter its IP." else "Tap a TV to pair:"
                found.forEach { tv -> addTvRow(tv.ip, tv.udn) }
            }
        }.start()
    }

    private fun addTvRow(ip: String, udn: String?) {
        val p = KiloMoteTheme.palette(this)
        val existing = TvStore.match(prefs, ip, udn)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = KiloMoteTheme.rippleSurface(p.surface, dpf(this@SetupActivity, 20f), p.border, dp(this@SetupActivity, 1), p.border)
            setPadding(dp(this@SetupActivity, 18), dp(this@SetupActivity, 16), dp(this@SetupActivity, 18), dp(this@SetupActivity, 16))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(this@SetupActivity, 10)
            }
            enableExpressivePress(0.97f)
            setOnClickListener {
                KiloMoteTheme.haptic(it)
                if (existing != null) {
                    TvStore.switchTo(prefs, existing.id)
                    finishToMain()
                } else {
                    pairTv(ip, udn)
                }
            }
        }
        card.addView(TextView(this).apply {
            text = existing?.name ?: "LG webOS TV"
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(p.ink)
        })
        card.addView(TextView(this).apply {
            text = if (existing != null) "$ip · Saved (tap to switch)" else ip
            textSize = 13f
            setTextColor(p.inkMuted)
        })
        listBox.addView(card)
    }

    private fun promptManualIp() {
        val input = EditText(this).apply {
            hint = "192.168.1.50"
            inputType = InputType.TYPE_CLASS_PHONE
        }
        AlertDialog.Builder(this)
            .setTitle("TV IP Address")
            .setView(input)
            .setPositiveButton("Connect") { _, _ ->
                val ip = input.text.toString().trim()
                if (ip.isNotEmpty()) pairTv(ip, null)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun pairTv(ip: String, udn: String?) {
        spinner.visibility = View.VISIBLE
        statusLabel.text = "Connecting to $ip… Accept the prompt on your TV."
        Thread {
            val resolvedUdn = udn ?: TvDiscovery.fingerprint(this, ip)
            client.saveTvIp(ip)
            prefs.edit().remove("client_key").apply()
            val res = client.pair(30_000)
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                spinner.visibility = View.GONE
                when (res) {
                    is WebOsClient.Result.Success -> promptName(resolvedUdn ?: "")
                    is WebOsClient.Result.NeedsPairing -> statusLabel.text = "Pairing timed out. Tap the TV again and accept on screen."
                    is WebOsClient.Result.Error -> {
                        statusLabel.text = "Failed: ${res.message}"
                        Toast.makeText(this, res.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }.start()
    }

    private fun promptName(udn: String) {
        val defaultName = TvStore.nextDefaultName(prefs)
        val input = EditText(this).apply {
            setText(defaultName)
            selectAll()
        }
        AlertDialog.Builder(this)
            .setTitle("Name this TV")
            .setView(input)
            .setCancelable(false)
            .setPositiveButton("Save") { _, _ ->
                TvStore.addFromLive(prefs, input.text.toString(), udn)
                finishToMain()
            }
            .show()
    }

    private fun finishToMain() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        })
        finish()
    }
}
