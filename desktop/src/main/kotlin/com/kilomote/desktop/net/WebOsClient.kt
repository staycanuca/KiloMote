package com.kilomote.desktop.net

import org.json.JSONArray
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import javax.net.SocketFactory
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

fun macList(s: String): List<String> = s.split(Regex("[,;\\s]+")).filter { it.isNotEmpty() }

/**
 * LG webOS SSAP client for the desktop app.
 *
 * The Android version reads pairing keys from SharedPreferences; this variant receives keys
 * through [keyProvider] and reports newly granted keys / MAC addresses through callbacks.
 * The protocol itself is unchanged and runs on a plain JVM.
 */
class WebOsClient(
    private val keyProvider: (String) -> String? = { null },
    private val onClientKey: (String, String) -> Unit = { _, _ -> },
    private val onMacs: (String, List<String>) -> Unit = { _, _ -> }
) {

    @Volatile var tvIp: String = ""
    @Volatile var tvMac: String = ""

    private val localKeys = ConcurrentHashMap<String, String>()

    fun keyFor(ip: String): String? =
        localKeys[ip]?.takeIf { it.isNotBlank() }
            ?: keyProvider(ip)?.takeIf { it.isNotBlank() }

    private fun wsUrl(ip: String = tvIp, port: Int = 3001): String? =
        ip.takeIf { it.isNotBlank() }?.let { "wss://$it:$port" }

    sealed class Result {
        data object Success : Result()
        data object NeedsPairing : Result()
        data class Error(val message: String) : Result()
    }

    sealed class Presence {
        data object Unknown : Presence()
        data object Unreachable : Presence()
        data object NeedsPairing : Presence()
        data class On(val screenOff: Boolean) : Presence()
    }

    data class VolumeState(val volume: Int, val muted: Boolean, val adjustVolume: Boolean) {
        companion object {
            fun from(payload: JSONObject): VolumeState? {
                val status = payload.optJSONObject("volumeStatus") ?: payload
                val volume = status.optInt("volume", -1).takeIf { it in 0..100 } ?: return null
                return VolumeState(
                    volume,
                    status.optBoolean("muteStatus", payload.optBoolean("muted")),
                    status.optBoolean("adjustVolume", payload.optBoolean("adjustVolume", true))
                )
            }
        }
    }

    data class TvState(val brightness: Int?, val volume: Int?, val muted: Boolean)
    data class InputSource(val id: String, val label: String)
    data class AppInfo(val id: String, val title: String)

    fun sendWakeOnLan() {
        val macs = macList(tvMac).ifEmpty { return }
        val ip = tvIp
        val targets = linkedSetOf("255.255.255.255")
        if (ip.isNotBlank()) targets.add(ip)
        val target = runCatching { InetAddress.getByName(ip) as? Inet4Address }.getOrNull()
        if (target != null) {
            runCatching {
                NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                    .filter { it.isUp && !it.isLoopback }
                    .forEach { ni ->
                        ni.interfaceAddresses.forEach { link ->
                            val address = link.address as? Inet4Address ?: return@forEach
                            if (!address.isSiteLocalAddress) return@forEach
                            val subnet = Ipv4Subnet(address, link.networkPrefixLength.toInt())
                            if (subnet.contains(target)) subnet.broadcast?.hostAddress?.let(targets::add)
                        }
                    }
            }
        }
        for (mac in macs) {
            val macBytes = runCatching {
                mac.split(":", "-").map { it.toInt(16).toByte() }.toByteArray()
            }.getOrNull()?.takeIf { it.size == 6 } ?: continue
            val packet = ByteArray(6 + 16 * 6)
            for (i in 0..5) packet[i] = 0xFF.toByte()
            for (i in 0..15) for (j in 0..5) packet[6 + i * 6 + j] = macBytes[j]
            for (targetIp in targets) {
                runCatching {
                    DatagramSocket().use { socket ->
                        socket.broadcast = true
                        socket.send(DatagramPacket(packet, packet.size, InetAddress.getByName(targetIp), 9))
                    }
                }
            }
        }
    }

    private fun buildRegistration(clientKey: String?) = JSONObject().apply {
        put("id", "reg_0")
        put("type", "register")
        put("payload", JSONObject().apply {
            put("forcePairing", false)
            put("pairingType", "PROMPT")
            if (clientKey != null) put("client-key", clientKey)
            put("manifest", JSONObject().apply {
                put("manifestVersion", 1)
                put("appVersion", "1.1")
                put("permissions", JSONArray().apply { PERMISSIONS.forEach { put(it) } })
            })
        })
    }

    private enum class CmdState { CONNECTING, READY, NEEDS_PAIRING, DEAD }

    private sealed class CmdReply {
        data class Ok(val payload: JSONObject?) : CmdReply()
        data object NeedsPairing : CmdReply()
        data class Error(val message: String) : CmdReply()
    }

    private inner class CommandSession(val ip: String) {
        @Volatile var state = CmdState.CONNECTING
        private val readyLatch = CountDownLatch(1)
        private val nextId = AtomicInteger(1)
        private val pending = ConcurrentHashMap<String, (CmdReply) -> Unit>()
        private val subs = ConcurrentHashMap<String, (JSONObject, String) -> Unit>()
        @Volatile private var ws: MiniWebSocket? = null
        @Volatile var maybeUp = false

        fun connect() {
            val url = wsUrl(ip) ?: run { die("No TV IP"); return }
            ws = MiniWebSocket(
                url = url,
                socketFactory = SocketFactory.getDefault(),
                connectTimeoutMs = 3000,
                pingIntervalMs = 20_000L,
                listener = object : MiniWebSocket.Listener {
                    override fun onOpen(ws: MiniWebSocket) {
                        maybeUp = true
                        ws.send(buildRegistration(keyFor(ip)).toString())
                    }

                    override fun onMessage(ws: MiniWebSocket, text: String) {
                        val f = runCatching { JSONObject(text) }.getOrNull() ?: return
                        val id = f.optString("id")
                        val type = f.optString("type")
                        if (id == "reg_0") {
                            when (type) {
                                "registered" -> {
                                    val key = f.optJSONObject("payload")?.optString("client-key")
                                    if (!key.isNullOrEmpty()) {
                                        localKeys[ip] = key
                                        onClientKey(ip, key)
                                    }
                                    state = CmdState.READY
                                    readyLatch.countDown()
                                    if (tvMac.isEmpty() && ip == tvIp) fetchMacsAsync(ip)
                                }
                                "response" -> {
                                    state = CmdState.NEEDS_PAIRING
                                    readyLatch.countDown()
                                }
                                "error" -> die(frameErrorText(f) ?: "Pairing error")
                            }
                            return
                        }
                        subs[id]?.let { cb -> cb(f, text); return }
                        val cb = pending.remove(id) ?: return
                        when {
                            type == "error" -> cb(CmdReply.Error(frameErrorText(f) ?: "Error"))
                            responseFailed(f) -> cb(CmdReply.Error(frameErrorText(f) ?: "Failed"))
                            else -> cb(CmdReply.Ok(f.optJSONObject("payload")))
                        }
                    }

                    override fun onClosed(ws: MiniWebSocket, code: Int, reason: String) = die(reason.ifEmpty { "Closed" })
                    override fun onFailure(ws: MiniWebSocket, error: Throwable) = die(error.message ?: "Connection failed")
                }
            ).also { it.connectAsync() }
        }

        private fun fetchMacsAsync(ip: String) {
            Thread({
                val macs = fetchMacsFromSession(this, ip)
                if (macs.isNotEmpty() && ip == tvIp) onMacs(ip, macs)
            }, "fetch-macs").apply { isDaemon = true }.start()
        }

        private fun die(msg: String) {
            state = CmdState.DEAD
            maybeUp = false
            readyLatch.countDown()
            val err = CmdReply.Error(msg)
            pending.keys.toList().forEach { pending.remove(it)?.invoke(err) }
            subs.clear()
        }

        fun awaitReady(timeoutMs: Long = 5000): CmdState {
            readyLatch.await(timeoutMs, TimeUnit.MILLISECONDS)
            return state
        }

        fun send(uri: String, payload: JSONObject = JSONObject(), timeoutSecs: Long = 6): CmdReply {
            val st = awaitReady()
            if (st == CmdState.NEEDS_PAIRING) return CmdReply.NeedsPairing
            if (st != CmdState.READY) return CmdReply.Error("Can't connect to TV")
            val id = "cmd_${nextId.getAndIncrement()}"
            val latch = CountDownLatch(1)
            val ref = AtomicReference<CmdReply>(CmdReply.Error("Timeout"))
            pending[id] = { r -> ref.set(r); latch.countDown() }
            val msg = JSONObject().put("id", id).put("type", "request").put("uri", uri).put("payload", payload).toString()
            if (ws?.send(msg) != true) {
                pending.remove(id)
                return CmdReply.Error("Send failed")
            }
            latch.await(timeoutSecs, TimeUnit.SECONDS)
            pending.remove(id)
            return ref.get()
        }

        fun subscribe(uri: String, payload: JSONObject = JSONObject(), listener: (JSONObject, String) -> Unit): String? {
            if (awaitReady() != CmdState.READY) return null
            val id = "sub_${nextId.getAndIncrement()}"
            subs[id] = listener
            val msg = JSONObject().put("id", id).put("type", "subscribe").put("uri", uri).put("payload", payload).toString()
            if (ws?.send(msg) != true) {
                subs.remove(id)
                return null
            }
            return id
        }

        fun unsubscribe(id: String) {
            subs.remove(id)
            ws?.send(JSONObject().put("id", id).put("type", "unsubscribe").toString())
        }

        fun inUse() = state != CmdState.DEAD && ip == tvIp

        fun close() {
            state = CmdState.DEAD
            ws?.close(1000, "closed")
        }
    }

    private inner class PointerSession(val ip: String) {
        @Volatile var alive = true
        @Volatile var ready = false
        private val queue = PointerQueue()
        private val readyLatch = CountDownLatch(1)
        private val lock = Any()
        @Volatile private var pws: MiniWebSocket? = null

        fun connect() {
            val cmd = commandSession()
            if (cmd.awaitReady(5000) != CmdState.READY) {
                fail()
                return
            }
            val r = cmd.send("ssap://com.webos.service.networkinput/getPointerInputSocket", JSONObject(), 5)
            val path = (r as? CmdReply.Ok)?.payload?.optString("socketPath")?.takeIf { it.isNotEmpty() }
            if (path == null) {
                fail()
                return
            }
            pws = MiniWebSocket(
                url = path,
                socketFactory = SocketFactory.getDefault(),
                connectTimeoutMs = 3000,
                pingIntervalMs = 20_000L,
                listener = object : MiniWebSocket.Listener {
                    override fun onOpen(ws: MiniWebSocket) {
                        val drained = synchronized(lock) {
                            ready = true
                            queue.drain()
                        }
                        drained.forEach { ws.send(it.frame) }
                        readyLatch.countDown()
                    }

                    override fun onMessage(ws: MiniWebSocket, text: String) {}
                    override fun onClosed(ws: MiniWebSocket, code: Int, reason: String) = fail()
                    override fun onFailure(ws: MiniWebSocket, error: Throwable) = fail()
                }
            ).also { it.connectAsync() }
        }

        private fun fail() {
            synchronized(lock) {
                alive = false
                ready = false
                queue.clear()
            }
            readyLatch.countDown()
        }

        fun waitReady(): Boolean {
            readyLatch.await(5, TimeUnit.SECONDS)
            return ready && alive
        }

        private fun post(frame: String, kind: PointerQueue.Kind, name: String? = null, dx: Int = 0, dy: Int = 0): Boolean {
            synchronized(lock) {
                if (!alive) return false
                if (!ready) return queue.enqueue(PointerQueue.Entry(frame, kind, name, dx, dy))
            }
            return pws?.send(frame) == true
        }

        fun sendKey(key: String) = post("type:button\nname:$key\n\n", PointerQueue.Kind.KEY, name = key)
        fun click() = post("type:click\n\n", PointerQueue.Kind.CLICK)
        fun scroll(dx: Int, dy: Int) = post("type:scroll\ndx:$dx\ndy:$dy\n\n", PointerQueue.Kind.SCROLL, dx = dx, dy = dy)

        fun move(dx: Int, dy: Int) {
            if (!alive || !ready) return
            pws?.send("type:move\ndx:$dx\ndy:$dy\ndown:0\n\n")
        }

        fun close() {
            fail()
            pws?.close(1000, "closed")
        }
    }

    private val sessionLock = Any()
    @Volatile private var sharedCmd: CommandSession? = null
    @Volatile private var sharedPtr: PointerSession? = null

    private fun commandSession(): CommandSession = synchronized(sessionLock) {
        val cur = sharedCmd
        if (cur != null && cur.inUse()) return cur
        cur?.close()
        CommandSession(tvIp).also { sharedCmd = it; it.connect() }
    }

    private fun pointerSession(): PointerSession? = synchronized(sessionLock) {
        if (tvIp.isBlank()) return null
        val cur = sharedPtr
        if (cur != null && cur.alive && cur.ip == tvIp) return cur
        cur?.close()
        PointerSession(tvIp).also {
            sharedPtr = it
            Thread({ it.connect() }, "ptr-connect").apply { isDaemon = true }.start()
        }
    }

    fun resetConnection() = synchronized(sessionLock) {
        sharedPtr?.close(); sharedPtr = null
        sharedCmd?.close(); sharedCmd = null
    }

    fun warmPointerSession() {
        if (tvIp.isNotBlank()) pointerSession()
    }

    private fun execute(uri: String, payload: JSONObject = JSONObject(), timeoutSecs: Long = 6): Result {
        if (tvIp.isBlank()) return Result.Error("No TV IP configured")
        return when (val r = commandSession().send(uri, payload, timeoutSecs)) {
            is CmdReply.Ok -> Result.Success
            is CmdReply.NeedsPairing -> Result.NeedsPairing
            is CmdReply.Error -> Result.Error(r.message)
        }
    }

    private fun lunaRequest(lunaTarget: String, params: JSONObject): Result {
        val lunaUri = "luna://$lunaTarget"
        val alert = commandSession().send("ssap://system.notifications/createAlert", JSONObject().apply {
            put("message", " ")
            put("buttons", JSONArray().put(JSONObject().put("label", "").put("onClick", lunaUri).put("params", params)))
            put("onclose", JSONObject().put("uri", lunaUri).put("params", params))
            put("onfail", JSONObject().put("uri", lunaUri).put("params", params))
        })
        val alertId = (alert as? CmdReply.Ok)?.payload?.optString("alertId")?.takeIf { it.isNotEmpty() }
            ?: return when (alert) {
                is CmdReply.NeedsPairing -> Result.NeedsPairing
                is CmdReply.Error -> Result.Error(alert.message)
                else -> Result.Error("Alert failed")
            }
        return execute("ssap://system.notifications/closeAlert", JSONObject().put("alertId", alertId))
    }

    fun pair(timeoutMs: Long = 30_000): Result {
        if (tvIp.isBlank()) return Result.Error("No TV IP")
        resetConnection()
        val s = commandSession()
        val st = s.awaitReady(timeoutMs)
        return when (st) {
            CmdState.READY -> Result.Success
            CmdState.NEEDS_PAIRING -> {
                val deadline = System.currentTimeMillis() + timeoutMs
                while (System.currentTimeMillis() < deadline && s.state == CmdState.NEEDS_PAIRING) {
                    Thread.sleep(250)
                }
                if (s.state == CmdState.READY) Result.Success else Result.NeedsPairing
            }
            else -> Result.Error("Could not connect")
        }
    }

    /** Requests connection info now and returns the TV's MAC addresses. */
    fun fetchMacsNow(): List<String> {
        if (tvIp.isBlank()) return emptyList()
        val ip = tvIp
        val macs = fetchMacsFromSession(commandSession(), ip)
        if (macs.isNotEmpty() && ip == tvIp) onMacs(ip, macs)
        return macs
    }

    private fun fetchMacsFromSession(session: CommandSession, ip: String): List<String> {
        val r = session.send("ssap://com.webos.service.connectionmanager/getinfo", JSONObject(), 5)
        val p = (r as? CmdReply.Ok)?.payload ?: return emptyList()
        val macs = listOf("wifiInfo", "wiredInfo").mapNotNull {
            p.optJSONObject(it)?.optString("macAddress")?.takeIf { m -> m.isNotEmpty() }
        }
        if (macs.isNotEmpty() && ip == tvIp) {
            val merged = (macList(tvMac) + macs).distinctBy { it.uppercase() }
            tvMac = merged.joinToString(", ")
        }
        return macs
    }

    fun probePresence(timeoutMs: Long = 2000): Presence {
        if (tvIp.isBlank()) return Presence.Unreachable
        val s = commandSession()
        return when (s.awaitReady(timeoutMs)) {
            CmdState.NEEDS_PAIRING -> Presence.NeedsPairing
            CmdState.READY -> {
                val r = s.send("ssap://com.webos.service.tvpower/power/getPowerState", JSONObject(), 2)
                val state = (r as? CmdReply.Ok)?.payload?.optString("state") ?: ""
                Presence.On(state.equals("Screen Off", ignoreCase = true))
            }
            else -> Presence.Unreachable
        }
    }

    fun watchPower(listener: (Presence) -> Unit): () -> Unit {
        val active = AtomicBoolean(true)
        var subId: String? = null
        Thread {
            val s = commandSession()
            if (s.awaitReady(4000) == CmdState.READY && active.get()) {
                subId = s.subscribe("ssap://com.webos.service.tvpower/power/getPowerState") { frame, _ ->
                    val state = frame.optJSONObject("payload")?.optString("state") ?: ""
                    if (state.isNotEmpty()) listener(Presence.On(state.equals("Screen Off", true)))
                }
            } else if (active.get()) {
                listener(if (s.state == CmdState.NEEDS_PAIRING) Presence.NeedsPairing else Presence.Unreachable)
            }
        }.start()
        return {
            active.set(false)
            subId?.let { sharedCmd?.unsubscribe(it) }
        }
    }

    fun pressKey(keyCode: String): Result {
        if (tvIp.isBlank()) return Result.Error("No TV IP")
        val ptr = pointerSession() ?: return Result.Error("No pointer")
        if (!ptr.waitReady()) {
            return if (commandSession().state == CmdState.NEEDS_PAIRING) Result.NeedsPairing else Result.Error("Unreachable")
        }
        return if (ptr.sendKey(keyCode)) Result.Success else Result.Error("Send failed")
    }

    fun pointerMove(dx: Int, dy: Int) { pointerSession()?.move(dx, dy) }
    fun pointerClick() { pointerSession()?.click() }
    fun pointerScroll(dx: Int, dy: Int) { pointerSession()?.scroll(dx, dy) }

    fun turnOff() = execute("ssap://system/turnOff")
    fun turnOffScreen() = execute("ssap://com.webos.service.tvpower/power/turnOffScreen")
    fun turnOnScreen() = execute("ssap://com.webos.service.tvpower/power/turnOnScreen")

    fun volumeUp() = pressKey("VOLUMEUP")
    fun volumeDown() = pressKey("VOLUMEDOWN")
    fun muteToggle() = pressKey("MUTE")
    fun channelUp() = pressKey("CHANNELUP")
    fun channelDown() = pressKey("CHANNELDOWN")

    fun getVolume(): VolumeState? {
        if (tvIp.isBlank()) return null
        val r = commandSession().send("ssap://audio/getVolume", JSONObject())
        val p = (r as? CmdReply.Ok)?.payload ?: return null
        return VolumeState.from(p)
    }

    fun setVolume(level: Int): Result {
        val state = getVolume()
        if (state?.adjustVolume != false) {
            val result = execute("ssap://audio/setVolume", JSONObject().put("volume", level))
            if (result !is Result.Error || state == null) return result
        }
        val actual = getVolume()?.volume ?: return Result.Error("Volume unavailable")
        val ip = tvIp
        val delta = level - actual
        if (abs(delta) > 40) return Result.Error("Use the volume buttons for this output")
        repeat(abs(delta)) {
            if (tvIp != ip) return Result.Error("Active TV changed")
            val result = if (delta > 0) volumeUp() else volumeDown()
            if (result != Result.Success) return result
            Thread.sleep(60)
        }
        return Result.Success
    }

    fun getBrightness(): Int? {
        if (tvIp.isBlank()) return null
        val r = commandSession().send(
            "ssap://settings/getSystemSettings",
            JSONObject().put("category", "picture").put("keys", JSONArray().put("backlight"))
        )
        return (r as? CmdReply.Ok)?.payload?.optJSONObject("settings")?.optString("backlight")?.toIntOrNull()?.takeIf { it in 0..100 }
    }

    fun setBrightness(level: Int) = lunaRequest(
        "com.webos.settingsservice/setSystemSettings",
        JSONObject().put("category", "picture")
            .put("settings", JSONObject().put("backlight", level.toString()))
    )

    fun getTvState(): TvState? {
        if (tvIp.isBlank()) return null
        var b: Int? = null
        var v: VolumeState? = null
        val t1 = Thread { b = getBrightness() }
        val t2 = Thread { v = getVolume() }
        t1.start(); t2.start()
        t1.join(4000); t2.join(4000)
        return if (b == null && v == null) null else TvState(b, v?.volume, v?.muted ?: false)
    }

    fun getExternalInputList(): List<InputSource> {
        val r = commandSession().send("ssap://tv/getExternalInputList", JSONObject())
        val arr = (r as? CmdReply.Ok)?.payload?.optJSONArray("devices") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            InputSource(o.optString("id"), o.optString("label").ifEmpty { o.optString("id") })
        }
    }

    fun setInput(inputId: String) = execute("ssap://tv/switchInput", JSONObject().put("inputId", inputId))

    fun listApps(): List<AppInfo> {
        val r = commandSession().send("ssap://com.webos.applicationManager/listLaunchPoints", JSONObject(), 10)
        val arr = (r as? CmdReply.Ok)?.payload?.optJSONArray("launchPoints") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id")
            val title = o.optString("title").ifEmpty { id }
            if (id.isNotEmpty()) AppInfo(id, title) else null
        }.sortedBy { it.title.lowercase() }
    }

    fun launchApp(appId: String) = execute("ssap://system.launcher/launch", JSONObject().put("id", appId))

    enum class Mode(val category: String, val key: String, val title: String) {
        PICTURE("picture", "pictureMode", "Picture mode"),
        SOUND("sound", "soundMode", "Sound mode")
    }

    fun modeChoices(mode: Mode): kotlin.Result<List<Pair<String, String>>> {
        val request = JSONObject().put("category", mode.category).put("key", mode.key)
        val reply = commandSession().send("ssap://settings/getSystemSettingValues", request)
        return when (reply) {
            is CmdReply.Ok -> kotlin.Result.success(selectableModes(reply.payload))
            CmdReply.NeedsPairing -> kotlin.Result.failure(IllegalStateException("Accept pairing on the TV."))
            is CmdReply.Error -> kotlin.Result.failure(IllegalStateException(reply.message))
        }
    }

    fun currentMode(mode: Mode): String? {
        val request = JSONObject().put("category", mode.category).put("keys", JSONArray().put(mode.key))
        val reply = commandSession().send("ssap://settings/getSystemSettings", request)
        return (reply as? CmdReply.Ok)?.payload?.optJSONObject("settings")?.opt(mode.key) as? String
    }

    fun applyMode(mode: Mode, value: String): Result = execute(
        "ssap://settings/setSystemSettings",
        JSONObject().put("category", mode.category).put("settings", JSONObject().put(mode.key, value))
    )

    fun openSettings(target: String): Result {
        val result = execute("ssap://system.launcher/launch", JSONObject().apply {
            put("id", "com.palm.app.settings")
            put("params", JSONObject().put("target", target))
        })
        return if (result is Result.Error && tvIp.isNotBlank()) pressKey("MENU") else result
    }

    fun insertText(text: String, replace: Boolean = false) = execute(
        "ssap://com.webos.service.ime/insertText",
        JSONObject().put("text", text).put("replace", replace),
        timeoutSecs = 3
    )

    fun deleteCharacters(count: Int) = execute(
        "ssap://com.webos.service.ime/deleteCharacters",
        JSONObject().put("count", count),
        timeoutSecs = 3
    )

    fun sendEnterKey() = execute("ssap://com.webos.service.ime/sendEnterKey", timeoutSecs = 3)

    fun watchForegroundApp(listener: (String?) -> Unit): () -> Unit {
        val active = AtomicBoolean(true)
        var subId: String? = null
        Thread {
            val s = commandSession()
            if (s.awaitReady(4000) == CmdState.READY && active.get()) {
                subId = s.subscribe("ssap://com.webos.applicationManager/getForegroundAppInfo") { frame, _ ->
                    val p = frame.optJSONObject("payload")
                    val appId = p?.optString("appId")?.takeIf { it.isNotEmpty() }
                    listener(appId)
                }
            }
        }.start()
        return {
            active.set(false)
            subId?.let { sharedCmd?.unsubscribe(it) }
        }
    }

    fun showToast(message: String) = execute(
        "ssap://system.notifications/createToast",
        JSONObject().put("message", message)
    )

    fun openUrl(url: String) = execute(
        "ssap://system.launcher/open",
        JSONObject().put("target", url)
    )

    fun watchVolume(listener: (VolumeState) -> Unit): () -> Unit {
        val active = AtomicBoolean(true)
        var subId: String? = null
        Thread {
            val s = commandSession()
            if (s.awaitReady(4000) == CmdState.READY && active.get()) {
                subId = s.subscribe("ssap://audio/getVolume") { frame, _ ->
                    val p = frame.optJSONObject("payload") ?: return@subscribe
                    VolumeState.from(p)?.let(listener)
                }
            }
        }.start()
        return {
            active.set(false)
            subId?.let { sharedCmd?.unsubscribe(it) }
        }
    }

    fun close() {
        resetConnection()
    }

    companion object {
        /** Union of the permissions used by the Android remote and caster clients. */
        val PERMISSIONS: List<String> = listOf(
            "APP_TO_APP", "CLOSE", "CONTROL_AUDIO", "CONTROL_DISPLAY",
            "CONTROL_INPUT_JOYSTICK", "CONTROL_INPUT_MEDIA_PLAYBACK",
            "CONTROL_INPUT_MEDIA_RECORDING", "CONTROL_INPUT_TEXT",
            "CONTROL_INPUT_TV", "CONTROL_MOUSE_AND_KEYBOARD",
            "CONTROL_POWER", "CONTROL_TV_SCREEN", "LAUNCH", "LAUNCH_WEBAPP",
            "READ_APP_STATUS", "READ_COUNTRY_INFO", "READ_CURRENT_CHANNEL",
            "READ_INPUT_DEVICE_LIST", "READ_INSTALLED_APPS", "READ_LGE_SDX",
            "READ_LGE_TV_INPUT_EVENTS", "READ_NETWORK_STATE", "READ_NOTIFICATIONS",
            "READ_POWER_STATE", "READ_RUNNING_APPS", "READ_SETTINGS",
            "READ_TV_CHANNEL_LIST", "READ_TV_CURRENT_TIME", "READ_UPDATE_INFO",
            "SEARCH", "TEST_OPEN", "TEST_PROTECTED",
            "WRITE_NOTIFICATION_TOAST", "WRITE_SETTINGS"
        )
    }
}
