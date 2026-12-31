package com.kilomote.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kilomote.desktop.net.KeyFailGate
import com.kilomote.desktop.net.TvDiscovery
import com.kilomote.desktop.net.WebOsClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class RemoteController(
    private val store: ConfigStore = ConfigStore()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var config by mutableStateOf(store.snapshot())
        private set
    var status by mutableStateOf("No TV selected")
        private set
    var isConnected by mutableStateOf(false)
        private set
    var isScreenOff by mutableStateOf(false)
        private set
    var volume by mutableStateOf<Int?>(null)
        private set
    var muted by mutableStateOf(false)
        private set
    var brightness by mutableStateOf<Int?>(null)
        private set
    var foregroundTitle by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    /** True while a modal dialog is open; PC-keyboard shortcuts are suspended then. */
    var dialogOpen by mutableStateOf(false)

    val activeTv: TvDevice? get() = config.activeTv
    val hasTv: Boolean get() = config.tvs.isNotEmpty()

    private var generation = 0
    private var connectionJob: Job? = null
    private var wakeJob: Job? = null
    private var foregroundAppId: String? = null
    private var appTitles: Map<String, String> = emptyMap()
    private val stopWatchers = mutableListOf<() -> Unit>()
    private val keyGate = KeyFailGate()
    private val closed = AtomicBoolean(false)

    private val keyExecutor = ThreadPoolExecutor(
        1, 1, 10L, TimeUnit.SECONDS, LinkedBlockingQueue()
    ) { r -> Thread(r, "kilomote-key").apply { isDaemon = true } }.apply { allowCoreThreadTimeOut(true) }

    private val pointerExecutor = ThreadPoolExecutor(
        1, 1, 10L, TimeUnit.SECONDS, LinkedBlockingQueue(16),
        { r -> Thread(r, "kilomote-pointer").apply { isDaemon = true } },
        ThreadPoolExecutor.DiscardOldestPolicy()
    )

    private val client = WebOsClient(
        keyProvider = { ip -> store.snapshot().tvs.firstOrNull { it.ip == ip }?.clientKey },
        onClientKey = { ip, key ->
            if (store.setKeyForIp(ip, key)) publishConfig()
        },
        onMacs = { ip, macs ->
            if (store.setMacsForIp(ip, macs)) publishConfig()
        }
    )

    private fun publishConfig() {
        scope.launch(Dispatchers.Main.immediate) {
            config = store.snapshot()
        }
    }

    fun notify(text: String) {
        message = text
    }

    fun consumeMessage() {
        message = null
    }

    /** Connects to the selected TV and starts the state subscriptions. */
    fun refresh() {
        generation++
        val gen = generation
        connectionJob?.cancel()
        wakeJob?.cancel()
        stopWatchers()
        val tv = config.activeTv
        if (tv == null) {
            isConnected = false
            isScreenOff = false
            volume = null
            muted = false
            brightness = null
            foregroundTitle = null
            status = if (hasTv) "No TV selected" else "Add a TV to get started"
            return
        }
        client.tvIp = tv.ip
        client.tvMac = tv.mac
        client.resetConnection()
        isConnected = false
        isScreenOff = false
        volume = null
        muted = false
        brightness = null
        foregroundTitle = null
        foregroundAppId = null
        appTitles = emptyMap()
        status = "Connecting…"

        connectionJob = scope.launch {
            val presence = withContext(Dispatchers.IO) { client.probePresence(3000) }
            if (gen != generation) return@launch
            applyPresence(presence)
            if (presence is WebOsClient.Presence.On) {
                withContext(Dispatchers.IO) { client.warmPointerSession() }
                val state = withContext(Dispatchers.IO) { client.getTvState() }
                if (gen != generation) return@launch
                state?.let {
                    volume = it.volume
                    muted = it.muted
                    brightness = it.brightness
                }
                val apps = withContext(Dispatchers.IO) { client.listApps() }
                if (gen != generation) return@launch
                appTitles = apps.associate { it.id to it.title }
                foregroundAppId?.let { id ->
                    foregroundTitle = appTitles[id] ?: id
                    if (isConnected) status = foregroundTitle ?: "Connected"
                }
                startWatchers(gen)
            } else if (presence is WebOsClient.Presence.Unreachable) {
                scheduleReconnect(gen)
            }
        }
    }

    private fun applyPresence(presence: WebOsClient.Presence) {
        if (presence !is WebOsClient.Presence.On) {
            volume = null
            muted = false
            brightness = null
        }
        status = when (presence) {
            is WebOsClient.Presence.On -> foregroundTitle ?: "Connected"
            is WebOsClient.Presence.NeedsPairing -> "Pairing required"
            is WebOsClient.Presence.Unreachable -> "Offline"
            WebOsClient.Presence.Unknown -> "Unknown"
        }
        isConnected = presence is WebOsClient.Presence.On
        isScreenOff = (presence as? WebOsClient.Presence.On)?.screenOff == true
    }

    private fun startWatchers(gen: Int) {
        stopWatchers()
        stopWatchers += client.watchPower { live ->
            if (gen == generation) scope.launch(Dispatchers.Main.immediate) { applyPresence(live) }
        }
        stopWatchers += client.watchVolume { live ->
            if (gen == generation) scope.launch(Dispatchers.Main.immediate) {
                volume = live.volume
                muted = live.muted
            }
        }
        stopWatchers += client.watchForegroundApp { id ->
            if (gen == generation) scope.launch(Dispatchers.Main.immediate) {
                foregroundAppId = id
                foregroundTitle = id?.let { appTitles[it] ?: it }
                if (isConnected) status = foregroundTitle ?: "Connected"
            }
        }
    }

    private fun stopWatchers() {
        stopWatchers.forEach { runCatching { it() } }
        stopWatchers.clear()
    }

    private fun scheduleReconnect(gen: Int) {
        wakeJob = scope.launch {
            while (isActive && gen == generation) {
                delay(5000)
                val presence = withContext(Dispatchers.IO) { client.probePresence(2000) }
                if (gen != generation) return@launch
                if (presence is WebOsClient.Presence.On) {
                    wakeJob = null
                    refresh()
                    return@launch
                }
                if (presence is WebOsClient.Presence.NeedsPairing) {
                    applyPresence(presence)
                }
            }
        }
    }

    fun sendKey(key: String) {
        val queuedAt = System.currentTimeMillis()
        keyExecutor.execute {
            val res = keyGate.run(queuedAt, { it !is WebOsClient.Result.Success }) { client.pressKey(key) }
            if (res is WebOsClient.Result.NeedsPairing) {
                scope.launch(Dispatchers.Main.immediate) { notify("Accept the pairing prompt on the TV") }
            }
        }
    }

    fun pointerMove(dx: Int, dy: Int) {
        if (dx == 0 && dy == 0) return
        pointerExecutor.execute { client.pointerMove(dx, dy) }
    }

    fun pointerClick() {
        pointerExecutor.execute { client.pointerClick() }
    }

    fun pointerScroll(dx: Int, dy: Int) {
        pointerExecutor.execute { client.pointerScroll(dx, dy) }
    }

    fun toggleMute() {
        if (!isConnected) return
        val target = !muted
        muted = target
        val queuedAt = System.currentTimeMillis()
        keyExecutor.execute {
            val res = keyGate.run(queuedAt, { it !is WebOsClient.Result.Success }) { client.pressKey("MUTE") }
            if (res !is WebOsClient.Result.Success) {
                // The press was dropped or failed — undo the optimistic flip so the button
                // and the tray checkbox match the TV. watchVolume still reconciles later.
                scope.launch(Dispatchers.Main.immediate) {
                    if (muted == target) muted = !target
                    if (res is WebOsClient.Result.NeedsPairing) notify("Accept the pairing prompt on the TV")
                }
            }
        }
    }

    /**
     * Applies a PC-keyboard shortcut. Returns true if the key was handled (so the
     * window can consume it). Keys do nothing unless a TV is connected.
     */
    fun handleShortcut(key: PcKey): Boolean {
        val action = shortcutFor(key) ?: return false
        if (dialogOpen) return false
        if (!isConnected) return false
        when (action) {
            is ShortcutAction.Key -> sendKey(action.webOsKey)
            ShortcutAction.ToggleMute -> toggleMute()
        }
        return true
    }

    fun setVolumeLevel(level: Int) {
        val gen = generation
        keyExecutor.execute {
            if (gen != generation) return@execute
            val result = client.setVolume(level.coerceIn(0, 100))
            val actual = client.getVolume()?.volume
            scope.launch(Dispatchers.Main.immediate) {
                if (gen != generation) return@launch
                volume = actual
                when (result) {
                    is WebOsClient.Result.Error -> notify(result.message)
                    WebOsClient.Result.NeedsPairing -> notify("Accept the pairing prompt on the TV")
                    WebOsClient.Result.Success -> Unit
                }
            }
        }
    }

    fun setBrightnessLevel(level: Int) {
        val gen = generation
        keyExecutor.execute {
            if (gen != generation) return@execute
            val result = client.setBrightness(level.coerceIn(0, 100))
            val actual = client.getBrightness()
            scope.launch(Dispatchers.Main.immediate) {
                if (gen != generation) return@launch
                brightness = actual ?: level.coerceIn(0, 100)
                when (result) {
                    is WebOsClient.Result.Error -> notify(result.message)
                    WebOsClient.Result.NeedsPairing -> notify("Accept the pairing prompt on the TV")
                    WebOsClient.Result.Success -> Unit
                }
            }
        }
    }

    fun onPowerTap() {
        if (isConnected) {
            scope.launch {
                status = "Turning TV off…"
                val result = withContext(Dispatchers.IO) { client.turnOff() }
                if (result is WebOsClient.Result.Error) notify(result.message)
                delay(1200)
                refresh()
            }
        } else {
            val tv = activeTv ?: return
            if (tv.mac.isBlank()) {
                notify("No MAC address saved for wake-on-LAN. Edit the TV to add it.")
                return
            }
            wakeJob?.cancel()
            wakeJob = scope.launch {
                status = "Waking TV…"
                withContext(Dispatchers.IO) { client.sendWakeOnLan() }
                repeat(12) {
                    delay(1500)
                    val presence = withContext(Dispatchers.IO) { client.probePresence(1500) }
                    if (presence is WebOsClient.Presence.On) {
                        wakeJob = null
                        refresh()
                        return@launch
                    }
                }
                notify("TV did not wake up. Check that Mobile TV On / Wake-on-LAN is enabled.")
            }
        }
    }

    fun toggleScreen() {
        scope.launch {
            val turnOn = !isScreenOff
            val result = withContext(Dispatchers.IO) {
                if (turnOn) client.turnOffScreen() else client.turnOnScreen()
            }
            when (result) {
                WebOsClient.Result.Success -> isScreenOff = turnOn
                WebOsClient.Result.NeedsPairing -> notify("Accept the pairing prompt on the TV")
                is WebOsClient.Result.Error -> notify(result.message)
            }
        }
    }

    fun launchApp(appId: String) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { client.launchApp(appId) }
            reportResult(result)
        }
    }

    fun startInput(inputId: String) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { client.setInput(inputId) }
            reportResult(result)
        }
    }

    fun sendText(text: String, replace: Boolean = false) {
        if (text.isEmpty()) return
        keyExecutor.execute {
            val result = client.insertText(text, replace)
            if (result !is WebOsClient.Result.Success) scope.launch(Dispatchers.Main.immediate) { reportImeResult(result) }
        }
    }

    fun deleteText(count: Int) {
        if (count <= 0) return
        keyExecutor.execute {
            val result = client.deleteCharacters(count)
            if (result !is WebOsClient.Result.Success) scope.launch(Dispatchers.Main.immediate) { reportImeResult(result) }
        }
    }

    fun sendEnter() {
        keyExecutor.execute {
            val result = client.sendEnterKey()
            if (result !is WebOsClient.Result.Success) scope.launch(Dispatchers.Main.immediate) { reportImeResult(result) }
        }
    }

    fun showOnTv(message: String) {
        if (message.isBlank()) return
        scope.launch {
            val result = withContext(Dispatchers.IO) { client.showToast(message.trim()) }
            reportResult(result)
        }
    }

    fun openTvSettings(target: String, hint: String) {
        scope.launch {
            when (val result = withContext(Dispatchers.IO) { client.openSettings(target) }) {
                WebOsClient.Result.Success -> notify(hint)
                WebOsClient.Result.NeedsPairing -> notify("Accept the pairing prompt on the TV")
                is WebOsClient.Result.Error -> notify(result.message)
            }
        }
    }

    private fun reportResult(result: WebOsClient.Result) {
        when (result) {
            is WebOsClient.Result.Error -> notify(result.message)
            WebOsClient.Result.NeedsPairing -> notify("Accept the pairing prompt on the TV")
            WebOsClient.Result.Success -> Unit
        }
    }

    private var lastImeNotice = 0L

    /**
     * Reports a text-input failure at most once every few seconds, so a burst of keystrokes
     * does not flood the user with the same message. A timeout usually means no text field
     * is focused on the TV.
     */
    private fun reportImeResult(result: WebOsClient.Result) {
        val now = System.currentTimeMillis()
        if (now - lastImeNotice < 4000) return
        lastImeNotice = now
        when (result) {
            WebOsClient.Result.NeedsPairing -> notify("Accept the pairing prompt on the TV")
            is WebOsClient.Result.Error ->
                notify("Can't type right now. Tap a text field on the TV first (e.g. a search box).")
            WebOsClient.Result.Success -> Unit
        }
    }

    suspend fun loadInputs(): List<WebOsClient.InputSource> = withContext(Dispatchers.IO) {
        client.getExternalInputList()
    }

    suspend fun loadApps(): List<WebOsClient.AppInfo> = withContext(Dispatchers.IO) {
        client.listApps()
    }

    suspend fun loadModeChoices(mode: WebOsClient.Mode): kotlin.Result<List<Pair<String, String>>> =
        withContext(Dispatchers.IO) {
            val lookup = client.modeChoices(mode)
            lookup.map { choices ->
                if (choices.isEmpty()) choices else {
                    val current = client.currentMode(mode)
                    choices.sortedByDescending { it.first == current }
                }
            }
        }

    suspend fun applyMode(mode: WebOsClient.Mode, id: String): WebOsClient.Result =
        withContext(Dispatchers.IO) { client.applyMode(mode, id) }

    suspend fun discover(): List<TvDiscovery.Found> = withContext(Dispatchers.IO) {
        TvDiscovery.discover()
    }

    /**
     * Pairs with the TV and saves it. The TV shows its own confirmation prompt, so callers
     * should show "Accept the prompt on your TV" while this suspends.
     */
    suspend fun addTv(ip: String): AddTvOutcome {
        val cleanIp = ip.trim()
        if (cleanIp.isBlank()) return AddTvOutcome.Error("Enter the TV IP address")
        return withContext(Dispatchers.IO) {
            client.tvIp = cleanIp
            client.tvMac = ""
            client.resetConnection()
            when (val result = client.pair(30_000)) {
                is WebOsClient.Result.Success -> {
                    val key = client.keyFor(cleanIp).orEmpty()
                    val macs = runCatching { client.fetchMacsNow() }.getOrDefault(emptyList())
                    val mac = macs.joinToString(", ")
                    val existing = store.snapshot().tvs.firstOrNull { it.ip == cleanIp }
                    val tv = if (existing != null) {
                        store.updateTv(existing.id, existing.name, cleanIp, mac.ifBlank { existing.mac }, key)
                        store.selectTv(existing.id)
                        store.snapshot().tvs.first { it.id == existing.id }
                    } else {
                        store.addTv("", cleanIp, key, mac)
                    }
                    withContext(Dispatchers.Main.immediate) {
                        config = store.snapshot()
                        refresh()
                    }
                    AddTvOutcome.Added(tv)
                }
                WebOsClient.Result.NeedsPairing ->
                    AddTvOutcome.Error("Pairing timed out. Accept the prompt on the TV, then try again.")
                is WebOsClient.Result.Error -> AddTvOutcome.Error(result.message)
            }
        }
    }

    fun selectTv(id: String) {
        store.selectTv(id)
        config = store.snapshot()
        refresh()
    }

    fun removeTv(id: String) {
        store.removeTv(id)
        config = store.snapshot()
        refresh()
    }

    fun updateTv(id: String, name: String, ip: String, mac: String) {
        store.updateTv(id, name, ip, mac)
        config = store.snapshot()
        if (config.activeId == id) refresh()
    }

    fun setShortcuts(shortcuts: List<Shortcut>) {
        val tv = activeTv ?: return
        store.setShortcuts(tv.id, shortcuts)
        config = store.snapshot()
    }

    fun setLightTheme(light: Boolean) {
        store.setLightTheme(light)
        config = store.snapshot()
    }

    fun setTouchpadDefault(enabled: Boolean) {
        store.setTouchpadDefault(enabled)
        config = store.snapshot()
    }

    fun setAlwaysOnTop(enabled: Boolean) {
        store.setAlwaysOnTop(enabled)
        config = store.snapshot()
    }

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        stopWatchers()
        wakeJob?.cancel()
        connectionJob?.cancel()
        scope.cancel()
        client.close()
        keyExecutor.shutdownNow()
        pointerExecutor.shutdownNow()
    }

    sealed class AddTvOutcome {
        data class Added(val tv: TvDevice) : AddTvOutcome()
        data class Error(val message: String) : AddTvOutcome()
    }
}
