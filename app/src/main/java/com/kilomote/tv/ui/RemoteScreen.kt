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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kilomote.tv.data.AppShortcuts
import com.lgcast.player.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Destinations outside the remote, reachable from its navigation. */
enum class AppDestination { REMOTE, CAST, DRIVE, SETTINGS }

private enum class PadMode { DPAD, TOUCHPAD, NUMBERS }

/** Shared brand colours (kept in sync with res/values/colors.xml used by the Cast screens). */
object BrandColors {
    val bgBase = Color(0xFF0B0E14)
    val surface = Color(0xFF121722)
    val card = Color(0xFF182030)
    val cardElevated = Color(0xFF1F293D)
    val input = Color(0xFF253047)
    val border = Color(0xFF273248)
    val fg = Color(0xFFF8FAFC)
    val fgMuted = Color(0xFF94A3B8)
    val primary = Color(0xFFA8C7FA)
    val onPrimary = Color(0xFF0A305F)
    val primaryContainer = Color(0xFF1E3A5F)
    val onPrimaryContainer = Color(0xFFD3E3FD)
    val power = Color(0xFFF28B82)
    val online = Color(0xFF22C55E)
}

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
    muted: Boolean,
    brightness: Int?,
    startWithTouchpad: Boolean,
    shortcuts: List<AppShortcuts.Shortcut>,
    onNavigate: (AppDestination) -> Unit,
    onAddTv: () -> Unit,
    onPower: () -> Unit,
    onReconnect: () -> Unit,
    onSelectTv: () -> Unit,
    onSettings: () -> Unit,
    onEditFavourites: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onSendKey: (String) -> Unit,
    onPointerMove: (Int, Int) -> Unit,
    onPointerClick: () -> Unit,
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

        val brightnessStep: (Int) -> Unit = { dir ->
            if (brightness == null) onBrightnessUnavailable()
            else onBrightnessChange((brightness + dir * 5).coerceIn(0, 100))
        }
        val brightnessCommit: (Int) -> Unit = { if (brightness == null) onBrightnessUnavailable() else onBrightnessChange(it) }

        Scaffold(
            containerColor = scheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                RemoteTopBar(
                    tvName, status, isConnected, hasTv, onSelectTv, onPower,
                    onRemoteSettings = onSettings,
                    onAppSettings = { onNavigate(AppDestination.SETTINGS) }
                )
            },
            bottomBar = {
                NavigationBar(containerColor = scheme.surfaceContainerLow) {
                    NavItem(R.drawable.km_ic_remote, "Remote", padMode == PadMode.DPAD) { padMode = PadMode.DPAD }
                    NavItem(R.drawable.km_ic_touchpad, "Touchpad", padMode == PadMode.TOUCHPAD) { padMode = PadMode.TOUCHPAD }
                    NavItem(R.drawable.km_ic_dialpad, "Numbers", padMode == PadMode.NUMBERS) { padMode = PadMode.NUMBERS }
                    NavItem(R.drawable.km_ic_cast, "Cast", false) { onNavigate(AppDestination.CAST) }
                    NavItem(R.drawable.ic_cloud, "Drive", false) { onNavigate(AppDestination.DRIVE) }
                }
            }
        ) { inner ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!hasTv) NoTvCard(onAddTv)
                else if (!isConnected) OfflineCard(status, onReconnect)

                ControlCluster(
                    padMode = padMode,
                    volume = volume,
                    muted = muted,
                    onSendKey = onSendKey,
                    onMute = { onSendKey("MUTE") },
                    onPointerMove = onPointerMove,
                    onPointerClick = onPointerClick,
                    onChannelUp = onChannelUp,
                    onChannelDown = onChannelDown
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LabeledKey(R.drawable.km_ic_back, "Back") { onSendKey("BACK") }
                    LabeledKey(R.drawable.km_ic_home, "Home") { onSendKey("HOME") }
                    LabeledKey(R.drawable.km_ic_menu, "Menu") { onSendKey("MENU") }
                    LabeledKey(R.drawable.km_ic_exit, "Exit") { onSendKey("EXIT") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LabeledKey(R.drawable.km_ic_input, "Input", onInput)
                    LabeledKey(R.drawable.km_ic_keyboard, "Type", onType)
                    LabeledKey(R.drawable.km_ic_info, "Info") { onSendKey("INFO") }
                    LabeledKey(R.drawable.km_ic_more, "More") { showMore = true }
                }

                MediaCard(onSendKey)

                Favourites(shortcuts, onLaunchApp, onEditFavourites)
                Spacer(Modifier.height(4.dp))
            }
        }

        if (showMore) {
            ModalBottomSheet(
                onDismissRequest = { showMore = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = scheme.surfaceContainerLow
            ) {
                MoreControls(
                    isScreenOff = isScreenOff,
                    brightness = brightness,
                    onSendKey = onSendKey,
                    onScreen = onScreen,
                    onPicture = { showMore = false; onPicture() },
                    onSound = { showMore = false; onSound() },
                    onAudio = { showMore = false; onAudio() },
                    onMessage = { showMore = false; onMessage() },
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
        primary = BrandColors.primary,
        onPrimary = BrandColors.onPrimary,
        primaryContainer = BrandColors.primaryContainer,
        onPrimaryContainer = BrandColors.onPrimaryContainer,
        secondaryContainer = BrandColors.primaryContainer,
        onSecondaryContainer = BrandColors.onPrimaryContainer,
        background = BrandColors.bgBase,
        surface = BrandColors.bgBase,
        surfaceVariant = BrandColors.cardElevated,
        surfaceContainerLowest = BrandColors.bgBase,
        surfaceContainerLow = BrandColors.surface,
        surfaceContainer = BrandColors.surface,
        surfaceContainerHigh = BrandColors.card,
        surfaceContainerHighest = BrandColors.cardElevated,
        onSurface = BrandColors.fg,
        onSurfaceVariant = BrandColors.fgMuted,
        outline = BrandColors.border,
        outlineVariant = BrandColors.border,
        error = Color(p.danger)
    ) else lightColorScheme(
        primary = Color(0xFF2B5BB5),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD3E3FD),
        onPrimaryContainer = Color(0xFF041E49),
        secondaryContainer = Color(0xFFD3E3FD),
        onSecondaryContainer = Color(0xFF041E49),
        background = Color(0xFFF4F6FA),
        surface = Color(0xFFF4F6FA),
        surfaceVariant = Color(0xFFE1E6EF),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFEEF1F6),
        surfaceContainer = Color(0xFFE9EDF4),
        surfaceContainerHigh = Color(0xFFE3E8F0),
        surfaceContainerHighest = Color(0xFFDCE2EC),
        onSurface = Color(0xFF151B26),
        onSurfaceVariant = Color(0xFF4A5568),
        outline = Color(0xFF8A94A6),
        outlineVariant = Color(0xFFC6CCD8),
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
    onPower: () -> Unit,
    onRemoteSettings: () -> Unit,
    onAppSettings: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tap = rememberTap()
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            onClick = { tap(); onSelectTv() },
            shape = RoundedCornerShape(32.dp),
            color = colors.surfaceContainerHigh,
            modifier = Modifier.weight(1f).height(64.dp)
        ) {
            Row(
                Modifier.padding(start = 18.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier.size(10.dp).clip(CircleShape)
                        .background(if (isConnected) BrandColors.online else if (hasTv) colors.error else colors.outline)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        tvName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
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
        CircleKey(
            R.drawable.km_ic_power,
            if (isConnected) "Turn TV off" else "Turn TV on",
            size = 56.dp,
            tint = if (isConnected) BrandColors.power else colors.onSurfaceVariant,
            onClick = onPower
        )
        Box {
            CircleKey(R.drawable.km_ic_settings, "Settings", size = 56.dp) { menu = true }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Remote settings") },
                    leadingIcon = { Icon(painterResource(R.drawable.km_ic_remote), null) },
                    onClick = { menu = false; onRemoteSettings() }
                )
                DropdownMenuItem(
                    text = { Text("Cast & app settings") },
                    leadingIcon = { Icon(painterResource(R.drawable.km_ic_cast), null) },
                    onClick = { menu = false; onAppSettings() }
                )
            }
        }
    }
}

