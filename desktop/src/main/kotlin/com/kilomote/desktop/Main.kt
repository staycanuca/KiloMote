package com.kilomote.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import org.jetbrains.skia.Image as SkiaImage
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.util.concurrent.atomic.AtomicReference

fun main() = application {
    val controller = remember { RemoteController() }
    val tray = remember { TrayManager(controller) }
    val router = remember { KeyboardRouter(controller) }
    val appIcon = remember {
        val bytes = {}.javaClass.getResourceAsStream("/kilomote.png")?.readBytes()
        bytes?.let { BitmapPainter(SkiaImage.makeFromEncoded(it).toComposeImageBitmap()) }
    }
    val windowRef = remember { AtomicReference<ComposeWindow?>(null) }
    val windowState = rememberWindowState(width = 330.dp, height = 740.dp)

    Window(
        onCloseRequest = {
            val w = windowRef.get()
            if (w != null && tray.supported) w.isVisible = false else exitApplication()
        },
        title = "KiloMote – LG webOS Remote",
        state = windowState,
        icon = appIcon,
        alwaysOnTop = controller.config.alwaysOnTop,
        onKeyEvent = { event -> router.onEvent(event) }
    ) {
        SideEffect { windowRef.set(window) }
        LaunchedEffect(Unit) {
            window.minimumSize = Dimension(300, 560)
            delay(150)
            dockToRightEdge(window)
        }
        DisposableEffect(tray) {
            tray.attach(window, onExit = ::exitApplication)
            onDispose { tray.detach() }
        }
        LaunchedEffect(tray) {
            snapshotFlow {
                listOf(
                    controller.isConnected,
                    controller.muted,
                    controller.status,
                    controller.config.activeId,
                    controller.config.tvs.map { it.id to it.name }
                )
            }.collect { tray.refreshState() }
        }
        DisposableEffect(Unit) {
            controller.refresh()
            onDispose { controller.close() }
        }
        App(controller)
    }
}

/**
 * Routes window key presses to the controller. Tracks which keys are currently held so a
 * non-repeatable action (mute) fires once per physical press, while repeatable keys
 * (arrows, volume, channel) keep firing on OS auto-repeat.
 */
private class KeyboardRouter(private val controller: RemoteController) {
    private val held = HashSet<PcKey>()

    fun onEvent(event: KeyEvent): Boolean {
        val pcKey = toPcKey(event.key) ?: return false
        return when (event.type) {
            KeyEventType.KeyUp -> {
                held.remove(pcKey)
                false
            }
            KeyEventType.KeyDown -> {
                val repeat = !held.add(pcKey)
                if (repeat && !isRepeatable(pcKey)) return true
                controller.handleShortcut(pcKey)
            }
            else -> false
        }
    }
}

/** Maps a Compose key to the neutral [PcKey], or null when it is not a remote shortcut. */
private fun toPcKey(key: Key): PcKey? = when (key) {
    Key.DirectionUp -> PcKey.UP
    Key.DirectionDown -> PcKey.DOWN
    Key.DirectionLeft -> PcKey.LEFT
    Key.DirectionRight -> PcKey.RIGHT
    Key.Enter, Key.NumPadEnter -> PcKey.ENTER
    Key.Backspace -> PcKey.BACK
    Key.Escape -> PcKey.ESCAPE
    Key.MoveHome -> PcKey.HOME
    Key.Plus, Key.Equals, Key.NumPadAdd -> PcKey.VOLUME_UP
    Key.Minus, Key.NumPadSubtract -> PcKey.VOLUME_DOWN
    Key.M -> PcKey.MUTE
    Key.PageUp -> PcKey.CHANNEL_UP
    Key.PageDown -> PcKey.CHANNEL_DOWN
    Key.MediaPlay -> PcKey.PLAY
    Key.MediaPause, Key.MediaPlayPause -> PcKey.PAUSE
    Key.MediaStop -> PcKey.STOP
    Key.MediaRewind -> PcKey.REWIND
    Key.MediaFastForward -> PcKey.FAST_FORWARD
    Key.Zero, Key.NumPad0 -> PcKey.DIGIT_0
    Key.One, Key.NumPad1 -> PcKey.DIGIT_1
    Key.Two, Key.NumPad2 -> PcKey.DIGIT_2
    Key.Three, Key.NumPad3 -> PcKey.DIGIT_3
    Key.Four, Key.NumPad4 -> PcKey.DIGIT_4
    Key.Five, Key.NumPad5 -> PcKey.DIGIT_5
    Key.Six, Key.NumPad6 -> PcKey.DIGIT_6
    Key.Seven, Key.NumPad7 -> PcKey.DIGIT_7
    Key.Eight, Key.NumPad8 -> PcKey.DIGIT_8
    Key.Nine, Key.NumPad9 -> PcKey.DIGIT_9
    else -> null
}

/** Places the window at the right edge of the primary screen's work area, vertically centred. */
private fun dockToRightEdge(window: ComposeWindow) {
    runCatching {
        val ge = GraphicsEnvironment.getLocalGraphicsEnvironment()
        val gd = ge.defaultScreenDevice.defaultConfiguration
        val bounds = gd.bounds
        val insets = Toolkit.getDefaultToolkit().getScreenInsets(gd)
        val areaX = bounds.x + insets.left
        val areaY = bounds.y + insets.top
        val areaW = bounds.width - insets.left - insets.right
        val areaH = bounds.height - insets.top - insets.bottom
        val margin = 8

        var winW = window.width
        var winH = window.height
        // Fit inside the work area so the whole remote stays visible on small/DPI-scaled screens.
        if (winW > areaW) winW = areaW
        if (winH > areaH) winH = areaH
        if (winW != window.width || winH != window.height) window.setSize(winW, winH)

        val x = areaX + areaW - winW - margin
        val y = (areaY + (areaH - winH) / 2).coerceAtLeast(areaY)
        window.setLocation(x, y)
    }
}
