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

fun darkCalendarPalette(accent: AccentPreset = AccentPreset.TERRACOTTA): CalendarPalette =
    CalendarPalette(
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
        activeFilterBg = accent.darkPillBg,
        activeFilterText = accent.darkPillText,
        accent = accent.darkColor,
        accentGlow = accent.darkColor.copy(alpha = 0.35f),
        warning = Color(0xFFF2BC2F),
        textPrimary = Color(0xFFF3F1F2),
        textSecondary = Color(0xFF918F96),
        textCompleted = Color(0xFF6E6C73),
        divider = Color(0x16FFFFFF),
        progressTrack = Color(0x1EFFFFFF),
        dotColor = Color(0xFFB5B3BA)
    )

fun lightCalendarPalette(accent: AccentPreset = AccentPreset.TERRACOTTA): CalendarPalette =
    CalendarPalette(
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
        activeFilterBg = accent.lightColor.copy(alpha = 0.16f),
        activeFilterText = accent.lightColor,
        accent = accent.lightColor,
        accentGlow = accent.lightColor.copy(alpha = 0.28f),
        warning = Color(0xFFE5A50A),
        textPrimary = Color(0xFF1D1C1B),
        textSecondary = Color(0xFF7B7771),
        textCompleted = Color(0xFFA09C96),
        divider = Color(0xFFE7E2DA),
        progressTrack = Color(0xFFE3DFD8),
        dotColor = Color(0xFF8C8882)
    )

val LocalCalendarPalette = staticCompositionLocalOf { darkCalendarPalette() }

@Composable
fun JustCalendarTheme(
    themeMode: ThemeMode,
    accent: AccentPreset = AccentPreset.TERRACOTTA,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (useDark) darkCalendarPalette(accent) else lightCalendarPalette(accent)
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
