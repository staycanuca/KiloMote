package com.kilomote.desktop.net

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolStateTest {

    @Test
    fun modePickerPreservesTvIdsAndFiltersUnavailableModes() {
        val reply = JSONObject("""{"values":{"arrayExt":[
            {"value":"custom_7","displayName":"Personalised Sound (Rich)"},
            {"value":"locked","active":false},{"value":"hidden","visible":false},
            {"value":"standard"},{"value":"standard"},{}
        ]}}""")
        assertEquals(listOf("custom_7" to "Personalised Sound (Rich)", "standard" to "standard"), selectableModes(reply))
        assertEquals(listOf("hdr" to "hdr"), selectableModes(JSONObject("""{"values":{"array":["hdr"]}}""")))
        assertTrue(selectableModes(null).isEmpty())
    }

    @Test
    fun ssapFrameHelpersHandleErrorsAndKeyboardFocus() {
        val errFrame = JSONObject("""{"type":"error","error":"401 insufficient permission","payload":{}}""")
        assertTrue(isPermissionError(frameErrorText(errFrame)!!))

        val focusFrame = JSONObject("""{"type":"response","payload":{"returnValue":true,"currentWidget":{"focus":true,"surroundingTextLength":4}}}""")
        assertEquals(KeyboardFocus.FIELD, keyboardFocusOf(focusFrame))
        assertEquals(4, keyboardTextLengthOf(focusFrame))
        assertFalse(responseFailed(focusFrame))
    }

    @Test
    fun volumeUsesReportedCapabilityForAnyOutput() {
        val reported = JSONObject("""{"volumeStatus":{"volume":0,"soundOutput":"new_device","adjustVolume":true}}""")
        assertEquals(WebOsClient.VolumeState(0, false, true), WebOsClient.VolumeState.from(reported))
        val fixed = JSONObject("""{"volume":35,"adjustVolume":false,"muted":true}""")
        assertEquals(WebOsClient.VolumeState(35, true, false), WebOsClient.VolumeState.from(fixed))
        assertNull(WebOsClient.VolumeState.from(JSONObject()))
    }

    @Test
    fun pointerQueueBoundsAndDrains() {
        val q = PointerQueue()
        repeat(PointerQueue.MAX_QUEUED) { assertTrue(q.enqueue(PointerQueue.Entry("f$it", PointerQueue.Kind.KEY))) }
        assertFalse(q.enqueue(PointerQueue.Entry("overflow", PointerQueue.Kind.KEY)))
        assertEquals(PointerQueue.MAX_QUEUED, q.drain().size)
        assertEquals(0, q.size)
    }

    @Test
    fun holdTrackerTracksSingleKey() {
        val h = HoldTracker()
        h.begin("UP")
        assertTrue(h.isHeld("UP"))
        assertFalse(h.isHeld("DOWN"))
        h.end("UP")
        assertFalse(h.isHeld("UP"))
    }

    @Test
    fun keyFailGateDropsStaleQueuedKeysAfterFailure() {
        val gate = KeyFailGate()
        val res1 = gate.run(100L, { !it }) { false }
        assertEquals(false, res1)
        val res2 = gate.run(50L, { !it }) { true }
        assertNull(res2)
    }
}
