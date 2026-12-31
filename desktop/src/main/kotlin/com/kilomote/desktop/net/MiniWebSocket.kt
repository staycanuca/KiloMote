package com.kilomote.desktop.net

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ThreadLocalRandom
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.SocketFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Zero-dependency RFC 6455 WebSocket client over raw Socket / SSLSocket.
 * Replaces OkHttp (~500 KB) with ~220 lines of pure JDK networking.
 */
class MiniWebSocket(
    private val url: String,
    private val socketFactory: SocketFactory = SocketFactory.getDefault(),
    private val connectTimeoutMs: Int = 3000,
    private val pingIntervalMs: Long = 0L,
    private val listener: Listener
) {
    interface Listener {
        fun onOpen(ws: MiniWebSocket)
        fun onMessage(ws: MiniWebSocket, text: String)
        fun onClosing(ws: MiniWebSocket, code: Int, reason: String) {}
        fun onClosed(ws: MiniWebSocket, code: Int, reason: String) {}
        fun onFailure(ws: MiniWebSocket, error: Throwable)
    }

    private val closed = AtomicBoolean(false)
    private val writeLock = Any()
    private val rng = SecureRandom()
    @Volatile private var socket: Socket? = null
    @Volatile private var out: OutputStream? = null
    @Volatile private var pingFuture: ScheduledFuture<*>? = null

    fun connectAsync() {
        Thread({ runConnection() }, "mini-ws").apply { isDaemon = true }.start()
    }

    private fun runConnection() {
        var opened = false
        try {
            val uri = URI(url)
            val isTls = uri.scheme.equals("wss", ignoreCase = true)
            val host = uri.host ?: throw IOException("Missing host in $url")
            val port = if (uri.port > 0) uri.port else if (isTls) 443 else 80
            val path = (uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/") +
                (uri.rawQuery?.let { "?$it" } ?: "")

            val raw = socketFactory.createSocket()
            raw.tcpNoDelay = true
            runCatching { raw.trafficClass = 0x10 } // IPTOS_LOWDELAY for Wi-Fi WMM
            raw.soTimeout = connectTimeoutMs
            raw.connect(InetSocketAddress(host, port), connectTimeoutMs)

            val sock: Socket = if (isTls) {
                val ssl = trustAllSslContext().socketFactory
                    .createSocket(raw, host, port, true) as SSLSocket
                ssl.soTimeout = connectTimeoutMs
                ssl.startHandshake()
                ssl
            } else raw

            socket = sock
            val input = BufferedInputStream(sock.getInputStream(), 8192)
            val output = sock.getOutputStream()
            out = output

            val keyBytes = ByteArray(16).also { rng.nextBytes(it) }
            val secKey = Base64.getEncoder().encodeToString(keyBytes)
            val req = buildString {
                append("GET ").append(path).append(" HTTP/1.1\r\n")
                append("Host: ").append(host).append(':').append(port).append("\r\n")
                append("Upgrade: websocket\r\n")
                append("Connection: Upgrade\r\n")
                append("Sec-WebSocket-Key: ").append(secKey).append("\r\n")
                append("Sec-WebSocket-Version: 13\r\n\r\n")
            }
            output.write(req.toByteArray(Charsets.ISO_8859_1))
            output.flush()

            val statusLine = readAsciiLine(input) ?: throw EOFException("Closed during handshake")
            if (!statusLine.contains(" 101 ")) {
                throw IOException("Unexpected WebSocket status: $statusLine")
            }
            var acceptHeader: String? = null
            while (true) {
                val line = readAsciiLine(input) ?: throw EOFException("EOF in headers")
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0 && line.substring(0, colon).trim().equals("Sec-WebSocket-Accept", true)) {
                    acceptHeader = line.substring(colon + 1).trim()
                }
            }
            val expectedAccept = computeAccept(secKey)
            if (acceptHeader != expectedAccept) {
                throw IOException("Invalid Sec-WebSocket-Accept: $acceptHeader")
            }

            // Connected: lift handshake timeout so idle subscriptions stay open
            sock.soTimeout = 0
            opened = true
            if (pingIntervalMs > 0L) {
                pingFuture = pinger.scheduleAtFixedRate(
                    { if (!closed.get()) sendFrame(0x9, ByteArray(0)) },
                    pingIntervalMs, pingIntervalMs, TimeUnit.MILLISECONDS
                )
            }
            listener.onOpen(this)
            readLoop(input)
        } catch (t: Throwable) {
            if (!closed.getAndSet(true)) {
                cleanupSocket()
                if (!opened) listener.onFailure(this, t)
                else listener.onFailure(this, t)
            }
        }
    }

    private fun readLoop(input: InputStream) {
        val frag = ByteArrayOutputStream()
        var fragOpcode = -1
        while (!closed.get()) {
            val b0 = input.read()
            if (b0 == -1) {
                if (!closed.getAndSet(true)) {
                    cleanupSocket()
                    listener.onClosed(this, 1006, "EOF")
                }
                return
            }
            val b1 = readByte(input)
            val fin = (b0 and 0x80) != 0
            val opcode = b0 and 0x0F
            val masked = (b1 and 0x80) != 0
            var len = (b1 and 0x7F).toLong()
            if (len == 126L) {
                len = ((readByte(input) shl 8) or readByte(input)).toLong()
            } else if (len == 127L) {
                len = 0L
                repeat(8) { len = (len shl 8) or readByte(input).toLong() }
            }
            if (len > 4 * 1024 * 1024) throw IOException("Frame too large: $len")
            val maskKey = if (masked) ByteArray(4).also { readFully(input, it) } else null
            val payload = ByteArray(len.toInt())
            if (payload.isNotEmpty()) readFully(input, payload)
            if (maskKey != null) {
                for (i in payload.indices) payload[i] = (payload[i].toInt() xor maskKey[i and 3].toInt()).toByte()
            }

            when (opcode) {
                0x8 -> { // Close
                    val code = if (payload.size >= 2) ((payload[0].toInt() and 0xFF) shl 8) or (payload[1].toInt() and 0xFF) else 1000
                    val reason = if (payload.size > 2) String(payload, 2, payload.size - 2, Charsets.UTF_8) else ""
                    if (!closed.getAndSet(true)) {
                        listener.onClosing(this, code, reason)
                        sendFrame(0x8, ByteArray(0))
                        cleanupSocket()
                        listener.onClosed(this, code, reason)
                    }
                    return
                }
                0x9 -> sendFrame(0xA, payload) // Ping -> Pong
                0xA -> {} // Pong
                0x1, 0x2, 0x0 -> {
                    val effectiveOp = if (opcode == 0x0) fragOpcode else opcode
                    if (opcode != 0x0) {
                        frag.reset()
                        fragOpcode = opcode
                    }
                    frag.write(payload)
                    if (fin && effectiveOp == 0x1) {
                        val text = frag.toString(Charsets.UTF_8.name())
                        frag.reset()
                        fragOpcode = -1
                        listener.onMessage(this, text)
                    } else if (fin) {
                        frag.reset()
                        fragOpcode = -1
                    }
                }
            }
        }
    }

    fun send(text: String): Boolean = sendFrame(0x1, text.toByteArray(Charsets.UTF_8))

    fun close(code: Int = 1000, reason: String = ""): Boolean {
        if (closed.getAndSet(true)) return false
        val reasonBytes = reason.toByteArray(Charsets.UTF_8)
        val body = ByteArray(2 + reasonBytes.size)
        body[0] = ((code shr 8) and 0xFF).toByte()
        body[1] = (code and 0xFF).toByte()
        System.arraycopy(reasonBytes, 0, body, 2, reasonBytes.size)
        try { writeFrame(0x8, body) } catch (_: Throwable) {}
        cleanupSocket()
        listener.onClosed(this, code, reason)
        return true
    }

    private fun sendFrame(opcode: Int, payload: ByteArray): Boolean {
        if (closed.get()) return false
        return try {
            writeFrame(opcode, payload)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun writeFrame(opcode: Int, payload: ByteArray) {
        val os = out ?: throw IOException("Not connected")
        val frame = encodeClientFrame(opcode, payload, ThreadLocalRandom.current())
        synchronized(writeLock) {
            os.write(frame)
            os.flush()
        }
    }

    private fun cleanupSocket() {
        pingFuture?.cancel(false)
        pingFuture = null
        try { socket?.close() } catch (_: Throwable) {}
        socket = null
        out = null
    }

    companion object {
        private const val WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        private val pinger = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "ws-ping").apply { isDaemon = true }
        }

        fun computeAccept(secKey: String): String {
            val sha1 = MessageDigest.getInstance("SHA-1")
                .digest((secKey + WS_GUID).toByteArray(Charsets.ISO_8859_1))
            return Base64.getEncoder().encodeToString(sha1)
        }

        fun encodeClientFrame(opcode: Int, payload: ByteArray, rng: java.util.Random = ThreadLocalRandom.current()): ByteArray {
            val len = payload.size
            val headerLen = when {
                len <= 125 -> 2
                len <= 65535 -> 4
                else -> 10
            }
            val out = ByteArray(headerLen + 4 + len)
            out[0] = (0x80 or (opcode and 0x0F)).toByte()
            when {
                len <= 125 -> out[1] = (0x80 or len).toByte()
                len <= 65535 -> {
                    out[1] = (0x80 or 126).toByte()
                    out[2] = ((len shr 8) and 0xFF).toByte()
                    out[3] = (len and 0xFF).toByte()
                }
                else -> {
                    out[1] = (0x80 or 127).toByte()
                    val l = len.toLong()
                    for (i in 0..7) out[2 + i] = ((l shr ((7 - i) * 8)) and 0xFF).toByte()
                }
            }
            val mask = ByteArray(4).also { rng.nextBytes(it) }
            System.arraycopy(mask, 0, out, headerLen, 4)
            for (i in payload.indices) {
                out[headerLen + 4 + i] = (payload[i].toInt() xor mask[i and 3].toInt()).toByte()
            }
            return out
        }

        private fun readByte(input: InputStream): Int {
            val b = input.read()
            if (b == -1) throw EOFException("Unexpected EOF")
            return b
        }

        private fun readFully(input: InputStream, buf: ByteArray) {
            var off = 0
            while (off < buf.size) {
                val n = input.read(buf, off, buf.size - off)
                if (n < 0) throw EOFException("Unexpected EOF")
                off += n
            }
        }

        private fun readAsciiLine(input: InputStream): String? {
            val sb = StringBuilder()
            while (true) {
                val c = input.read()
                if (c == -1) return if (sb.isEmpty()) null else sb.toString()
                if (c == '\n'.code) {
                    if (sb.isNotEmpty() && sb[sb.length - 1] == '\r') sb.setLength(sb.length - 1)
                    return sb.toString()
                }
                sb.append(c.toChar())
            }
        }

        private fun trustAllSslContext(): SSLContext {
            val tm = arrayOf<TrustManager>(object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
                override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            })
            return SSLContext.getInstance("TLS").apply { init(null, tm, SecureRandom()) }
        }
    }
}
