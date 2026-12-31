@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.kilomote.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Input
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.TvOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kilomote.desktop.RemoteController
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class PadMode { DPAD, TOUCHPAD, NUMBERS }

private const val WIDE_MIN_WIDTH_DP = 760

@Composable
fun RemoteScreen(
    controller: RemoteController,
    onAddTv: () -> Unit,
    onSelectTv: () -> Unit,
    onSettings: () -> Unit,
    onEditFavourites: () -> Unit,
    onApps: () -> Unit,
    onInput: () -> Unit,
    onType: () -> Unit,
    onMessage: () -> Unit,
    onMore: () -> Unit
) {
    var padMode by remember {
        mutableStateOf(if (controller.config.touchpadDefault) PadMode.TOUCHPAD else PadMode.DPAD)
    }
    LaunchedEffect(controller.config.touchpadDefault) {
        padMode = if (controller.config.touchpadDefault) PadMode.TOUCHPAD else PadMode.DPAD
    }
    LaunchedEffect(controller.message) {
        val current = controller.message
        if (current != null) {
            delay(2800)
            controller.consumeMessage()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isWide = maxWidth >= WIDE_MIN_WIDTH_DP.dp
        AnimatedContent(
            targetState = isWide,
            transitionSpec = {
                (fadeIn(animationSpec = tween(260)) togetherWith fadeOut(animationSpec = tween(180)))
            },
            label = "layout"
        ) { wide ->
            if (wide) {
                WideRemoteLayout(
                    controller = controller,
                    padMode = padMode,
                    onPadMode = { padMode = it },
                    onAddTv = onAddTv,
                    onSelectTv = onSelectTv,
                    onSettings = onSettings,
                    onEditFavourites = onEditFavourites,
                    onApps = onApps,
                    onInput = onInput,
                    onType = onType,
                    onMessage = onMessage,
                    onMore = onMore
                )
            } else {
                CompactRemoteLayout(
                    controller = controller,
                    padMode = padMode,
                    onPadMode = { padMode = it },
                    onAddTv = onAddTv,
                    onSelectTv = onSelectTv,
                    onSettings = onSettings,
                    onEditFavourites = onEditFavourites,
                    onApps = onApps,
                    onInput = onInput,
                    onType = onType,
                    onMore = onMore
                )
            }
        }
    }
}

// ===================================================================== compact

@Composable
private fun CompactRemoteLayout(
    controller: RemoteController,
    padMode: PadMode,
    onPadMode: (PadMode) -> Unit,
    onAddTv: () -> Unit,
    onSelectTv: () -> Unit,
    onSettings: () -> Unit,
    onEditFavourites: () -> Unit,
    onApps: () -> Unit,
    onInput: () -> Unit,
    onType: () -> Unit,
    onMore: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            RemoteTopBar(
                tvName = controller.activeTv?.name ?: "No TV",
                status = controller.status,
                isConnected = controller.isConnected,
                hasTv = controller.hasTv,
                lightTheme = controller.config.lightTheme,
                showThemeToggle = false,
                onToggleTheme = { controller.setLightTheme(!controller.config.lightTheme) },
                onSelectTv = onSelectTv,
                onPower = controller::onPowerTap,
                onSettings = onSettings
            )
        },
        bottomBar = {
            NavigationBar(containerColor = colors.surfaceContainerLow) {
                NavItem(Icons.Rounded.Tv, "Remote", padMode == PadMode.DPAD) { onPadMode(PadMode.DPAD) }
                NavItem(Icons.Rounded.TouchApp, "Touchpad", padMode == PadMode.TOUCHPAD) { onPadMode(PadMode.TOUCHPAD) }
                NavItem(Icons.Rounded.Dialpad, "Numbers", padMode == PadMode.NUMBERS) { onPadMode(PadMode.NUMBERS) }
            }
        }
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!controller.hasTv) {
                    NoTvCard(onAddTv)
                } else if (!controller.isConnected) {
                    OfflineCard(status = controller.status, onReconnect = controller::refresh)
                }

                ControlCluster(
                    padMode = padMode,
                    volume = controller.volume,
                    muted = controller.muted,
                    onSendKey = controller::sendKey,
                    onMute = controller::toggleMute,
                    onPointerMove = controller::pointerMove,
                    onPointerClick = controller::pointerClick,
                    onPointerScroll = controller::pointerScroll,
                    onChannelUp = { controller.sendKey("CHANNELUP") },
                    onChannelDown = { controller.sendKey("CHANNELDOWN") }
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LabeledKey(Icons.AutoMirrored.Rounded.ArrowBack, "Back") { controller.sendKey("BACK") }
                    LabeledKey(Icons.Rounded.Home, "Home") { controller.sendKey("HOME") }
                    LabeledKey(Icons.Rounded.Menu, "Menu") { controller.sendKey("MENU") }
                    LabeledKey(Icons.AutoMirrored.Rounded.ExitToApp, "Exit") { controller.sendKey("EXIT") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LabeledKey(Icons.AutoMirrored.Rounded.Input, "Input", onInput)
                    LabeledKey(Icons.Rounded.Keyboard, "Type", onType)
                    LabeledKey(Icons.Rounded.Info, "Info") { controller.sendKey("INFO") }
                    LabeledKey(Icons.Rounded.MoreHoriz, "More", onMore)
                }

                MediaCard(controller::sendKey)

                Favourites(
                    shortcuts = controller.config.shortcuts,
                    onLaunchApp = controller::launchApp,
                    onEdit = onEditFavourites,
                    onApps = onApps
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }
    MessageOverlay(controller)
}

