package com.kilomote.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kilomote.tv.R
import com.kilomote.tv.data.AppShortcuts
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun RemoteScreen(
    palette: Palette,
    tvName: String,
    status: String,
    isConnected: Boolean,
    isScreenOff: Boolean,
    volume: Int?,
    brightness: Int?,
    useChannelBar: Boolean,
    startWithTouchpad: Boolean,
    shortcuts: List<AppShortcuts.Shortcut>,
    onPower: () -> Unit,
    onSelectTv: () -> Unit,
    onSettings: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onSendKey: (String) -> Unit,
    onPointerMove: (Int, Int) -> Unit,
    onPointerClick: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onBrightnessUnavailable: () -> Unit,
    onChannelUp: () -> Unit,
    onChannelDown: () -> Unit,
    onInput: () -> Unit,
    onScreen: () -> Unit,
    onPicture: () -> Unit,
    onSound: () -> Unit,
    onAudio: () -> Unit,
    onMessage: () -> Unit,
    onType: () -> Unit
) {
    var padMode by remember { mutableIntStateOf(if (startWithTouchpad) 1 else 0) }
    var numpadOpen by remember { mutableIntStateOf(0) }
    var bottomMode by remember { mutableIntStateOf(0) }

    MaterialTheme(
        colorScheme = if (palette.isDark) {
            androidx.compose.material3.darkColorScheme(
                primary = Color(palette.accent),
                onPrimary = Color(palette.onAccent),
                background = Color(palette.bg),
                surface = Color(palette.surface),
                surfaceVariant = Color(palette.surfaceHigh),
                onSurface = Color(palette.ink),
                onSurfaceVariant = Color(palette.inkMuted),
                outline = Color(palette.border),
                error = Color(palette.danger)
            )
        } else {
            androidx.compose.material3.lightColorScheme(
                primary = Color(palette.accent),
                onPrimary = Color(palette.onAccent),
                background = Color(palette.bg),
                surface = Color(palette.surface),
                surfaceVariant = Color(palette.surfaceHigh),
                onSurface = Color(palette.ink),
                onSurfaceVariant = Color(palette.inkMuted),
                outline = Color(palette.border),
                error = Color(palette.danger)
            )
        }
    ) {
        val colors = MaterialTheme.colorScheme
        Surface(modifier = Modifier.fillMaxSize(), color = colors.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Header(
                    tvName = tvName,
                    status = status,
                    isConnected = isConnected,
                    onPower = onPower,
                    onSelectTv = onSelectTv,
                    onSettings = onSettings
                )

                if (shortcuts.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        shortcuts.forEach { shortcut ->
                            FilledTonalButton(
                                onClick = { onLaunchApp(shortcut.id) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(shortcut.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 260.dp, max = 330.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VerticalLevelControl(
                        "VOL",
                        volume,
                        MaterialTheme.colorScheme.primary,
                        onStep = { direction -> onSendKey(if (direction > 0) "VOLUMEUP" else "VOLUMEDOWN") },
                        onCommit = onVolumeChange
                    )
                    BoxWithConstraints(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        val side = minOf(maxWidth, maxHeight)
                        when {
                            numpadOpen == 1 -> NumberPad(
                                modifier = Modifier.size(side),
                                onSendKey = onSendKey
                            )
                            padMode == 1 -> Touchpad(
                                modifier = Modifier.size(side),
                                onPointerMove = onPointerMove,
                                onPointerClick = onPointerClick
                            )
                            else -> DirectionPad(
                                modifier = Modifier.size(side),
                                onSendKey = onSendKey
                            )
                        }
                    }
                    if (useChannelBar) {
                        ChannelControl(onChannelUp, onChannelDown)
                    } else {
                        VerticalLevelControl(
                            tag = "BRT",
                            value = brightness,
                            accent = Color(0xFFE8A33D),
                            onStep = { direction ->
                                if (brightness == null) onBrightnessUnavailable()
                                else onBrightnessChange((brightness + direction * 5).coerceIn(0, 100))
                            },
                            onCommit = {
                                if (brightness == null) onBrightnessUnavailable()
                                else onBrightnessChange(it)
                            }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ActionTile(R.drawable.ic_menu, "TV settings", Modifier.weight(1f)) {
                        onSendKey("MENU")
                    }
                    ActionTile(R.drawable.ic_screen_off, if (isScreenOff) "Screen on" else "Screen off", Modifier.weight(1f), onClick = onScreen)
                    ActionTile(R.drawable.ic_input, "Input", Modifier.weight(1f), onClick = onInput)
                    ActionTile(R.drawable.ic_mute, "Mute", Modifier.weight(1f)) { onSendKey("MUTE") }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ActionTile(R.drawable.ic_back, "Back", Modifier.weight(1f)) { onSendKey("BACK") }
                    ActionTile(R.drawable.ic_home, "Home", Modifier.weight(1f)) { onSendKey("HOME") }
                    ActionTile(
                        R.drawable.ic_touchpad,
                        if (padMode == 1 && numpadOpen == 0) "D-Pad" else "Pad",
                        Modifier.weight(1f),
                        selected = padMode == 1 && numpadOpen == 0
                    ) {
                        padMode = 1 - padMode
                        numpadOpen = 0
                    }
                    ActionTile(R.drawable.ic_keyboard, "Type", Modifier.weight(1f), onClick = onType)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ModeTab("123", numpadOpen == 1, Modifier.weight(1f)) {
                        numpadOpen = 1 - numpadOpen
                    }
                    ModeTab("Tools", bottomMode == 0, Modifier.weight(1f)) { bottomMode = 0 }
                    ModeTab("Media", bottomMode == 1, Modifier.weight(1f)) { bottomMode = 1 }
                    ModeTab("Colors", bottomMode == 2, Modifier.weight(1f)) { bottomMode = 2 }
                }

                when {
                    bottomMode == 0 -> Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ActionTile(R.drawable.ic_picture, "Picture", Modifier.weight(1f), onClick = onPicture)
                        ActionTile(R.drawable.ic_sound, "Sound", Modifier.weight(1f), onClick = onSound)
                        ActionTile(R.drawable.ic_sound, "Audio", Modifier.weight(1f), onClick = onAudio)
                        ActionTile(R.drawable.ic_menu, "Msg TV", Modifier.weight(1f), onClick = onMessage)
                    }
                    bottomMode == 1 -> Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ColorAction("⏮", Color(palette.surfaceHigh), Color(palette.ink), Modifier.weight(1f), "Rewind") { onSendKey("REWIND") }
                        ColorAction("▶", Color(palette.accent), Color(palette.onAccent), Modifier.weight(1f), "Play") { onSendKey("PLAY") }
                        ColorAction("⏸", Color(palette.surfaceHigh), Color(palette.ink), Modifier.weight(1f), "Pause") { onSendKey("PAUSE") }
                        ColorAction("⏭", Color(palette.surfaceHigh), Color(palette.ink), Modifier.weight(1f), "Fast forward") { onSendKey("FASTFORWARD") }
                    }
                    else -> Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(
                            Triple("●", Color(0xFFD32F2F), "RED"),
                            Triple("●", Color(0xFF206B45), "GREEN"),
                            Triple("●", Color(0xFFFBC02D), "YELLOW"),
                            Triple("●", Color(0xFF1976D2), "BLUE")
                        ).forEach { (label, color, key) ->
                            ColorAction(
                                label,
                                color,
                                if (key == "YELLOW") Color.Black else Color.White,
                                Modifier.weight(1f),
                                key.lowercase().replaceFirstChar(Char::uppercase)
                            ) { onSendKey(key) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun Header(
    tvName: String,
    status: String,
    isConnected: Boolean,
    onPower: () -> Unit,
    onSelectTv: () -> Unit,
    onSettings: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPower()
            },
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color(0xFFB42831))
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_power),
                contentDescription = "Power",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectTv()
                }
                .padding(vertical = 6.dp)
        ) {
            Text(
                "$tvName  ▾",
                color = colors.onSurface,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isConnected) Color(0xFF35B67A) else colors.error)
                )
                Text(status, color = colors.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
            }
        }
        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSettings()
            },
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(colors.surface)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_settings),
                contentDescription = "Settings",
                tint = colors.onSurface,
                modifier = Modifier.size(23.dp)
            )
        }
    }
}

