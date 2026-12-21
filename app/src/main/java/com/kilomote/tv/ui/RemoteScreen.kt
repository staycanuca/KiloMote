@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.kilomote.tv.ui

import android.app.Activity
import android.os.Build
import android.view.HapticFeedbackConstants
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kilomote.tv.data.AppShortcuts
import com.lgcast.player.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Destinations of the app-wide bottom navigation shown on the remote. */
enum class AppDestination { REMOTE, CAST, DRIVE, SETTINGS }

private enum class PadMode { DPAD, TOUCHPAD, NUMBERS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteScreen(
    palette: Palette,
    dynamicColor: Boolean,
    hasTv: Boolean,
    tvName: String,
    status: String,
    isConnected: Boolean,
    isScreenOff: Boolean,
    volume: Int?,
    brightness: Int?,
    useChannelBar: Boolean,
    startWithTouchpad: Boolean,
    shortcuts: List<AppShortcuts.Shortcut>,
    onNavigate: (AppDestination) -> Unit,
    onAddTv: () -> Unit,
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
    val scheme = remoteColorScheme(palette, dynamicColor)
    MaterialTheme(colorScheme = scheme) {
        SystemBarsColor(scheme.background)

        var padMode by remember { mutableStateOf(if (startWithTouchpad) PadMode.TOUCHPAD else PadMode.DPAD) }
        var showMore by remember { mutableStateOf(false) }
        val tap = rememberTap()

        val brightnessStep: (Int) -> Unit = { dir ->
            if (brightness == null) onBrightnessUnavailable()
            else onBrightnessChange((brightness + dir * 5).coerceIn(0, 100))
        }
        val brightnessCommit: (Int) -> Unit = { if (brightness == null) onBrightnessUnavailable() else onBrightnessChange(it) }

        Scaffold(
            containerColor = scheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                RemoteTopBar(tvName, status, isConnected, hasTv, onSelectTv, onSettings, onPower)
            },
            bottomBar = {
                NavigationBar {
                    NavItem(R.drawable.km_ic_remote, "Remote", true) { }
                    NavItem(R.drawable.km_ic_cast, "Cast", false) { onNavigate(AppDestination.CAST) }
                    NavItem(R.drawable.ic_cloud, "Drive", false) { onNavigate(AppDestination.DRIVE) }
                    NavItem(R.drawable.ic_settings, "Settings", false) { onNavigate(AppDestination.SETTINGS) }
                }
            }
        ) { inner ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!hasTv) NoTvCard(onAddTv)

                if (shortcuts.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        shortcuts.forEach { s ->
                            AssistChip(
                                onClick = { tap(); onLaunchApp(s.id) },
                                label = { Text(s.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val modes = listOf(
                        Triple(PadMode.DPAD, "D-pad", R.drawable.km_ic_dpad),
                        Triple(PadMode.TOUCHPAD, "Touchpad", R.drawable.km_ic_touchpad),
                        Triple(PadMode.NUMBERS, "123", R.drawable.km_ic_dialpad)
                    )
                    modes.forEachIndexed { i, (mode, label, icon) ->
                        SegmentedButton(
                            selected = padMode == mode,
                            onClick = { tap(); padMode = mode },
                            shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                            icon = { Icon(painterResource(icon), null, Modifier.size(18.dp)) }
                        ) { Text(label, maxLines = 1) }
                    }
                }

                Box(
                    Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1f),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = padMode,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "pad"
                    ) { mode ->
                        when (mode) {
                            PadMode.DPAD -> DirectionPad(Modifier.fillMaxSize(), onSendKey)
                            PadMode.TOUCHPAD -> Touchpad(Modifier.fillMaxSize(), onPointerMove, onPointerClick)
                            PadMode.NUMBERS -> NumberPad(Modifier.fillMaxSize(), onSendKey)
                        }
                    }
                }

                // Navigation keys, like the row under a physical remote's D-pad.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    RoundKey(R.drawable.km_ic_back, "Back") { onSendKey("BACK") }
                    RoundKey(R.drawable.km_ic_home, "Home") { onSendKey("HOME") }
                    RoundKey(R.drawable.km_ic_input, "Input", onClick = onInput)
                    RoundKey(R.drawable.km_ic_keyboard, "Keyboard", onClick = onType)
                    RoundKey(R.drawable.km_ic_more, "More controls") { showMore = true }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LevelRocker(
                        icon = R.drawable.km_ic_volume,
                        label = "Volume",
                        value = volume,
                        modifier = Modifier.weight(1.35f),
                        onStep = { onSendKey(if (it > 0) "VOLUMEUP" else "VOLUMEDOWN") },
                        onCommit = onVolumeChange
                    )
                    FilledTonalIconButton(
                        onClick = { tap(); onSendKey("MUTE") },
                        modifier = Modifier.size(56.dp)
                    ) { Icon(painterResource(R.drawable.km_ic_mute), "Mute") }
                    if (useChannelBar) {
                        LevelRocker(
                            icon = null,
                            label = "CH",
                            value = null,
                            modifier = Modifier.weight(1f),
                            onStep = { if (it > 0) onChannelUp() else onChannelDown() },
                            onCommit = null
                        )
                    } else {
                        LevelRocker(
                            icon = R.drawable.km_ic_brightness,
                            label = "Brightness",
                            value = brightness,
                            modifier = Modifier.weight(1f),
                            onStep = brightnessStep,
                            onCommit = brightnessCommit
                        )
                    }
                }

                MediaRow(onSendKey)
                Spacer(Modifier.height(4.dp))
            }
        }