@Composable
private fun RowScope.NavItem(icon: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tap = rememberTap()
    NavigationBarItem(
        selected = selected,
        onClick = { tap(); onClick() },
        icon = { Icon(painterResource(icon), null) },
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
    val tap = rememberTap()
    Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("TV not reachable", style = MaterialTheme.typography.titleSmall)
                Text(
                    status, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Button(onClick = { tap(); onReconnect() }) { Text("Reconnect") }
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

// ---------------------------------------------------------------- volume | pad | channel

@Composable
private fun ControlCluster(
    padMode: PadMode,
    volume: Int?,
    muted: Boolean,
    onSendKey: (String) -> Unit,
    onMute: () -> Unit,
    onPointerMove: (Int, Int) -> Unit,
    onPointerClick: () -> Unit,
    onChannelUp: () -> Unit,
    onChannelDown: () -> Unit
) {
    val tap = rememberTap()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sideW = 64.dp
        val gap = 12.dp
        val center = (maxWidth - sideW * 2 - gap * 2).coerceAtMost(340.dp)
        val height = when (padMode) {
            PadMode.DPAD -> center
            PadMode.TOUCHPAD -> center * 1.15f
            PadMode.NUMBERS -> center * 1.4f
        }
        Row(
            Modifier.fillMaxWidth().height(height),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VerticalRocker(
                width = sideW,
                upIcon = R.drawable.km_ic_volume_up,
                downIcon = R.drawable.km_ic_volume_down,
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
                        PadMode.TOUCHPAD -> Touchpad(Modifier.fillMaxSize(), onPointerMove, onPointerClick)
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
                    if (muted) R.drawable.km_ic_mute else R.drawable.km_ic_volume,
                    if (muted) "Unmute" else "Mute",
                    size = 56.dp,
                    tint = if (muted) MaterialTheme.colorScheme.error else Color.Unspecified,
                    onClick = onMute
                )
                RepeatCircleKey(R.drawable.km_ic_chevron, 90f, "Channel up") { tap(); onChannelUp() }
                RepeatCircleKey(R.drawable.km_ic_chevron, 270f, "Channel down") { tap(); onChannelDown() }
            }
        }
    }
}

/** Tall pill with + on top, the current level in the middle and − at the bottom. */
@Composable
private fun VerticalRocker(
    width: Dp,
    upIcon: Int,
    downIcon: Int,
    value: String,
    caption: String,
    label: String,
    onStep: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tap = rememberTap()
    val step by rememberUpdatedState(onStep)
    var pressedSide by remember { mutableIntStateOf(0) }
    Surface(
        shape = RoundedCornerShape(width / 2),
        color = colors.surfaceContainerHigh,
        modifier = Modifier.width(width).fillMaxHeight()
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(width / 2))
                    .background(if (pressedSide > 0) colors.primary.copy(alpha = 0.18f) else Color.Transparent)
                    .repeatingPress("$label up", true, { pressedSide = if (it) 1 else 0 }) { tap(); step(1) },
                contentAlignment = Alignment.Center
            ) { Icon(painterResource(upIcon), null, Modifier.size(26.dp)) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, style = MaterialTheme.typography.titleMedium)
                Text(caption, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(width / 2))
                    .background(if (pressedSide < 0) colors.primary.copy(alpha = 0.18f) else Color.Transparent)
                    .repeatingPress("$label down", true, { pressedSide = if (it) -1 else 0 }) { tap(); step(-1) },
                contentAlignment = Alignment.Center
            ) { Icon(painterResource(downIcon), null, Modifier.size(26.dp)) }
        }
    }
}