// ===================================================================== wide (full-screen)

@Composable
private fun WideRemoteLayout(
    controller: RemoteController,
    padMode: PadMode,
    onPadMode: (PadMode) -> Unit,
    onAddTv: () -> Unit,
    onSelectTv: () -> Unit,
    onSettings: () -> Unit,
    onEditFavourites: () -> Unit,
    onApps: () -> Unit,
    onInput: () -> Unit,
    onType: () -> Unit,
    onMessage: () -> Unit,
    onMore: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            RemoteTopBar(
                tvName = controller.activeTv?.name ?: "No TV",
                status = controller.status,
                isConnected = controller.isConnected,
                hasTv = controller.hasTv,
                lightTheme = controller.config.lightTheme,
                showThemeToggle = true,
                onToggleTheme = { controller.setLightTheme(!controller.config.lightTheme) },
                onSelectTv = onSelectTv,
                onPower = controller::onPowerTap,
                onSettings = onSettings
            )
        }
    ) { inner ->
        Row(
            Modifier.fillMaxSize().padding(inner).padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // ---- left rail: media, navigation, colour keys
            LeftRail(
                controller = controller,
                onInput = onInput,
                onType = onType,
                onMore = onMore
            )
            // ---- center: the control pad, bigger
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PadModeSelector(padMode, onPadMode)
                if (!controller.hasTv) {
                    NoTvCard(onAddTv)
                } else {
                    ControlCluster(
                        padMode = padMode,
                        volume = controller.volume,
                        muted = controller.muted,
                        onSendKey = controller::sendKey,
                        onMute = controller::toggleMute,
                        onPointerMove = controller::pointerMove,
                        onPointerClick = controller::pointerClick,
                        onPointerScroll = controller::pointerScroll,
                        onChannelUp = { controller.sendKey("CHANNELUP") },
                        onChannelDown = { controller.sendKey("CHANNELDOWN") },
                        scale = 1.3f
                    )
                    Row(Modifier.fillMaxWidth().widthIn(max = 560.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LabeledKey(Icons.AutoMirrored.Rounded.ArrowBack, "Back") { controller.sendKey("BACK") }
                        LabeledKey(Icons.Rounded.Home, "Home") { controller.sendKey("HOME") }
                        LabeledKey(Icons.Rounded.Menu, "Menu") { controller.sendKey("MENU") }
                        LabeledKey(Icons.AutoMirrored.Rounded.ExitToApp, "Exit") { controller.sendKey("EXIT") }
                    }
                    Row(Modifier.fillMaxWidth().widthIn(max = 560.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LabeledKey(Icons.AutoMirrored.Rounded.Input, "Input", onInput)
                        LabeledKey(Icons.Rounded.Keyboard, "Type", onType)
                        LabeledKey(Icons.Rounded.Info, "Info") { controller.sendKey("INFO") }
                        LabeledKey(Icons.Rounded.MoreHoriz, "More", onMore)
                    }
                }
            }
            // ---- right rail: TV quick controls + favourites
            RightRail(
                controller = controller,
                onAddTv = onAddTv,
                onMore = onMore,
                onEditFavourites = onEditFavourites,
                onApps = onApps,
                onMessage = onMessage
            )
        }
    }
    MessageOverlay(controller)
}