        if (showMore) {
            ModalBottomSheet(
                onDismissRequest = { showMore = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                MoreControls(
                    isScreenOff = isScreenOff,
                    useChannelBar = useChannelBar,
                    brightness = brightness,
                    onSendKey = onSendKey,
                    onScreen = onScreen,
                    onPicture = { showMore = false; onPicture() },
                    onSound = { showMore = false; onSound() },
                    onAudio = { showMore = false; onAudio() },
                    onMessage = { showMore = false; onMessage() },
                    onChannelUp = onChannelUp,
                    onChannelDown = onChannelDown,
                    onBrightnessStep = brightnessStep,
                    onBrightnessCommit = brightnessCommit
                )
            }
        }
    }
}

// ---------------------------------------------------------------- theme

@Composable
private fun remoteColorScheme(p: Palette, dynamicColor: Boolean): ColorScheme {
    val context = LocalContext.current
    if (dynamicColor && Build.VERSION.SDK_INT >= 31) {
        return if (p.isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    return if (p.isDark) darkColorScheme(
        primary = Color(p.accent),
        onPrimary = Color(p.onAccent),
        primaryContainer = Color(0xFF1E4D42),
        onPrimaryContainer = Color(0xFFB7F2DF),
        secondaryContainer = Color(p.surfaceHigh),
        onSecondaryContainer = Color(p.ink),
        background = Color(p.bg),
        surface = Color(p.bg),
        surfaceVariant = Color(p.surfaceHigh),
        surfaceContainerLowest = Color(p.bg),
        surfaceContainerLow = Color(0xFF0C1714),
        surfaceContainer = Color(p.surface),
        surfaceContainerHigh = Color(0xFF1C2C27),
        surfaceContainerHighest = Color(p.surfaceHigh),
        onSurface = Color(p.ink),
        onSurfaceVariant = Color(p.inkMuted),
        outline = Color(0xFF55685F),
        outlineVariant = Color(0xFF2A3A34),
        error = Color(p.danger)
    ) else lightColorScheme(
        primary = Color(p.accent),
        onPrimary = Color(p.onAccent),
        primaryContainer = Color(0xFFB7F2DF),
        onPrimaryContainer = Color(0xFF00201A),
        secondaryContainer = Color(p.surfaceHigh),
        onSecondaryContainer = Color(p.ink),
        background = Color(p.bg),
        surface = Color(p.bg),
        surfaceVariant = Color(p.surfaceHigh),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF7FAF8),
        surfaceContainer = Color(0xFFEAF1EE),
        surfaceContainerHigh = Color(0xFFE2ECE8),
        surfaceContainerHighest = Color(p.surfaceHigh),
        onSurface = Color(p.ink),
        onSurfaceVariant = Color(p.inkMuted),
        outline = Color(0xFF6F7F78),
        outlineVariant = Color(0xFFC3D0CA),
        error = Color(p.danger)
    )
}

/** Keeps the window background (seen behind transparent system bars) in step with the scheme. */
@Composable
private fun SystemBarsColor(color: Color) {
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.decorView?.setBackgroundColor(color.toArgb())
    }
}

@Composable
private fun rememberTap(): () -> Unit {
    val view = LocalView.current
    return remember(view) { { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) } }
}

// ---------------------------------------------------------------- top bar & nav

