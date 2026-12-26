package com.solumcrabro.justcalendar

import androidx.compose.ui.graphics.Color

enum class AccentPreset(
    val key: String,
    val label: String,
    val darkColorHex: Long,
    val lightColorHex: Long,
    val darkPillBgHex: Long,
    val darkPillTextHex: Long
) {
    TERRACOTTA("terracotta", "Терракота", 0xFFD96846, 0xFFCE603D, 0xFF4C2B21, 0xFFF0997B),
    OCEAN("ocean", "Синий", 0xFF4A90E2, 0xFF3378C8, 0xFF1E3654, 0xFF8EC0FA),
    EMERALD("emerald", "Изумруд", 0xFF34B37E, 0xFF239666, 0xFF1A4032, 0xFF7BE0B4),
    VIOLET("violet", "Фиолетовый", 0xFF9B6BFF, 0xFF7E4FE0, 0xFF342454, 0xFFC8ACFF),
    AMBER("amber", "Янтарь", 0xFFE5A024, 0xFFC8840E, 0xFF4B3716, 0xFFF5C96B),
    CRIMSON("crimson", "Малиновый", 0xFFE0557A, 0xFFC43D62, 0xFF4B2030, 0xFFF595B0),
    TEAL("teal", "Бирюзовый", 0xFF2FB8C6, 0xFF1D9BA8, 0xFF183D42, 0xFF7CE0EA);

    val darkColor: Color get() = Color(darkColorHex)
    val lightColor: Color get() = Color(lightColorHex)
    val darkPillBg: Color get() = Color(darkPillBgHex)
    val darkPillText: Color get() = Color(darkPillTextHex)

    companion object {
        fun fromKey(key: String?): AccentPreset =
            entries.firstOrNull { it.key == key } ?: TERRACOTTA
    }
}

enum class WidgetDaysMode(val key: String, val label: String) {
    AUTO("auto", "Авто"),
    DAYS_5("5", "5 дней"),
    DAYS_7("7", "7 дней"),
    DAYS_14("14", "2 недели"),
    MONTH("month", "Месяц");

    companion object {
        fun fromKey(key: String?): WidgetDaysMode =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

enum class WidgetFontScale(val key: String, val label: String, val factor: Float) {
    COMPACT("compact", "Компактный", 0.88f),
    NORMAL("normal", "Обычный", 1.0f),
    LARGE("large", "Крупный", 1.15f);

    companion object {
        fun fromKey(key: String?): WidgetFontScale =
            entries.firstOrNull { it.key == key } ?: NORMAL
    }
}

enum class HolidayRegion(val key: String, val label: String) {
    AUTO("auto", "Авто"),
    BY("BY", "Беларусь"),
    RU("RU", "Россия");

    companion object {
        fun fromKey(key: String?): HolidayRegion =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accent: AccentPreset = AccentPreset.TERRACOTTA,
    val widgetDaysMode: WidgetDaysMode = WidgetDaysMode.AUTO,
    val widgetFontScale: WidgetFontScale = WidgetFontScale.NORMAL,
    val showHolidays: Boolean = false,
    val holidayRegion: HolidayRegion = HolidayRegion.AUTO,
    val readDeviceCalendar: Boolean = false,
    val exportToDeviceCalendar: Boolean = false,
    val exportCalendarId: Long = -1L
)