@Composable
private fun LeftRail(
    controller: RemoteController,
    onInput: () -> Unit,
    onType: () -> Unit,
    onMore: () -> Unit
) {
    Column(
        Modifier.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionTitle("Media")
        MediaCard(controller::sendKey)

        SectionTitle("Navigation")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledKey(Icons.AutoMirrored.Rounded.ArrowBack, "Back") { controller.sendKey("BACK") }
            LabeledKey(Icons.Rounded.Home, "Home") { controller.sendKey("HOME") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledKey(Icons.Rounded.Menu, "Menu") { controller.sendKey("MENU") }
            LabeledKey(Icons.AutoMirrored.Rounded.ExitToApp, "Exit") { controller.sendKey("EXIT") }
        }

        SectionTitle("Colour keys")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                "RED" to Color(0xFFE53935),
                "GREEN" to Color(0xFF43A047),
                "YELLOW" to Color(0xFFFDD835),
                "BLUE" to Color(0xFF1E88E5)
            ).forEach { (key, color) ->
                ColorKey(color, key.lowercase().replaceFirstChar(Char::uppercase), Modifier.weight(1f)) {
                    controller.sendKey(key)
                }
            }
        }

        SectionTitle("Quick")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledKey(Icons.AutoMirrored.Rounded.Input, "Input", onInput)
            LabeledKey(Icons.Rounded.Keyboard, "Type", onType)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledKey(Icons.Rounded.Info, "Info") { controller.sendKey("INFO") }
            LabeledKey(Icons.Rounded.MoreHoriz, "More", onMore)
        }
    }
}