@Composable
private fun RemoteTopBar(
    tvName: String,
    status: String,
    isConnected: Boolean,
    hasTv: Boolean,
    onSelectTv: () -> Unit,
    onSettings: () -> Unit,
    onPower: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tap = rememberTap()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            onClick = { tap(); onSelectTv() },
            shape = RoundedCornerShape(28.dp),
            color = colors.surfaceContainerHigh,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Row(
                Modifier.padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(10.dp).clip(CircleShape)
                        .background(if (isConnected) Color(0xFF3DBE7F) else if (hasTv) colors.error else colors.outline)
                )
                Column(Modifier.weight(1f, fill = false)) {
                    Text(
                        tvName, style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        status, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(painterResource(R.drawable.km_ic_expand), "Switch TV", tint = colors.onSurfaceVariant)
            }
        }
        Spacer(Modifier.weight(0.001f))
        IconButton(onClick = { tap(); onSettings() }) {
            Icon(painterResource(R.drawable.km_ic_settings), "Remote settings")
        }
        FilledIconButton(
            onClick = { tap(); onPower() },
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (isConnected) Color(0xFFC62828) else colors.surfaceContainerHigh,
                contentColor = if (isConnected) Color.White else colors.onSurface
            )
        ) {
            Icon(painterResource(R.drawable.km_ic_power), if (isConnected) "Turn TV off" else "Turn TV on")
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(icon: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(painterResource(icon), null) },
        label = { Text(label) }
    )
}

@Composable
private fun NoTvCard(onAddTv: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = colors.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Connect your LG TV", style = MaterialTheme.typography.titleMedium, color = colors.onPrimaryContainer)
            Text(
                "Pair once over Wi-Fi to use the remote. Casting works with or without pairing.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer
            )
            Button(onClick = onAddTv) {
                Icon(painterResource(R.drawable.km_ic_tv_add), null, Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Add TV")
            }
        }
    }
}

// ---------------------------------------------------------------- press handling

/** Fires once on press, then repeats while held (like a physical remote key). */
private fun Modifier.repeatingPress(
    label: String,
    repeat: Boolean,
    onPressedChange: (Boolean) -> Unit,
    onFire: () -> Unit
): Modifier = this
    .semantics {
        role = Role.Button
        contentDescription = label
        onClick { onFire(); true }
    }
    .pointerInput(label, repeat) {
        kotlinx.coroutines.coroutineScope {
            awaitEachGesture {
                awaitFirstDown()
                onPressedChange(true)
                onFire()
                val job = if (repeat) launch {
                    delay(400)
                    while (isActive) { onFire(); delay(90) }
                } else null
                try {
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.changes.none { it.pressed }) break
                    }
                } finally {
                    job?.cancel()
                    onPressedChange(false)
                }
            }
        }
    }

// ---------------------------------------------------------------- D-pad