@Composable
private fun DirectionPad(modifier: Modifier, onSendKey: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    Box(modifier = modifier) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            color = colors.surfaceVariant,
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.outline)
        ) {}
        DirectionButton("UP", 90f, Modifier.align(Alignment.TopCenter), onSendKey)
        DirectionButton("RIGHT", 180f, Modifier.align(Alignment.CenterEnd), onSendKey)
        DirectionButton("DOWN", 270f, Modifier.align(Alignment.BottomCenter), onSendKey)
        DirectionButton("LEFT", 0f, Modifier.align(Alignment.CenterStart), onSendKey)
        Surface(
            modifier = Modifier
                .size(82.dp)
                .align(Alignment.Center),
            shape = CircleShape,
            color = colors.surface
        ) {}
        Surface(
            modifier = Modifier
                .size(66.dp)
                .align(Alignment.Center)
                .clip(CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSendKey("ENTER")
                },
            shape = CircleShape,
            color = colors.primary
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("OK", color = colors.onPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DirectionButton(key: String, rotation: Float, modifier: Modifier, onSendKey: (String) -> Unit) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .size(56.dp)
            .semantics {
                role = Role.Button
                contentDescription = key.lowercase().replaceFirstChar(Char::uppercase)
            }
            .pointerInput(key) {
                awaitEachGesture {
                    awaitFirstDown()
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSendKey(key)
                    val repeat = scope.launch {
                        kotlinx.coroutines.delay(380)
                        while (isActive) {
                            onSendKey(key)
                            kotlinx.coroutines.delay(90)
                        }
                    }
                    try {
                        var pressed = true
                        while (pressed) {
                            val event = awaitPointerEvent()
                            pressed = event.changes.any { it.pressed }
                        }
                    } finally {
                        repeat.cancel()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_back),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp).rotate(rotation)
        )
    }
}

