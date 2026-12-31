package com.kilomote.desktop

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyboardShortcutsTest {

    private fun key(k: PcKey) = (shortcutFor(k) as ShortcutAction.Key).webOsKey

    @Test fun directionKeysMapToDpad() {
        assertEquals("UP", key(PcKey.UP))
        assertEquals("DOWN", key(PcKey.DOWN))
        assertEquals("LEFT", key(PcKey.LEFT))
        assertEquals("RIGHT", key(PcKey.RIGHT))
        assertEquals("ENTER", key(PcKey.ENTER))
    }

    @Test fun navigationKeysMap() {
        assertEquals("BACK", key(PcKey.BACK))
        assertEquals("EXIT", key(PcKey.ESCAPE))
        assertEquals("HOME", key(PcKey.HOME))
    }

    @Test fun volumeAndChannelMap() {
        assertEquals("VOLUMEUP", key(PcKey.VOLUME_UP))
        assertEquals("VOLUMEDOWN", key(PcKey.VOLUME_DOWN))
        assertEquals("CHANNELUP", key(PcKey.CHANNEL_UP))
        assertEquals("CHANNELDOWN", key(PcKey.CHANNEL_DOWN))
    }

    @Test fun muteIsAToggleNotAKeyPress() {
        assertEquals(ShortcutAction.ToggleMute, shortcutFor(PcKey.MUTE))
    }

    @Test fun digitsMapToTheirNumberKeys() {
        assertEquals("0", key(PcKey.DIGIT_0))
        assertEquals("5", key(PcKey.DIGIT_5))
        assertEquals("9", key(PcKey.DIGIT_9))
    }

    @Test fun mediaKeysMap() {
        assertEquals("PLAY", key(PcKey.PLAY))
        assertEquals("PAUSE", key(PcKey.PAUSE))
        assertEquals("STOP", key(PcKey.STOP))
        assertEquals("REWIND", key(PcKey.REWIND))
        assertEquals("FASTFORWARD", key(PcKey.FAST_FORWARD))
    }

    @Test fun everyPcKeyIsBound() {
        PcKey.entries.forEach { assertEquals("unbound: $it", true, shortcutFor(it) != null) }
    }

    @Test fun muteIsNotRepeatableButDirectionalAndVolumeAre() {
        // Mute is a toggle: OS key auto-repeat must not flip it on and off.
        assertEquals(false, isRepeatable(PcKey.MUTE))
        // Holding these should keep firing, like a held remote button.
        assertEquals(true, isRepeatable(PcKey.UP))
        assertEquals(true, isRepeatable(PcKey.DOWN))
        assertEquals(true, isRepeatable(PcKey.VOLUME_UP))
        assertEquals(true, isRepeatable(PcKey.CHANNEL_UP))
        assertEquals(true, isRepeatable(PcKey.DIGIT_5))
    }
}
