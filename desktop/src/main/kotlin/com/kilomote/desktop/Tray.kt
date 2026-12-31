package com.kilomote.desktop

import java.awt.Color
import java.awt.EventQueue
import java.awt.Graphics2D
import java.awt.Menu
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.Window
import java.awt.CheckboxMenuItem
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage
import javax.swing.JFrame

/**
 * System-tray integration for the Windows remote.
 *
 * When the tray is available, closing the window hides it to the tray instead of
 * quitting, so the remote stays one click away. The menu shows the active TV and its
 * status, quick power/mute/volume/channel actions, and a TV switcher when more than one
 * TV is saved. The icon turns green when connected and grey otherwise.
 *
 * The menu is plain AWT (it renders with the native Windows look); the icon, tooltip,
 * status line and the mute checkbox are what reflect live state. Call [refreshState]
 * whenever the controller's connection, TV or mute state changes.
 */
class TrayManager(private val controller: RemoteController) {

    private val tray = if (SystemTray.isSupported()) SystemTray.getSystemTray() else null

    val supported: Boolean get() = tray != null

    private var icon: TrayIcon? = null
    private var statusItem: MenuItem? = null
    private var muteItem: CheckboxMenuItem? = null
    private var powerItem: MenuItem? = null
    private var tvMenu: Menu? = null
    private val connectedItems = mutableListOf<MenuItem>()

    // Last rendered state, so refreshState only redraws the icon when something changed.
    private var lastConnected: Boolean? = null
    private var lastTvSignature: String? = null

    /** Window and exit are provided by the Compose side (attach after the window exists). */
    fun attach(window: Window, onExit: () -> Unit) {
        val sysTray = tray ?: return
        EventQueue.invokeLater {
            if (icon != null) return@invokeLater
            try {
                val status = MenuItem("No TV").apply { isEnabled = false }
                val power = MenuItem("Turn TV on").apply {
                    addActionListener { controller.onPowerTap() }
                }
                val mute = CheckboxMenuItem("Mute").apply {
                    addItemListener { controller.toggleMute() }
                }
                val switcher = Menu("Switch TV")
                val volUp = MenuItem("Volume Up").apply {
                    addActionListener { controller.sendKey("VOLUMEUP") }
                }
                val volDown = MenuItem("Volume Down").apply {
                    addActionListener { controller.sendKey("VOLUMEDOWN") }
                }
                val chUp = MenuItem("Channel Up").apply {
                    addActionListener { controller.sendKey("CHANNELUP") }
                }
                val chDown = MenuItem("Channel Down").apply {
                    addActionListener { controller.sendKey("CHANNELDOWN") }
                }

                val popup = PopupMenu().apply {
                    add(status)
                    addSeparator()
                    add(MenuItem("Show Remote").apply {
                        addActionListener { show(window) }
                    })
                    add(power)
                    addSeparator()
                    add(mute)
                    add(volUp)
                    add(volDown)
                    add(chUp)
                    add(chDown)
                    add(switcher)
                    addSeparator()
                    add(MenuItem("Exit").apply { addActionListener { onExit() } })
                }

                connectedItems.clear()
                connectedItems.addAll(listOf(volUp, volDown, chUp, chDown))

                val trayIcon = TrayIcon(remoteTrayImage(false), trayTooltip(), popup)
                trayIcon.isImageAutoSize = true
                trayIcon.addMouseListener(object : MouseAdapter() {
                    override fun mouseClicked(e: MouseEvent) {
                        if (e.clickCount >= 2) show(window)
                    }
                })
                sysTray.add(trayIcon)
                icon = trayIcon
                statusItem = status
                muteItem = mute
                powerItem = power
                tvMenu = switcher
                refreshState()
            } catch (_: Throwable) {
                icon = null
            }
        }
    }

    /**
     * Updates the tray icon, tooltip, status line, power label, mute checkbox and the
     * TV-switcher submenu from the controller's current state. Safe to call often.
     */
    fun refreshState() {
        val trayIcon = icon ?: return
        EventQueue.invokeLater {
            val connected = controller.isConnected
            val tvs = controller.config.tvs
            val activeId = controller.config.activeId

            statusItem?.label = controller.activeTv?.let { "${it.name} · ${controller.status}" } ?: "No TV"
            powerItem?.label = if (connected) "Turn TV off" else "Turn TV on"
            powerItem?.isEnabled = controller.hasTv
            muteItem?.state = controller.muted
            muteItem?.isEnabled = connected
            connectedItems.forEach { it.isEnabled = connected }
            trayIcon.toolTip = trayTooltip()

            if (connected != lastConnected) {
                runCatching { trayIcon.image = remoteTrayImage(connected) }
                lastConnected = connected
            }

            // Rebuild the switcher when the set of TVs, the active TV, or any name changes.
            val signature = activeId + "|" + tvs.joinToString("|") { "${it.id}:${it.name}" }
            if (signature != lastTvSignature) {
                rebuildTvMenu(tvs, activeId)
                lastTvSignature = signature
            }
        }
    }

    private fun rebuildTvMenu(tvs: List<TvDevice>, activeId: String?) {
        val menu = tvMenu ?: return
        menu.removeAll()
        if (tvs.size <= 1) {
            menu.isEnabled = false
            return
        }
        menu.isEnabled = true
        tvs.forEach { tv ->
            val mark = if (tv.id == activeId) "● " else "   "
            menu.add(MenuItem("$mark${tv.name}").apply {
                addActionListener { controller.selectTv(tv.id) }
            })
        }
    }

    private fun trayTooltip(): String {
        val tv = controller.activeTv ?: return "KiloMote – no TV selected"
        return "KiloMote – ${tv.name} · ${controller.status}"
    }

    fun detach() {
        val sysTray = tray ?: return
        EventQueue.invokeLater {
            runCatching { icon?.let(sysTray::remove) }
            icon = null
        }
    }

    private fun show(window: Window) {
        EventQueue.invokeLater {
            runCatching {
                window.isVisible = true
                if (window is JFrame) window.extendedState = JFrame.NORMAL
                window.toFront()
                window.requestFocus()
            }
        }
    }

    /** Draws a small remote glyph so the tray needs no image asset. Screen glows green when connected. */
    private fun remoteTrayImage(connected: Boolean): BufferedImage {
        val s = 32
        val img = BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics() as Graphics2D
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        // rounded remote body
        g.color = Color(0xFF1F293D.toInt())
        g.fillRoundRect(6, 1, 20, 30, 8, 8)
        // thin border for contrast on light taskbars
        g.color = Color(0x55FFFFFF, true)
        g.drawRoundRect(6, 1, 20, 30, 8, 8)
        // "TV" screen — green when connected, grey when not
        g.color = if (connected) Color(0xFF22C55E.toInt()) else Color(0xFF64748B.toInt())
        g.fillRoundRect(10, 4, 12, 7, 3, 3)
        // D-pad ring
        g.color = Color(0xFF94A3B8.toInt())
        g.fillOval(10, 14, 12, 12)
        // OK centre
        g.color = Color(0xFFA8C7FA.toInt())
        g.fillOval(14, 18, 4, 4)
        g.dispose()
        return img
    }
}
