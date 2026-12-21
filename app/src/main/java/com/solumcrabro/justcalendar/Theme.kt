package com.solumcrabro.justcalendar

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class CalendarPalette(
    val isDark: Boolean,
    val windowBg: Color,
    val surfaceTop: Color,
    val surfaceBottom: Color,
    val surfaceBorder: Color,
    val surfaceTopSheen: Color,
    val cardBg: Color,
    val cardBorder: Color,
    val pillBg: Color,
    val pillBorder: Color,
    val activeFilterBg: Color,
    val activeFilterText: Color,
    val accent: Color,
    val accentGlow: Color,
    val warning: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textCompleted: Color,
    val divider: Color,
    val progressTrack: Color,
    val dotColor: Color
)

val DarkCalendarPalette = CalendarPalette(
    isDark = true,
    windowBg = Color(0xFF101012),
    surfaceTop = Color(0xFF252428),
    surfaceBottom = Color(0xFF1A191C),
    surfaceBorder = Color(0x26FFFFFF),
    surfaceTopSheen = Color(0x45FFFFFF),
    cardBg = Color(0xFF2B2A2F),
    cardBorder = Color(0x1EFFFFFF),
    pillBg = Color(0xFF2A292E),
    pillBorder = Color(0x22FFFFFF),
    activeFilterBg = Color(0xFF4C2B21),
    activeFilterText = Color(0xFFF0997B),
    accent = Color(0xFFD96846),
    accentGlow = Color(0x55D96846),
    warning = Color(0xFFF2BC2F),
    textPrimary = Color(0xFFF3F1F2),
    textSecondary = Color(0xFF918F96),
    textCompleted = Color(0xFF6E6C73),
    divider = Color(0x16FFFFFF),
    progressTrack = Color(0x1EFFFFFF),
    dotColor = Color(0xFFB5B3BA)
)

val LightCalendarPalette = CalendarPalette(
    isDark = false,
    windowBg = Color(0xFFF2EEE8),
    surfaceTop = Color(0xFFFCFBF8),
    surfaceBottom = Color(0xFFF6F3EE),
    surfaceBorder = Color(0xFFE3DDD5),
    surfaceTopSheen = Color(0xFFFFFFFF),
    cardBg = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFE6E0D8),
    pillBg = Color(0xFFFFFFFF),
    pillBorder = Color(0xFFDFD9D0),
    activeFilterBg = Color(0xFFE4E0D8),
    activeFilterText = Color(0xFF232120),
    accent = Color(0xFFCE603D),
    accentGlow = Color(0x40CE603D),
    warning = Color(0xFFE5A50A),
    textPrimary = Color(0xFF1D1C1B),
    textSecondary = Color(0xFF7B7771),
    textCompleted = Color(0xFFA09C96),
    divider = Color(0xFFE7E2DA),
    progressTrack = Color(0xFFE3DFD8),
    dotColor = Color(0xFF8C8882)
)

val LocalCalendarPalette = staticCompositionLocalOf { DarkCalendarPalette }

@Composable
fun JustCalendarTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (useDark) DarkCalendarPalette else LightCalendarPalette
    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = palette.accent,
            background = palette.windowBg,
            surface = palette.surfaceBottom,
            surfaceVariant = palette.cardBg,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.pillBorder
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            background = palette.windowBg,
            surface = palette.surfaceBottom,
            surfaceVariant = palette.cardBg,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.pillBorder
        )
    }

    CompositionLocalProvider(LocalCalendarPalette provides palette) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}
