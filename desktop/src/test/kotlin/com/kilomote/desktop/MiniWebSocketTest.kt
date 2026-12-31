package com.kilomote.desktop.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniWebSocketTest {

    @Test
    fun rfc6455AcceptKeyMatchesSpecVector() {
        // RFC 6455 Section 1.3 example key
        val accept = MiniWebSocket.computeAccept("dGhlIHNhbXBsZSBub25jZQ==")
        assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", accept)
    }

    @Test
    fun encodeClientTextFrameSetsFinOpcodeMaskAndPayload() {
        val payload = "Hello".toByteArray(Charsets.UTF_8)
        val frame = MiniWebSocket.encodeClientFrame(0x1, payload)
        assertEquals(0x81.toByte(), frame[0])
        assertEquals((0x80 or 5).toByte(), frame[1])
        assertEquals(2 + 4 + 5, frame.size)
        val mask = frame.copyOfRange(2, 6)
        val decoded = ByteArray(5) { i -> (frame[6 + i].toInt() xor mask[i and 3].toInt()).toByte() }
        assertEquals("Hello", String(decoded, Charsets.UTF_8))
    }

    @Test
    fun encodeMediumFrameUses16BitExtendedLength() {
        val payload = ByteArray(300) { 0x41 }
        val frame = MiniWebSocket.encodeClientFrame(0x1, payload)
        assertEquals((0x80 or 126).toByte(), frame[1])
        val len = ((frame[2].toInt() and 0xFF) shl 8) or (frame[3].toInt() and 0xFF)
        assertEquals(300, len)
        assertTrue(frame.size == 4 + 4 + 300)
    }
}
