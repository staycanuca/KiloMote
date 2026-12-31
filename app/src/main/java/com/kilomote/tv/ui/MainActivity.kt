package com.kilomote.tv.ui

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kilomote.tv.data.AppShortcuts
import com.kilomote.tv.data.TvStore
import com.kilomote.tv.net.KeyFailGate
import com.kilomote.tv.net.WebOsClient
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {

    private val prefs by lazy { getSharedPreferences("webos", Context.MODE_PRIVATE) }
    private val client by lazy { WebOsClient(this) }
    private val uiHandler = Handler(Looper.getMainLooper())
    private val keyGate = KeyFailGate()
    private val keyExecutor = ThreadPoolExecutor(
        1, 1, 10L, TimeUnit.SECONDS, LinkedBlockingQueue()
    ) { r -> Thread(r, "kilomote-key").apply { isDaemon = true } }.apply { allowCoreThreadTimeOut(true) }
    private val pointerExecutor = ThreadPoolExecutor(
        1, 1, 10L, TimeUnit.SECONDS, LinkedBlockingQueue(16),
        ThreadPoolExecutor.DiscardOldestPolicy()
    )

    private var stopWatching: (() -> Unit)? = null
    private var stopWatchingFg: (() -> Unit)? = null
    private var stopWatchingVol: (() -> Unit)? = null
    private var tvOn by mutableStateOf(false)
    private var screenOff by mutableStateOf(false)
    private var currentVol by mutableStateOf<Int?>(null)
    private var muted by mutableStateOf(false)
    private var currentBrt by mutableStateOf<Int?>(null)
    private var connectionStatus by mutableStateOf("Connecting…")
    @Volatile private var sessionGeneration = 0
    private var foregroundTitle: String? = null
    private var modeDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShareIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    private val hasTv: Boolean get() = client.tvIp.isNotBlank() || TvStore.list(prefs).isNotEmpty()

    private fun openSetup() {
        startActivity(Intent(this, SetupActivity::class.java).putExtra("add_tv", hasTv))
    }

    private fun navigate(dest: AppDestination) {
        val tab = when (dest) {
            AppDestination.REMOTE -> return
            AppDestination.CAST -> com.lgcast.player.MainActivity.TAB_CAST
            AppDestination.DRIVE -> com.lgcast.player.MainActivity.TAB_DRIVE
            AppDestination.SETTINGS -> com.lgcast.player.MainActivity.TAB_SETTINGS
        }
        startActivity(
            Intent(this, com.lgcast.player.MainActivity::class.java)
                .putExtra(com.lgcast.player.MainActivity.EXTRA_TAB, tab)
        )
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return
        if (!hasTv) { Toast.makeText(this, "Pair a TV first", Toast.LENGTH_SHORT).show(); return }
        val raw = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val url = Regex("https?://\\S+").find(raw)?.value ?: return
        Toast.makeText(this, "Opening on TV…", Toast.LENGTH_SHORT).show()
        Thread { client.openUrl(url) }.start()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP -> {
            window.decorView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            stepVolume(+1)
            true
        }
        KeyEvent.KEYCODE_VOLUME_DOWN -> {
            window.decorView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            stepVolume(-1)
            true
        }
        else -> super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        if (prefs.getBoolean("keep_screen_on", false)) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        currentVol = null
        currentBrt = null
        buildUi()
        refreshConnection()
    }

    override fun onPause() {
        super.onPause()
        sessionGeneration++
        modeDialog?.dismiss()
        modeDialog = null
        stopWatching?.invoke(); stopWatching = null
        stopWatchingFg?.invoke(); stopWatchingFg = null
        stopWatchingVol?.invoke(); stopWatchingVol = null
    }

    /** Manual reconnect (the "Reconnect" button shown when the TV is offline). Drops the old
     *  session's watchers and probes the TV again. */
    private fun reconnect() {
        sessionGeneration++
        stopWatching?.invoke(); stopWatching = null
        stopWatchingFg?.invoke(); stopWatchingFg = null
        stopWatchingVol?.invoke(); stopWatchingVol = null
        currentVol = null
        currentBrt = null
        muted = false
        connectionStatus = "Connecting…"
        client.resetConnection()
        refreshConnection()
    }

    private fun buildUi() {
        val palette = KiloMoteTheme.palette(this)
        KiloMoteTheme.applySystemBars(this, palette, padInsets = false)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = if (palette.isDark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent),
            navigationBarStyle = if (palette.isDark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        )
        val tvPresent = hasTv
        setContent {
            RemoteScreen(
                palette = palette,
                dynamicColor = prefs.getBoolean(KiloMoteTheme.PREF_DYNAMIC, KiloMoteTheme.DYNAMIC_DEFAULT),
                hasTv = tvPresent,
                onNavigate = ::navigate,
                onAddTv = ::openSetup,
                tvName = if (tvPresent) TvStore.activeName(prefs) else "No TV",
                status = connectionStatus,
                isConnected = tvOn,
                isScreenOff = screenOff,
                volume = currentVol,
                muted = muted,
                brightness = currentBrt,
                startWithTouchpad = prefs.getBoolean("touchpad_instead_of_dpad", false),
                shortcuts = AppShortcuts.get(prefs),
                onPower = ::onPowerTap,
                onReconnect = ::reconnect,
                onSelectTv = ::showTvSwitcher,
                onSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
                onEditFavourites = {
                    if (!hasTv) openSetup()
                    else startActivity(Intent(this, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_PICK_SHORTCUTS, true))
                },
                onLaunchApp = { id -> Thread { client.launchApp(id) }.start() },
                onSendKey = ::sendKey,
                onPointerMove = { dx, dy -> pointerExecutor.execute { client.pointerMove(dx, dy) } },
                onPointerClick = { pointerExecutor.execute { client.pointerClick() } },
                onBrightnessChange = { changeLevel(false, it) },
                onBrightnessUnavailable = {
                    updateLevel(false, null)
                    openTvSettings("picture", "Adjust brightness in the TV’s Picture settings")
                },
                onChannelUp = { sendKey("CHANNELUP") },
                onChannelDown = { sendKey("CHANNELDOWN") },
                onInput = ::showInputPicker,
                onScreen = {
                    Thread {
                        if (screenOff) client.turnOnScreen() else client.turnOffScreen()
                        uiHandler.post { screenOff = !screenOff }
                    }.start()
                },
                onPicture = { showModes(WebOsClient.Mode.PICTURE) },
                onSound = { showModes(WebOsClient.Mode.SOUND) },
                onAudio = { openTvSettings("sound", "Choose Sound Out in the TV’s Sound settings") },
                onMessage = ::showTvMessageDialog,
                onType = ::showKeyboardDialog
            )
        }
    }

    private fun sendKey(key: String) {
        val queuedAt = System.currentTimeMillis()
        keyExecutor.execute {
            val res = keyGate.run(queuedAt, { it !is WebOsClient.Result.Success }) { client.pressKey(key) }
            if (res is WebOsClient.Result.NeedsPairing) uiHandler.post { Toast.makeText(this, "Accept pairing on TV", Toast.LENGTH_SHORT).show() }
        }
    }

    private fun onPowerTap() {
        Thread { if (tvOn) client.turnOff() else client.sendWakeOnLan() }.start()
    }

    private fun refreshConnection() {
        if (!hasTv) {
            tvOn = false
            connectionStatus = "Tap Add TV to pair"
            return
        }
        val generation = sessionGeneration
        Thread {
            val presence = client.probePresence(2000)
            val online = presence is WebOsClient.Presence.On
            if (online) client.warmPointerSession()
            val state = if (online) client.getTvState() else null
            uiHandler.post {
                if (generation != sessionGeneration || isFinishing) return@post
                updatePresenceUi(presence)
                updateLevel(true, state?.volume)
                updateLevel(false, state?.brightness)
                muted = state?.muted ?: false
                stopWatching = client.watchPower { live -> uiHandler.post {
                    if (generation == sessionGeneration) updatePresenceUi(live)
                } }
                stopWatchingVol = client.watchVolume { live -> uiHandler.post {
                    if (generation == sessionGeneration) {
                        updateLevel(true, live.volume)
                        muted = live.muted
                    }
                } }
            }
            val titles = if (online) client.listApps().associate { it.id to it.title } else emptyMap()
            uiHandler.post {
                if (generation != sessionGeneration || isFinishing) return@post
                stopWatchingFg = client.watchForegroundApp { id -> uiHandler.post {
                    if (generation == sessionGeneration) {
                        foregroundTitle = titles[id] ?: id
                        if (tvOn) connectionStatus = foregroundTitle ?: "Connected"
                    }
                } }
            }
        }.start()
    }

    private fun stepVolume(delta: Int) {
        sendKey(if (delta > 0) "VOLUMEUP" else "VOLUMEDOWN")
    }

    private fun changeLevel(isVolume: Boolean, target: Int) {
        val generation = sessionGeneration
        keyExecutor.execute {
            if (generation != sessionGeneration) return@execute
            val result = if (isVolume) client.setVolume(target) else client.setBrightness(target)
            val actual = if (isVolume) client.getVolume()?.volume else client.getBrightness()
            uiHandler.post {
                if (generation != sessionGeneration || isFinishing) return@post
                updateLevel(isVolume, actual)
                val message = when (result) {
                    is WebOsClient.Result.Error -> result.message
                    WebOsClient.Result.NeedsPairing -> "Accept pairing on TV"
                    WebOsClient.Result.Success -> null
                }
                if (message != null) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateLevel(isVolume: Boolean, value: Int?) {
        if (isVolume) {
            currentVol = value
        } else {
            currentBrt = value
        }
    }

    private fun updatePresenceUi(presence: WebOsClient.Presence) {
        if (presence !is WebOsClient.Presence.On) {
            updateLevel(true, null)
            updateLevel(false, null)
            muted = false
        }
        connectionStatus = when (presence) {
            is WebOsClient.Presence.On -> foregroundTitle ?: "Connected"
            WebOsClient.Presence.NeedsPairing -> "Pairing required"
            else -> "Offline"
        }
        when (presence) {
            is WebOsClient.Presence.On -> { tvOn = true; screenOff = presence.screenOff }
            is WebOsClient.Presence.NeedsPairing -> tvOn = false
            else -> tvOn = false
        }
    }

    private fun showTvSwitcher() {
        val tvs = TvStore.list(prefs)
        if (tvs.isEmpty()) { openSetup(); return }
        val names = tvs.map { it.name }.toTypedArray() + "Add another TV…"
        AlertDialog.Builder(this).setTitle("TVs").setItems(names) { _, which ->
            if (which == tvs.size) startActivity(Intent(this, SetupActivity::class.java).putExtra("add_tv", true))
            else { TvStore.switchTo(prefs, tvs[which].id); client.resetConnection(); recreate() }
        }.show()
    }

    private fun showInputPicker() {
        Thread {
            val inputs = client.getExternalInputList()
            runOnUiThread {
                if (inputs.isEmpty()) Toast.makeText(this, "TV not reachable", Toast.LENGTH_SHORT).show()
                else AlertDialog.Builder(this).setTitle("Input").setItems(inputs.map { it.label }.toTypedArray()) { _, i ->
                    Thread { client.setInput(inputs[i].id) }.start()
                }.show()
            }
        }.start()
    }

    private fun showModes(mode: WebOsClient.Mode) {
        val generation = sessionGeneration
        fun available() = generation == sessionGeneration && !isFinishing
        fun sheet(builder: AlertDialog.Builder): AlertDialog = builder
            .setTitle(mode.title).setNegativeButton("Cancel", null).create().also {
                modeDialog = it
                it.window?.setGravity(Gravity.BOTTOM)
                it.show()
            }
        fun fallback(message: String) {
            sheet(AlertDialog.Builder(this).setMessage(message).setPositiveButton("TV settings") { _, _ ->
                openTvSettings(mode.category, "Choose your mode on the TV")
            })
        }
        val loading = sheet(AlertDialog.Builder(this).setMessage("Reading modes from the TV…"))
        Thread {
            val lookup = client.modeChoices(mode)
            val choices = lookup.getOrNull().orEmpty()
            val current = if (choices.isEmpty()) null else client.currentMode(mode)
            runOnUiThread {
                if (!available() || !loading.isShowing) return@runOnUiThread
                loading.dismiss()
                if (choices.isEmpty()) {
                    fallback(lookup.exceptionOrNull()?.message ?: "The TV didn’t provide any selectable modes.")
                } else {
                    sheet(AlertDialog.Builder(this).setSingleChoiceItems(
                        choices.map { it.second }.toTypedArray(), choices.indexOfFirst { it.first == current }
                    ) { dialog, index ->
                        dialog.dismiss()
                        val (id, label) = choices[index]
                        Thread {
                            val result = client.applyMode(mode, id)
                            val confirmed = result == WebOsClient.Result.Success && client.currentMode(mode) == id
                            runOnUiThread applied@{
                                if (!available()) return@applied
                                if (confirmed) Toast.makeText(this, label, Toast.LENGTH_SHORT).show()
                                else fallback(when (result) {
                                    WebOsClient.Result.NeedsPairing -> "Accept pairing on the TV."
                                    is WebOsClient.Result.Error -> result.message
                                    WebOsClient.Result.Success -> "The TV hasn’t confirmed the change."
                                })
                            }
                        }.start()
                    })
                }
            }
        }.start()
    }

    private fun openTvSettings(target: String, instructions: String) {
        Thread {
            val message = when (val result = client.openSettings(target)) {
                WebOsClient.Result.Success -> instructions
                WebOsClient.Result.NeedsPairing -> "Accept pairing on TV"
                is WebOsClient.Result.Error -> result.message
            }
            runOnUiThread {
                if (!isFinishing) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun showTvMessageDialog() {
        val input = EditText(this).apply { hint = "Dinner is ready!" }
        AlertDialog.Builder(this).setTitle("Send Message to TV").setView(input)
            .setPositiveButton("Send") { _, _ ->
                val msg = input.text.toString().trim()
                if (msg.isNotEmpty()) Thread { client.showToast(msg) }.start()
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun showKeyboardDialog() {
        var prev = ""
        val input = EditText(this).apply {
            hint = "Type to send to TV…"; imeOptions = EditorInfo.IME_ACTION_SEND; setSingleLine(true)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val cur = s?.toString() ?: ""; if (cur == prev) return
                    val diff = cur.length - prev.length
                    if (cur.startsWith(prev) && diff > 0) Thread { client.insertText(cur.substring(prev.length)) }.start()
                    else if (prev.startsWith(cur) && diff < 0) Thread { client.deleteCharacters(-diff) }.start()
                    else Thread { client.insertText(cur, replace = true) }.start()
                    prev = cur
                }
            })
            setOnEditorActionListener { _, id, _ ->
                if (id == EditorInfo.IME_ACTION_SEND) { Thread { client.sendEnterKey() }.start(); true } else false
            }
        }
        AlertDialog.Builder(this).setTitle("TV Keyboard").setView(input)
            .setPositiveButton("Enter") { _, _ -> Thread { client.sendEnterKey() }.start() }
            .setNegativeButton("Close", null).show()
    }
}