@Composable
private fun DirectionPad(modifier: Modifier, onSendKey: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tap = rememberTap()
    val send by rememberUpdatedState(onSendKey)
    var pressed by remember { mutableStateOf<String?>(null) }
    val okScale by animateFloatAsState(if (pressed == "ENTER") 0.92f else 1f, label = "ok")

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        val ring = colors.surfaceContainerHigh
        val highlight = colors.primary.copy(alpha = 0.22f)
        val divider = colors.outlineVariant
        Canvas(Modifier.size(side)) {
            drawCircle(ring)
            val r = size.minDimension / 2
            // subtle diagonal separators between the four directions
            for (a in listOf(45.0, 135.0, 225.0, 315.0)) {
                val rad = Math.toRadians(a)
                val inner = r * 0.42f
                drawLine(
                    divider,
                    center + Offset((kotlin.math.cos(rad) * inner).toFloat(), (kotlin.math.sin(rad) * inner).toFloat()),
                    center + Offset((kotlin.math.cos(rad) * r * 0.94f).toFloat(), (kotlin.math.sin(rad) * r * 0.94f).toFloat()),
                    strokeWidth = 2f
                )
            }
            val start = when (pressed) {
                "RIGHT" -> -45f; "DOWN" -> 45f; "LEFT" -> 135f; "UP" -> 225f; else -> null
            }
            if (start != null) drawArc(highlight, start, 90f, useCenter = true)
        }

        val zoneLong = side * 0.5f
        val zoneShort = side * 0.31f
        listOf(
            Triple("UP", Alignment.TopCenter, 90f),
            Triple("RIGHT", Alignment.CenterEnd, 180f),
            Triple("DOWN", Alignment.BottomCenter, 270f),
            Triple("LEFT", Alignment.CenterStart, 0f)
        ).forEach { (key, align, rot) ->
            val vertical = key == "UP" || key == "DOWN"
            Box(
                Modifier
                    .align(align)
                    .size(if (vertical) zoneLong else zoneShort, if (vertical) zoneShort else zoneLong)
                    .repeatingPress(key.lowercase().replaceFirstChar(Char::uppercase), true, { down ->
                        pressed = if (down) key else if (pressed == key) null else pressed
                    }) { tap(); send(key) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.km_ic_chevron), null,
                    tint = if (pressed == key) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(30.dp).rotate(rot)
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = colors.primaryContainer,
            shadowElevation = 2.dp,
            modifier = Modifier
                .size(side * 0.38f)
                .scale(okScale)
                .clip(CircleShape)
                .repeatingPress("OK", false, { down ->
                    pressed = if (down) "ENTER" else if (pressed == "ENTER") null else pressed
                }) { tap(); send("ENTER") }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("OK", color = colors.onPrimaryContainer, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ---------------------------------------------------------------- touchpad

@Composable
private fun Touchpad(modifier: Modifier, onPointerMove: (Int, Int) -> Unit, onPointerClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tap = rememberTap()
    val move by rememberUpdatedState(onPointerMove)
    val click by rememberUpdatedState(onPointerClick)
    var touch by remember { mutableStateOf<Offset?>(null) }
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(36.dp))
            .semantics { contentDescription = "Touchpad. Swipe to move the pointer, tap to click." }
            .pointerInput(Unit) { detectTapGestures(onTap = { tap(); click() }) }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { touch = it },
                    onDragEnd = { touch = null },
                    onDragCancel = { touch = null },
                    onDrag = { change, delta ->
                        change.consume()
                        touch = change.position
                        val dx = delta.x.toInt(); val dy = delta.y.toInt()
                        if (dx != 0 || dy != 0) move(dx, dy)
                    }
                )
            },
        shape = RoundedCornerShape(36.dp),
        color = colors.surfaceContainerHigh
    ) {
        Box(Modifier.fillMaxSize()) {
            val dot = colors.primary.copy(alpha = 0.25f)
            Canvas(Modifier.fillMaxSize()) { touch?.let { drawCircle(dot, radius = 34.dp.toPx(), center = it) } }
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(painterResource(R.drawable.km_ic_touchpad), null, tint = colors.onSurfaceVariant, modifier = Modifier.size(28.dp))
                Spacer(Modifier.height(6.dp))
                Text("Swipe to move · Tap to click", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ---------------------------------------------------------------- number pad

@Composable
private fun NumberPad(modifier: Modifier, onSendKey: (String) -> Unit) {
    val tap = rememberTap()
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("LIST", "0", "OK"),
        listOf("GUIDE", "INFO", "EXIT")
    )
    Column(modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    FilledTonalButton(
                        onClick = { tap(); onSendKey(if (key == "OK") "ENTER" else key) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(
                            key.lowercase().replaceFirstChar(Char::uppercase).let { if (key == "OK") "OK" else it },
                            fontSize = if (key.length > 1) 13.sp else 22.sp,
                            fontWeight = if (key.length > 1) FontWeight.Medium else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- keys & rockers

@Composable
private fun RoundKey(icon: Int, label: String, onClick: () -> Unit) {
    val tap = rememberTap()
    FilledTonalIconButton(onClick = { tap(); onClick() }, modifier = Modifier.size(56.dp)) {
        Icon(painterResource(icon), label, Modifier.size(24.dp))
    }
}

/**
 * Pill-shaped rocker: − and + repeat while held; when [onCommit] is set, dragging across the
 * middle sets an absolute level (the fill shows the TV's last reported value).
 */
@Composable
private fun LevelRocker(
    icon: Int?,
    label: String,
    value: Int?,
    modifier: Modifier,
    onStep: (Int) -> Unit,
    onCommit: ((Int) -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    val tap = rememberTap()
    val step by rememberUpdatedState(onStep)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var pressedSide by remember { mutableIntStateOf(0) }
    val shown = if (dragging) dragValue.toInt() else value
    Surface(shape = CircleShape, color = colors.surfaceContainerHigh, modifier = modifier.height(56.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(if (pressedSide < 0) colors.primary.copy(alpha = 0.18f) else Color.Transparent)
                    .repeatingPress("$label down", true, { pressedSide = if (it) -1 else 0 }) { tap(); step(-1) },
                contentAlignment = Alignment.Center
            ) { Icon(painterResource(R.drawable.km_ic_remove), null, Modifier.size(20.dp)) }

            Box(
                Modifier.weight(1f).fillMaxHeight().let { m ->
                    if (onCommit == null) m else m.pointerInput(value) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragging = true; dragValue = (value ?: 0).toFloat() },
                            onDragEnd = { dragging = false; onCommit(dragValue.toInt()) },
                            onDragCancel = { dragging = false },
                            onHorizontalDrag = { change, delta ->
                                change.consume()
                                dragValue = (dragValue + delta / size.width * 100f).coerceIn(0f, 100f)
                            }
                        )
                    }
                },
                contentAlignment = Alignment.Center
            ) {
                if (shown != null) {
                    val fill = colors.primary.copy(alpha = 0.16f)
                    Canvas(Modifier.fillMaxSize().padding(vertical = 10.dp)) {
                        val w = size.width * (shown / 100f)
                        drawRoundRect(
                            fill, size = Size(w, size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (icon != null) Icon(painterResource(icon), label, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                    Text(
                        if (icon == null) label else (shown?.toString() ?: "–"),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(if (pressedSide > 0) colors.primary.copy(alpha = 0.18f) else Color.Transparent)
                    .repeatingPress("$label up", true, { pressedSide = if (it) 1 else 0 }) { tap(); step(1) },
                contentAlignment = Alignment.Center
            ) { Icon(painterResource(R.drawable.km_ic_add), null, Modifier.size(20.dp)) }
        }
    }
}

@Composable
private fun MediaRow(onSendKey: (String) -> Unit) {
    val tap = rememberTap()
    val colors = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = colors.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(6.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { tap(); onSendKey("REWIND") }) { Icon(painterResource(R.drawable.km_ic_rewind), "Rewind") }
            IconButton(onClick = { tap(); onSendKey("STOP") }) { Icon(painterResource(R.drawable.km_ic_stop), "Stop") }
            FilledIconButton(onClick = { tap(); onSendKey("PLAY") }, modifier = Modifier.size(52.dp)) {
                Icon(painterResource(R.drawable.km_ic_play), "Play")
            }
            IconButton(onClick = { tap(); onSendKey("PAUSE") }) { Icon(painterResource(R.drawable.km_ic_pause), "Pause") }
            IconButton(onClick = { tap(); onSendKey("FASTFORWARD") }) { Icon(painterResource(R.drawable.km_ic_ffwd), "Fast forward") }
        }
    }
}

// ---------------------------------------------------------------- "More" sheet

@Composable
private fun MoreControls(
    isScreenOff: Boolean,
    useChannelBar: Boolean,
    brightness: Int?,
    onSendKey: (String) -> Unit,
    onScreen: () -> Unit,
    onPicture: () -> Unit,
    onSound: () -> Unit,
    onAudio: () -> Unit,
    onMessage: () -> Unit,
    onChannelUp: () -> Unit,
    onChannelDown: () -> Unit,
    onBrightnessStep: (Int) -> Unit,
    onBrightnessCommit: (Int) -> Unit
) {
    val tap = rememberTap()
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("More controls", style = MaterialTheme.typography.titleLarge)

        val tiles: List<Triple<Int, String, () -> Unit>> = listOf(
            Triple(R.drawable.km_ic_menu, "TV menu", { onSendKey("MENU") }),
            Triple(R.drawable.km_ic_picture, "Picture mode", onPicture),
            Triple(R.drawable.km_ic_sound, "Sound mode", onSound),
            Triple(R.drawable.km_ic_volume, "Audio output", onAudio),
            Triple(R.drawable.km_ic_screen_off, if (isScreenOff) "Screen on" else "Screen off", onScreen),
            Triple(R.drawable.km_ic_message, "Message on TV", onMessage)
        )
        tiles.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (icon, label, action) ->
                    Surface(
                        onClick = { tap(); action() },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f).height(84.dp)
                    ) {
                        Column(
                            Modifier.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(painterResource(icon), null, Modifier.size(24.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        Text("Color keys", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                "RED" to Color(0xFFE53935), "GREEN" to Color(0xFF43A047),
                "YELLOW" to Color(0xFFFDD835), "BLUE" to Color(0xFF1E88E5)
            ).forEach { (key, c) ->
                Surface(
                    onClick = { tap(); onSendKey(key) },
                    shape = CircleShape,
                    color = c,
                    modifier = Modifier.weight(1f).height(44.dp)
                        .semantics { contentDescription = key.lowercase().replaceFirstChar(Char::uppercase) }
                ) {}
            }
        }

        if (useChannelBar) {
            Text("Brightness", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LevelRocker(R.drawable.km_ic_brightness, "Brightness", brightness, Modifier.fillMaxWidth(), onBrightnessStep, onBrightnessCommit)
        } else {
            Text("Channel", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LevelRocker(null, "CH", null, Modifier.fillMaxWidth(), { if (it > 0) onChannelUp() else onChannelDown() }, null)
        }
    }
}