@Composable
private fun CircleKey(
    icon: Int,
    label: String,
    size: Dp = 56.dp,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tap = rememberTap()
    Surface(
        onClick = { tap(); onClick() },
        shape = CircleShape,
        color = colors.surfaceContainerHigh,
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painterResource(icon), label, Modifier.size(24.dp),
                tint = if (tint == Color.Unspecified) colors.onSurface else tint
            )
        }
    }
}

@Composable
private fun RepeatCircleKey(icon: Int, rotation: Float, label: String, onFire: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fire by rememberUpdatedState(onFire)
    var pressed by remember { mutableStateOf(false) }
    Box(
        Modifier.size(56.dp).clip(CircleShape)
            .background(if (pressed) colors.primaryContainer else colors.surfaceContainerHigh)
            .repeatingPress(label, true, { pressed = it }) { fire() },
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), null, Modifier.size(26.dp).rotate(rotation), tint = colors.onSurface)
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
        val highlight = colors.primary.copy(alpha = 0.16f)
        Canvas(Modifier.size(side)) {
            drawCircle(ring)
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
                    tint = if (pressed == key) colors.primary else colors.onSurface,
                    modifier = Modifier.size(28.dp).rotate(rot)
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = colors.primary,
            modifier = Modifier
                .size(side * 0.36f)
                .scale(okScale)
                .clip(CircleShape)
                .repeatingPress("OK", false, { down ->
                    pressed = if (down) "ENTER" else if (pressed == "ENTER") null else pressed
                }) { tap(); send("ENTER") }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("OK", color = colors.onPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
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
            .clip(RoundedCornerShape(32.dp))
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
        shape = RoundedCornerShape(32.dp),
        color = colors.surfaceContainerHigh
    ) {
        Box(Modifier.fillMaxSize()) {
            val dot = colors.primary.copy(alpha = 0.25f)
            Canvas(Modifier.fillMaxSize()) { touch?.let { drawCircle(dot, radius = 30.dp.toPx(), center = it) } }
            Column(
                Modifier.align(Alignment.Center).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(painterResource(R.drawable.km_ic_touchpad), null, tint = colors.onSurfaceVariant, modifier = Modifier.size(28.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    "Swipe to move\nTap to click", color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center
                )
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
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    FilledTonalButton(
                        onClick = { tap(); onSendKey(if (key == "OK") "ENTER" else key) },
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

// ---------------------------------------------------------------- key rows

@Composable
private fun RowScope.LabeledKey(icon: Int, label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tap = rememberTap()
    Surface(
        onClick = { tap(); onClick() },
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainerHigh,
        modifier = Modifier.weight(1f).height(72.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(painterResource(icon), null, Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MediaCard(onSendKey: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(28.dp), color = colors.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 14.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleKey(R.drawable.km_ic_rewind, "Rewind", size = 52.dp) { onSendKey("REWIND") }
            CircleKey(R.drawable.km_ic_play, "Play", size = 52.dp) { onSendKey("PLAY") }
            CircleKey(R.drawable.km_ic_pause, "Pause", size = 52.dp) { onSendKey("PAUSE") }
            CircleKey(R.drawable.km_ic_stop, "Stop", size = 52.dp) { onSendKey("STOP") }
            CircleKey(R.drawable.km_ic_ffwd, "Fast forward", size = 52.dp) { onSendKey("FASTFORWARD") }
        }
    }
}

// ---------------------------------------------------------------- favourites

private val avatarColors = listOf(
    Color(0xFF3B82F6), Color(0xFFE11D48), Color(0xFF8B5CF6), Color(0xFF10B981),
    Color(0xFFF59E0B), Color(0xFF06B6D4), Color(0xFFEC4899), Color(0xFF64748B)
)

@Composable
private fun Favourites(
    shortcuts: List<AppShortcuts.Shortcut>,
    onLaunchApp: (String) -> Unit,
    onEdit: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tap = rememberTap()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Favourites", style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = 4.dp)
            )
            CircleKey(R.drawable.km_ic_add, "Edit favourites", size = 44.dp, onClick = onEdit)
        }
        if (shortcuts.isEmpty()) {
            Surface(
                onClick = { tap(); onEdit() },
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
                            onClick = { tap(); onLaunchApp(s.id) },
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

// ---------------------------------------------------------------- "More" sheet

/** Horizontal rocker used in the sheet for brightness: − / + repeat; dragging sets a level. */
@Composable
private fun LevelRocker(
    icon: Int,
    label: String,
    value: Int?,
    modifier: Modifier,
    onStep: (Int) -> Unit,
    onCommit: (Int) -> Unit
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
                Modifier.weight(1f).fillMaxHeight().pointerInput(value) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true; dragValue = (value ?: 0).toFloat() },
                        onDragEnd = { dragging = false; onCommit(dragValue.toInt()) },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, delta ->
                            change.consume()
                            dragValue = (dragValue + delta / size.width * 100f).coerceIn(0f, 100f)
                        }
                    )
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
                    Icon(painterResource(icon), label, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                    Text(shown?.toString() ?: "–", style = MaterialTheme.typography.labelLarge)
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
private fun MoreControls(
    isScreenOff: Boolean,
    brightness: Int?,
    onSendKey: (String) -> Unit,
    onScreen: () -> Unit,
    onPicture: () -> Unit,
    onSound: () -> Unit,
    onAudio: () -> Unit,
    onMessage: () -> Unit,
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
            Triple(R.drawable.km_ic_picture, "Picture mode", onPicture),
            Triple(R.drawable.km_ic_sound, "Sound mode", onSound),
            Triple(R.drawable.km_ic_volume, "Audio output", onAudio),
            Triple(R.drawable.km_ic_screen_off, if (isScreenOff) "Screen on" else "Screen off", onScreen),
            Triple(R.drawable.km_ic_message, "Message on TV", onMessage),
            Triple(R.drawable.km_ic_dpad, "Guide", { onSendKey("GUIDE") })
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

        Text("Brightness", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LevelRocker(R.drawable.km_ic_brightness, "Brightness", brightness, Modifier.fillMaxWidth(), onBrightnessStep, onBrightnessCommit)
    }
}
