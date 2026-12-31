package com.kilomote.desktop

/**
 * PC-keyboard shortcuts for the remote, kept free of Compose types so the mapping
 * can be unit-tested. [Main] translates a Compose key press into a [PcKey] and
 * [RemoteController.handleShortcut] turns that into a remote action.
 */
enum class PcKey {
    UP, DOWN, LEFT, RIGHT, ENTER, BACK, ESCAPE, HOME,
    VOLUME_UP, VOLUME_DOWN, MUTE,
    CHANNEL_UP, CHANNEL_DOWN,
    PLAY, PAUSE, STOP, REWIND, FAST_FORWARD,
    DIGIT_0, DIGIT_1, DIGIT_2, DIGIT_3, DIGIT_4,
    DIGIT_5, DIGIT_6, DIGIT_7, DIGIT_8, DIGIT_9
}

/**
 * A remote action produced by a [PcKey]. Either a webOS key to press, a mute toggle,
 * or nothing. Pure data so it can be asserted in tests.
 */
sealed interface ShortcutAction {
    data class Key(val webOsKey: String) : ShortcutAction
    data object ToggleMute : ShortcutAction
}

/** Maps a PC key to a remote action, or null when the key is not bound. */
fun shortcutFor(key: PcKey): ShortcutAction? = when (key) {
    PcKey.UP -> ShortcutAction.Key("UP")
    PcKey.DOWN -> ShortcutAction.Key("DOWN")
    PcKey.LEFT -> ShortcutAction.Key("LEFT")
    PcKey.RIGHT -> ShortcutAction.Key("RIGHT")
    PcKey.ENTER -> ShortcutAction.Key("ENTER")
    PcKey.BACK -> ShortcutAction.Key("BACK")
    PcKey.ESCAPE -> ShortcutAction.Key("EXIT")
    PcKey.HOME -> ShortcutAction.Key("HOME")
    PcKey.VOLUME_UP -> ShortcutAction.Key("VOLUMEUP")
    PcKey.VOLUME_DOWN -> ShortcutAction.Key("VOLUMEDOWN")
    PcKey.MUTE -> ShortcutAction.ToggleMute
    PcKey.CHANNEL_UP -> ShortcutAction.Key("CHANNELUP")
    PcKey.CHANNEL_DOWN -> ShortcutAction.Key("CHANNELDOWN")
    PcKey.PLAY -> ShortcutAction.Key("PLAY")
    PcKey.PAUSE -> ShortcutAction.Key("PAUSE")
    PcKey.STOP -> ShortcutAction.Key("STOP")
    PcKey.REWIND -> ShortcutAction.Key("REWIND")
    PcKey.FAST_FORWARD -> ShortcutAction.Key("FASTFORWARD")
    PcKey.DIGIT_0 -> ShortcutAction.Key("0")
    PcKey.DIGIT_1 -> ShortcutAction.Key("1")
    PcKey.DIGIT_2 -> ShortcutAction.Key("2")
    PcKey.DIGIT_3 -> ShortcutAction.Key("3")
    PcKey.DIGIT_4 -> ShortcutAction.Key("4")
    PcKey.DIGIT_5 -> ShortcutAction.Key("5")
    PcKey.DIGIT_6 -> ShortcutAction.Key("6")
    PcKey.DIGIT_7 -> ShortcutAction.Key("7")
    PcKey.DIGIT_8 -> ShortcutAction.Key("8")
    PcKey.DIGIT_9 -> ShortcutAction.Key("9")
}

/**
 * Whether holding this key should fire repeatedly. Directional and volume/channel keys
 * repeat (like holding a remote button); a toggle such as mute must fire once per press,
 * otherwise OS key auto-repeat flips it on and off unpredictably.
 */
fun isRepeatable(key: PcKey): Boolean = shortcutFor(key) !is ShortcutAction.ToggleMute