@Composable
private fun RightRail(
    controller: RemoteController,
    onAddTv: () -> Unit,
    onMore: () -> Unit,
    onEditFavourites: () -> Unit,
    onApps: () -> Unit,
    onMessage: () -> Unit
) {
    Column(
        Modifier.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionTitle("TV controls")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledTile(Icons.Rounded.Image, "Picture", Modifier.weight(1f)) {
                controller.openTvSettings("picture", "Adjust the picture mode in the TV's settings")
            }
            LabeledTile(Icons.Rounded.GraphicEq, "Sound", Modifier.weight(1f)) {
                controller.openTvSettings("sound", "Adjust the sound mode in the TV's settings")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledTile(Icons.Rounded.Speaker, "Audio out", Modifier.weight(1f)) {
                controller.openTvSettings("sound", "Choose Sound Out in the TV's Sound settings")
            }
            LabeledTile(Icons.Rounded.TvOff, if (controller.isScreenOff) "Screen on" else "Screen off", Modifier.weight(1f)) {
                controller.toggleScreen()
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledTile(Icons.AutoMirrored.Rounded.Message, "Message", Modifier.weight(1f), onClick = onMessage)
            LabeledTile(Icons.Rounded.LiveTv, "Guide", Modifier.weight(1f)) {
                controller.sendKey("GUIDE")
            }
        }

        SectionTitle("Brightness")
        val brightness = controller.brightness
        var slider by remember(brightness) { mutableStateOf((brightness ?: 0).toFloat()) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircleKey(Icons.Rounded.Remove, "Brightness down", size = 44.dp) {
                if (brightness == null) controller.openTvSettings("picture", "Adjust brightness in the TV's Picture settings")
                else controller.setBrightnessLevel((brightness - 5).coerceIn(0, 100))
            }
            Slider(
                value = slider,
                onValueChange = { slider = it },
                onValueChangeFinished = { controller.setBrightnessLevel(slider.roundToInt()) },
                enabled = brightness != null,
                modifier = Modifier.weight(1f)
            )
            CircleKey(Icons.Rounded.Add, "Brightness up", size = 44.dp) {
                if (brightness == null) controller.openTvSettings("picture", "Adjust brightness in the TV's Picture settings")
                else controller.setBrightnessLevel((brightness + 5).coerceIn(0, 100))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Icon(Icons.Rounded.BrightnessMedium, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Text(brightness?.toString() ?: "Unavailable", style = MaterialTheme.typography.labelLarge)
        }

        SectionTitle("Favourites")
        if (!controller.hasTv) {
            Surface(
                onClick = onAddTv,
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Add a TV to set favourites",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            Favourites(
                shortcuts = controller.config.shortcuts,
                onLaunchApp = controller::launchApp,
                onEdit = onEditFavourites,
                onApps = onApps
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun PadModeSelector(padMode: PadMode, onSelect: (PadMode) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().widthIn(max = 560.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            PadMode.DPAD to "D-pad",
            PadMode.TOUCHPAD to "Touchpad",
            PadMode.NUMBERS to "Numbers"
        ).forEach { (mode, label) ->
            val selected = padMode == mode
            Surface(
                onClick = { onSelect(mode) },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    label,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) colors.onPrimaryContainer else colors.onSurface
                )
            }
        }
    }
}

// ===================================================================== shared

@Composable
private fun MessageOverlay(controller: RemoteController) {
    val colors = MaterialTheme.colorScheme
    controller.message?.let { text ->
        Box(Modifier.fillMaxSize().padding(bottom = 96.dp), contentAlignment = Alignment.BottomCenter) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.inverseSurface,
                contentColor = colors.inverseOnSurface,
                shadowElevation = 8.dp
            ) {
                Text(
                    text,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun RemoteTopBar(
    tvName: String,
    status: String,
    isConnected: Boolean,
    hasTv: Boolean,
    lightTheme: Boolean,
    showThemeToggle: Boolean,
    onToggleTheme: () -> Unit,
    onSelectTv: () -> Unit,
    onPower: () -> Unit,
    onSettings: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = onSelectTv,
            shape = RoundedCornerShape(28.dp),
            color = colors.surfaceContainerHigh,
            modifier = Modifier.weight(1f).widthIn(min = 96.dp).height(60.dp)
        ) {
            Row(
                Modifier.padding(start = 14.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(10.dp).clip(CircleShape)
                        .background(if (isConnected) BrandColors.online else if (hasTv) colors.error else colors.outline)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        tvName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        status, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(Icons.Rounded.ExpandMore, "Switch TV", tint = colors.onSurfaceVariant)
            }
        }
        CircleKey(
            Icons.Rounded.PowerSettingsNew,
            if (isConnected) "Turn TV off" else "Turn TV on",
            size = 48.dp,
            tint = if (isConnected) BrandColors.power else colors.onSurfaceVariant,
            onClick = onPower
        )
        if (showThemeToggle) {
            CircleKey(
                if (lightTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                if (lightTheme) "Switch to dark theme" else "Switch to light theme",
                size = 48.dp,
                onClick = onToggleTheme
            )
        }
        CircleKey(Icons.Rounded.Settings, "Settings", size = 48.dp, onClick = onSettings)
    }
}

@Composable
private fun RowScope.NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, null) },
        label = { Text(label, maxLines = 1) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = colors.primary,
            selectedTextColor = colors.primary,
            indicatorColor = colors.primaryContainer,
            unselectedIconColor = colors.onSurfaceVariant,
            unselectedTextColor = colors.onSurfaceVariant
        )
    )
}

@Composable
private fun OfflineCard(status: String, onReconnect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("TV not reachable", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(
                    status, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Button(onClick = onReconnect) {
                Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Reconnect")
            }
        }
    }
}

@Composable
private fun NoTvCard(onAddTv: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = colors.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Connect your LG TV", style = MaterialTheme.typography.titleMedium, color = colors.onPrimaryContainer)
            Text(
                "Pair once over your local network to use the remote. Your PC and TV must be on the same Wi-Fi/LAN.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer
            )
            Button(onClick = onAddTv) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Add TV")
            }
        }
    }
}