@Composable
private fun Touchpad(modifier: Modifier, onPointerMove: (Int, Int) -> Unit, onPointerClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = modifier
            .clip(CircleShape)
            .border(1.dp, colors.primary.copy(alpha = 0.6f), CircleShape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPointerClick()
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {},
                    onDragCancel = {},
                    onDrag = { change, delta ->
                        change.consume()
                        val dx = delta.x.toInt()
                        val dy = delta.y.toInt()
                        if (dx != 0 || dy != 0) {
                            onPointerMove(dx, dy)
                        }
                    }
                )
            },
        shape = CircleShape,
        color = colors.surface
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Touchpad", color = colors.onSurface, fontWeight = FontWeight.Medium)
                Text("Swipe · Tap to click", color = colors.onSurfaceVariant, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun NumberPad(modifier: Modifier, onSendKey: (String) -> Unit) {
    val keys = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("LIST", "0", "OK"),
        listOf("GUIDE", "INFO", "EXIT")
    )
    Surface(modifier = modifier, shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            keys.forEach { row ->
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    row.forEach { key ->
                        FilledTonalButton(
                            onClick = { onSendKey(if (key == "OK") "ENTER" else key) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(key, fontSize = if (key.length > 1) 11.sp else 16.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalLevelControl(
    tag: String,
    value: Int?,
    accent: Color,
    onStep: (Int) -> Unit,
    onCommit: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var dragValue by remember(value) { mutableIntStateOf(value ?: 0) }
    Box(
        modifier = Modifier
            .width(48.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(26.dp))
            .background(colors.surface)
            .pointerInput(value) {
                detectDragGestures(
                    onDragStart = { offset ->
                        dragValue = ((1f - offset.y / size.height) * 100).toInt().coerceIn(0, 100)
                    },
                    onDragEnd = { onCommit(dragValue) },
                    onDrag = { change, _ ->
                        change.consume()
                        dragValue = ((1f - change.position.y / size.height) * 100).toInt().coerceIn(0, 100)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val bottom = size.height * dragValue / 100f
            drawRoundRect(
                color = accent.copy(alpha = 0.18f),
                topLeft = Offset(0f, size.height - bottom),
                size = androidx.compose.ui.geometry.Size(size.width, bottom),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width / 2)
            )
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onStep(1)
            }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text("+", fontSize = 20.sp, color = colors.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tag, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                Text(value?.toString() ?: "—", fontSize = 11.sp, color = colors.onSurfaceVariant)
            }
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onStep(-1)
            }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text("−", fontSize = 20.sp, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ChannelControl(onUp: () -> Unit, onDown: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier.width(48.dp).fillMaxHeight().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surface),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TextButton(onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onUp()
        }) { Text("CH\n▲", fontSize = 11.sp, lineHeight = 14.sp) }
        TextButton(onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onDown()
        }) { Text("▼\nCH", fontSize = 11.sp, lineHeight = 14.sp) }
    }
}

@Composable
private fun ActionTile(icon: Int, label: String, modifier: Modifier, selected: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = modifier.height(58.dp).clip(RoundedCornerShape(15.dp)).clickable {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = RoundedCornerShape(15.dp),
        color = if (selected) colors.primary else colors.surfaceVariant
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = if (selected) colors.onPrimary else colors.onSurface,
                modifier = Modifier.size(20.dp)
            )
            Text(
                label,
                color = if (selected) colors.onPrimary else colors.onSurface,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ModeTab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = modifier.height(46.dp).clip(RoundedCornerShape(14.dp)).clickable {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        color = if (selected) colors.primary else Color.Transparent
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ColorAction(
    label: String,
    color: Color,
    foreground: Color,
    modifier: Modifier,
    description: String,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(15.dp))
            .semantics { contentDescription = description }
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        shape = RoundedCornerShape(15.dp),
        color = color
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = foreground, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}
