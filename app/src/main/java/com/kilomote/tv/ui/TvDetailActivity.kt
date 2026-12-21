package com.kilomote.tv.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.kilomote.tv.data.TvStore
import com.kilomote.tv.net.WebOsClient
import com.kilomote.tv.ui.KiloMoteTheme.dp
import com.kilomote.tv.ui.KiloMoteTheme.dpf
import com.kilomote.tv.ui.KiloMoteTheme.enableExpressivePress

class TvDetailActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("webos", Context.MODE_PRIVATE) }
    private val client by lazy { WebOsClient(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tvId = intent.getStringExtra("tv_id") ?: TvStore.activeId(prefs)
        val tv = TvStore.list(prefs).firstOrNull { it.id == tvId } ?: run { finish(); return }

        val p = KiloMoteTheme.palette(this)
        KiloMoteTheme.applySystemBars(this, p)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.bg)
            setPadding(dp(this@TvDetailActivity, 20), dp(this@TvDetailActivity, 24), dp(this@TvDetailActivity, 20), dp(this@TvDetailActivity, 20))
        }

        root.addView(KiloMoteTheme.heading(this, tv.name, p))

        fun field(label: String, value: String): EditText {
            val fieldId = android.view.View.generateViewId()
            root.addView(TextView(this).apply {
                labelFor = fieldId
                text = label; textSize = 12f; setTextColor(p.inkMuted)
                setPadding(0, dp(this@TvDetailActivity, 8), 0, dp(this@TvDetailActivity, 4))
            })
            return EditText(this).apply {
                id = fieldId
                setText(value); setTextColor(p.ink); setHintTextColor(p.inkMuted)
                background = KiloMoteTheme.rippleSurface(p.surface, dpf(this@TvDetailActivity, 14f), p.border, dp(context, 1), p.border)
                setPadding(dp(this@TvDetailActivity, 14), dp(this@TvDetailActivity, 12), dp(this@TvDetailActivity, 14), dp(this@TvDetailActivity, 12))
                root.addView(this)
            }
        }

        val nameInput = field("TV Name", tv.name)
        val ipInput = field("IP Address", tv.ip)
        val macInput = field("MAC Address(es) for Wake-on-LAN", tv.mac)

        root.addView(TextView(this).apply {
            text = "Save"
            textSize = 15f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER; setTextColor(p.onAccent)
            background = KiloMoteTheme.rippleSurface(p.accent, dpf(this@TvDetailActivity, 14f), p.border)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this@TvDetailActivity, 52)).apply {
                topMargin = dp(this@TvDetailActivity, 20)
            }
            enableExpressivePress()
            setOnClickListener {
                TvStore.update(prefs, tv.id, nameInput.text.toString(), ipInput.text.toString().trim(), macInput.text.toString().trim())
                client.resetConnection()
                Toast.makeText(this@TvDetailActivity, "Saved", Toast.LENGTH_SHORT).show()
                finish()
            }
        })

        root.addView(TextView(this).apply {
            text = "Remove TV"
            textSize = 15f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER; setTextColor(p.danger)
            background = KiloMoteTheme.rippleSurface(p.surface, dpf(this@TvDetailActivity, 14f), p.border)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this@TvDetailActivity, 48)).apply {
                topMargin = dp(this@TvDetailActivity, 10)
            }
            enableExpressivePress()
            setOnClickListener {
                AlertDialog.Builder(this@TvDetailActivity)
                    .setTitle("Remove ${tv.name}?")
                    .setPositiveButton("Remove") { _, _ ->
                        TvStore.remove(prefs, tv.id)
                        client.resetConnection()
                        finish()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        })

        setContentView(ScrollView(this).apply { setBackgroundColor(p.bg); addView(root) })
    }
}
