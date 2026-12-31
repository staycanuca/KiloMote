package com.kilomote.desktop.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Palette shared with the Android app's dark remote theme. */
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
    val danger = Color(0xFFF2B8B5)
}

fun korColorScheme(light: Boolean): ColorScheme = if (!light) {
    darkColorScheme(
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
        error = BrandColors.danger
    )
} else {
    lightColorScheme(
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
        error = Color(0xFFB3261E)
    )
}

@Composable
fun KiloMoteTheme(light: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = korColorScheme(light), content = content)
}
