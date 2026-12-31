@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.kilomote.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kilomote.desktop.Shortcut
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Fires once on press, then repeats while the pointer is held. */
fun Modifier.repeatingPress(
    label: String,
    repeat: Boolean,
    onPressedChange: (Boolean) -> Unit = {},
    onFire: () -> Unit
): Modifier = this
    .semantics {
        role = Role.Button
        contentDescription = label
        onClick { onFire(); true }
    }
    .pointerInput(label, repeat) {
        coroutineScope {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                onPressedChange(true)
                onFire()
                val job = if (repeat) launch {
                    delay(400)
                    while (isActive) {
                        onFire()
                        delay(90)
                    }
                } else null
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.none { it.pressed }) break
                    }
                } finally {
                    job?.cancel()
                    onPressedChange(false)
                }
            }
        }
    }

@Composable
fun CircleKey(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = colors.surfaceContainerHigh,
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon, label, Modifier.size(24.dp),
                tint = if (tint == Color.Unspecified) colors.onSurface else tint
            )
        }
    }
}

@Composable
fun RepeatCircleKey(icon: ImageVector, label: String, size: Dp = 56.dp, onFire: () -> Unit) {
    val fire by rememberUpdatedState(onFire)
    var pressed by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (pressed) colors.primaryContainer else colors.surfaceContainerHigh)
            .repeatingPress(label, true, { pressed = it }) { fire() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size(size * 0.46f), tint = colors.onSurface)
    }
}

@Composable
fun VerticalRocker(
    width: Dp,
    value: String,
    caption: String,
    label: String,
    onStep: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val step by rememberUpdatedState(onStep)
    var pressedSide by remember { mutableStateOf(0) }
    Surface(
        shape = RoundedCornerShape(width / 2),
        color = colors.surfaceContainerHigh,
        modifier = Modifier.width(width).fillMaxHeight()
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(width / 2))
                    .background(if (pressedSide > 0) colors.primary.copy(alpha = 0.18f) else Color.Transparent)
                    .repeatingPress("$label up", true, { pressedSide = if (it) 1 else 0 }) { step(1) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.KeyboardArrowUp, "Volume up", Modifier.size(26.dp), tint = colors.onSurface)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Text(caption, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(width / 2))
                    .background(if (pressedSide < 0) colors.primary.copy(alpha = 0.18f) else Color.Transparent)
                    .repeatingPress("$label down", true, { pressedSide = if (it) -1 else 0 }) { step(-1) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Volume down", Modifier.size(26.dp), tint = colors.onSurface)
            }
        }
    }
}

@Composable
fun ControlCluster(
    padMode: PadMode,
    volume: Int?,
    muted: Boolean,
    onSendKey: (String) -> Unit,
    onMute: () -> Unit,
    onPointerMove: (Int, Int) -> Unit,
    onPointerClick: () -> Unit,
    onPointerScroll: (Int, Int) -> Unit,
    onChannelUp: () -> Unit,
    onChannelDown: () -> Unit,
    scale: Float = 1f
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sideW = 64.dp * scale
        val gap = 12.dp * scale
        val center = (maxWidth - sideW * 2 - gap * 2).coerceAtMost(330.dp * scale)
        // The right column stacks mute and channel up/down (three 56dp buttons), so keep
        // the row tall enough for them even when the D-pad is small — otherwise the
        // bottom (channel down) button gets squeezed flat on narrow windows.
        val minRowHeight = 56.dp * scale * 3 + 12.dp
        val height = (when (padMode) {
            PadMode.DPAD -> center
            PadMode.TOUCHPAD -> center * 1.15f
            PadMode.NUMBERS -> center * 1.4f
        }).coerceAtLeast(minRowHeight)
        Row(
            Modifier.fillMaxWidth().height(height),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VerticalRocker(
                width = sideW,
                value = volume?.toString() ?: "–",
                caption = "VOL",
                label = "Volume",
                onStep = { onSendKey(if (it > 0) "VOLUMEUP" else "VOLUMEDOWN") }
            )
            Box(Modifier.width(center).fillMaxHeight(), contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = padMode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "pad"
                ) { mode ->
                    when (mode) {
                        PadMode.DPAD -> DirectionPad(Modifier.fillMaxSize(), onSendKey)
                        PadMode.TOUCHPAD -> Touchpad(Modifier.fillMaxSize(), onPointerMove, onPointerClick, onPointerScroll)
                        PadMode.NUMBERS -> NumberPad(Modifier.fillMaxSize(), onSendKey)
                    }
                }
            }
            Column(
                Modifier.width(sideW).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                CircleKey(
                    if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    if (muted) "Unmute" else "Mute",
                    size = 56.dp * scale,
                    tint = if (muted) MaterialTheme.colorScheme.error else Color.Unspecified,
                    onClick = onMute
                )
                RepeatCircleKey(Icons.Rounded.KeyboardArrowUp, "Channel up", size = 56.dp * scale, onFire = onChannelUp)
                RepeatCircleKey(Icons.Rounded.KeyboardArrowDown, "Channel down", size = 56.dp * scale, onFire = onChannelDown)
            }
        }
    }
}

@Composable
fun DirectionPad(modifier: Modifier, onSendKey: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val send by rememberUpdatedState(onSendKey)
    var pressed by remember { mutableStateOf<String?>(null) }
    val okScale by animateFloatAsState(if (pressed == "ENTER") 0.92f else 1f, label = "ok")

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        val ring = colors.surfaceContainerHigh
        val highlight = colors.primary.copy(alpha = 0.16f)
        Canvas(Modifier.size(side)) {
            drawCircle(ring)
            val start = when (pressed) {
                "RIGHT" -> -45f
                "DOWN" -> 45f
                "LEFT" -> 135f
                "UP" -> 225f
                else -> null
            }
            if (start != null) drawArc(highlight, start, 90f, useCenter = true)
        }

        val zoneLong = side * 0.5f
        val zoneShort = side * 0.31f
        // Confine the arrows to a square the size of the ring (the outer container may be
        // taller than it is wide), so TopCenter/BottomCenter sit on the ring edge, not the
        // container edge — otherwise the up/down arrows drift out toward the container.
        Box(Modifier.size(side)) {
            listOf(
                Triple("UP", Alignment.TopCenter, Icons.Rounded.KeyboardArrowUp),
                Triple("RIGHT", Alignment.CenterEnd, Icons.AutoMirrored.Rounded.KeyboardArrowRight),
                Triple("DOWN", Alignment.BottomCenter, Icons.Rounded.KeyboardArrowDown),
                Triple("LEFT", Alignment.CenterStart, Icons.AutoMirrored.Rounded.KeyboardArrowLeft)
            ).forEach { (key, align, icon) ->
                val vertical = key == "UP" || key == "DOWN"
                Box(
                    Modifier
                        .align(align)
                        .size(if (vertical) zoneLong else zoneShort, if (vertical) zoneShort else zoneLong)
                        .repeatingPress(key.lowercase().replaceFirstChar(Char::uppercase), true, { down ->
                            pressed = if (down) key else if (pressed == key) null else pressed
                        }) { send(key) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon, null,
                        tint = if (pressed == key) colors.primary else colors.onSurface,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        Surface(
            onClick = { send("ENTER") },
            shape = CircleShape,
            color = colors.primary,
            modifier = Modifier
                .size(side * 0.36f)
                .scale(okScale)
                .clip(CircleShape)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("OK", color = colors.onPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
private fun Modifier.onPointerScroll(onScroll: (Int) -> Unit): Modifier =
    this.onPointerEvent(PointerEventType.Scroll) { event ->
        val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
        if (dy != 0f) onScroll(if (dy > 0f) 1 else -1)
    }

@Composable
fun Touchpad(
    modifier: Modifier,
    onPointerMove: (Int, Int) -> Unit,
    onPointerClick: () -> Unit,
    onPointerScroll: (Int, Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val move by rememberUpdatedState(onPointerMove)
    val click by rememberUpdatedState(onPointerClick)
    val scroll by rememberUpdatedState(onPointerScroll)
    var touch by remember { mutableStateOf<Offset?>(null) }
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(32.dp))
            .semantics { contentDescription = "Touchpad. Swipe to move the pointer, tap to click, scroll wheel to scroll." }
            .onPointerScroll { dy -> scroll(0, dy) }
            .pointerInput(Unit) { detectTapGestures(onTap = { click() }) }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { touch = it },
                    onDragEnd = { touch = null },
                    onDragCancel = { touch = null },
                    onDrag = { change, delta ->
                        change.consume()
                        touch = change.position
                        val dx = delta.x.toInt()
                        val dy = delta.y.toInt()
                        if (dx != 0 || dy != 0) move(dx, dy)
                    }
                )
            },
        shape = RoundedCornerShape(32.dp),
        color = colors.surfaceContainerHigh
    ) {
        Box(Modifier.fillMaxSize()) {
            val dot = colors.primary.copy(alpha = 0.25f)
            Canvas(Modifier.fillMaxSize()) {
                touch?.let { drawCircle(dot, radius = 30.dp.toPx(), center = it) }
            }
            Column(
                Modifier.align(Alignment.Center).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.TouchApp, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(28.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    "Swipe to move\nTap to click", color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun NumberPad(modifier: Modifier, onSendKey: (String) -> Unit) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("LIST", "0", "OK"),
        listOf("GUIDE", "INFO", "EXIT")
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    FilledTonalButton(
                        onClick = { onSendKey(if (key == "OK") "ENTER" else key) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(
                            if (key == "OK") "OK" else key.lowercase().replaceFirstChar(Char::uppercase),
                            fontSize = if (key.length > 1) 12.sp else 22.sp,
                            fontWeight = if (key.length > 1) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RowScope.LabeledKey(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainerHigh,
        modifier = Modifier.weight(1f).height(72.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, null, Modifier.size(22.dp), tint = colors.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.onSurface)
        }
    }
}

@Composable
fun MediaCard(onSendKey: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(28.dp), color = colors.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 14.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleKey(Icons.Rounded.FastRewind, "Rewind", size = 52.dp) { onSendKey("REWIND") }
            CircleKey(Icons.Rounded.PlayArrow, "Play", size = 52.dp) { onSendKey("PLAY") }
            CircleKey(Icons.Rounded.Pause, "Pause", size = 52.dp) { onSendKey("PAUSE") }
            CircleKey(Icons.Rounded.Stop, "Stop", size = 52.dp) { onSendKey("STOP") }
            CircleKey(Icons.Rounded.FastForward, "Fast forward", size = 52.dp) { onSendKey("FASTFORWARD") }
        }
    }
}

private val avatarColors = listOf(
    Color(0xFF3B82F6), Color(0xFFE11D48), Color(0xFF8B5CF6), Color(0xFF10B981),
    Color(0xFFF59E0B), Color(0xFF06B6D4), Color(0xFFEC4899), Color(0xFF64748B)
)

@Composable
fun Favourites(
    shortcuts: List<Shortcut>,
    onLaunchApp: (String) -> Unit,
    onEdit: () -> Unit,
    onApps: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Favourites", style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = 4.dp)
            )
            if (onApps != null) {
                CircleKey(Icons.Rounded.Apps, "All apps", size = 44.dp, onClick = onApps)
                Spacer(Modifier.width(8.dp))
            }
            CircleKey(Icons.Rounded.Add, "Edit favourites", size = 44.dp, onClick = onEdit)
        }
        if (shortcuts.isEmpty()) {
            Surface(
                onClick = onEdit,
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Add your favourite TV apps for one-tap launch",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            shortcuts.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { s ->
                        Surface(
                            onClick = { onLaunchApp(s.id) },
                            shape = RoundedCornerShape(20.dp),
                            color = colors.surfaceContainerHigh,
                            modifier = Modifier.weight(1f).height(96.dp)
                        ) {
                            Column(
                                Modifier.padding(horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                val c = avatarColors[(s.id.hashCode() and 0x7fffffff) % avatarColors.size]
                                Box(
                                    Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(c),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        s.label.trim().take(1).uppercase(),
                                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    s.label, style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurface,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Compact icon-and-label key used in rows and in the "More" dialog. */
@Composable
fun LabeledTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainerHigh,
        modifier = modifier.height(76.dp)
    ) {
        Column(
            Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, null, Modifier.size(24.dp), tint = colors.onSurface)
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.onSurface)
        }
    }
}

@Composable
fun ColorKey(color: Color, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = color,
        modifier = modifier
            .height(44.dp)
            .semantics { contentDescription = label }
    ) {}
}
