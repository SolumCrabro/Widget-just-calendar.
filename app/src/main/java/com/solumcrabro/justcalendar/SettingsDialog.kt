package com.solumcrabro.justcalendar

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsDialog(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalCalendarPalette.current
    val detectedRegion = remember { HolidayProvider.detectRegion() }
    var writableCalendars by remember { mutableStateOf<List<DeviceCalendarInfo>>(emptyList()) }
    var pendingAction by remember { mutableStateOf<String?>(null) }

    fun refreshCalendars() {
        writableCalendars = DeviceCalendarSync.listWritableCalendars(context)
    }

    LaunchedEffect(settings.readDeviceCalendar, settings.exportToDeviceCalendar) {
        if (DeviceCalendarSync.hasReadPermission(context)) {
            refreshCalendars()
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val readOk = grants[Manifest.permission.READ_CALENDAR] == true ||
            DeviceCalendarSync.hasReadPermission(context)
        val writeOk = grants[Manifest.permission.WRITE_CALENDAR] == true ||
            DeviceCalendarSync.hasWritePermission(context)

        when (pendingAction) {
            "read" -> {
                if (readOk) {
                    refreshCalendars()
                    onUpdateSettings(settings.copy(readDeviceCalendar = true))
                } else {
                    Toast.makeText(context, "Нет доступа к чтению календаря", Toast.LENGTH_SHORT).show()
                }
            }

            "export" -> {
                if (readOk && writeOk) {
                    val cals = DeviceCalendarSync.listWritableCalendars(context)
                    writableCalendars = cals
                    val defaultId = settings.exportCalendarId.takeIf { id -> cals.any { it.id == id } }
                        ?: cals.firstOrNull { it.isPrimary }?.id
                        ?: cals.firstOrNull()?.id
                        ?: -1L
                    onUpdateSettings(
                        settings.copy(
                            exportToDeviceCalendar = true,
                            exportCalendarId = defaultId
                        )
                    )
                } else {
                    Toast.makeText(context, "Нет доступа к записи в календарь", Toast.LENGTH_SHORT).show()
                }
            }
        }
        pendingAction = null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceTop,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        title = {
            Text(
                text = "Настройки",
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SectionLabel("Тема")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        OptionPill(
                            label = mode.label,
                            selected = settings.themeMode == mode,
                            onClick = { onUpdateSettings(settings.copy(themeMode = mode)) }
                        )
                    }
                }

                SectionLabel("Цвет акцента · ${settings.accent.label}")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AccentPreset.entries.forEach { preset ->
                        val selected = settings.accent == preset
                        val swatchColor = if (palette.isDark) preset.darkColor else preset.lightColor
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .then(
                                    if (selected) {
                                        Modifier.border(2.dp, palette.textPrimary, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onUpdateSettings(settings.copy(accent = preset)) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = preset.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                SectionLabel("Виджет · отображение дней")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WidgetDaysMode.entries.forEach { mode ->
                        OptionPill(
                            label = mode.label,
                            selected = settings.widgetDaysMode == mode,
                            onClick = { onUpdateSettings(settings.copy(widgetDaysMode = mode)) }
                        )
                    }
                }
                Text(
                    text = "«Авто» подбирает режим под размер виджета. Выберите вручную под вашу сетку рабочего стола.",
                    color = palette.textSecondary,
                    fontSize = 11.sp
                )

                SectionLabel("Виджет · размер шрифта")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WidgetFontScale.entries.forEach { scale ->
                        OptionPill(
                            label = scale.label,
                            selected = settings.widgetFontScale == scale,
                            onClick = { onUpdateSettings(settings.copy(widgetFontScale = scale)) }
                        )
                    }
                }

                HorizontalDivider(color = palette.divider)

                SectionLabel("Государственные праздники")
                ToggleRow(
                    title = "Показывать госпраздники",
                    subtitle = "Подсветка дат и названия в списке дня",
                    checked = settings.showHolidays,
                    onCheckedChange = { enabled ->
                        onUpdateSettings(settings.copy(showHolidays = enabled))
                    }
                )
                if (settings.showHolidays) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HolidayRegion.entries.forEach { region ->
                            val label = if (region == HolidayRegion.AUTO) {
                                "Авто (${detectedRegion.label})"
                            } else {
                                region.label
                            }
                            OptionPill(
                                label = label,
                                selected = settings.holidayRegion == region,
                                onClick = { onUpdateSettings(settings.copy(holidayRegion = region)) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                SectionLabel("Системный календарь телефона")
                ToggleRow(
                    title = "Показывать события календаря",
                    subtitle = "События и подписки с телефона в списке дня",
                    checked = settings.readDeviceCalendar,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            onUpdateSettings(settings.copy(readDeviceCalendar = false))
                        } else if (DeviceCalendarSync.hasReadPermission(context)) {
                            refreshCalendars()
                            onUpdateSettings(settings.copy(readDeviceCalendar = true))
                        } else {
                            pendingAction = "read"
                            calendarPermissionLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR))
                        }
                    }
                )

                ToggleRow(
                    title = "Дублировать заметки в календарь",
                    subtitle = "Сохранять и обновлять заметки в выбранном календаре",
                    checked = settings.exportToDeviceCalendar,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            onUpdateSettings(settings.copy(exportToDeviceCalendar = false))
                        } else if (
                            DeviceCalendarSync.hasReadPermission(context) &&
                            DeviceCalendarSync.hasWritePermission(context)
                        ) {
                            val cals = DeviceCalendarSync.listWritableCalendars(context)
                            writableCalendars = cals
                            val defaultId = settings.exportCalendarId.takeIf { id -> cals.any { it.id == id } }
                                ?: cals.firstOrNull { it.isPrimary }?.id
                                ?: cals.firstOrNull()?.id
                                ?: -1L
                            onUpdateSettings(
                                settings.copy(
                                    exportToDeviceCalendar = true,
                                    exportCalendarId = defaultId
                                )
                            )
                        } else {
                            pendingAction = "export"
                            calendarPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_CALENDAR,
                                    Manifest.permission.WRITE_CALENDAR
                                )
                            )
                        }
                    }
                )

                if (settings.exportToDeviceCalendar) {
                    if (writableCalendars.isEmpty()) {
                        Text(
                            text = "Доступные для записи календари не найдены.",
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            writableCalendars.forEach { cal ->
                                val selected = settings.exportCalendarId == cal.id
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) palette.activeFilterBg else palette.cardBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) palette.accent else palette.cardBorder
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onUpdateSettings(settings.copy(exportCalendarId = cal.id))
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cal.displayName,
                                                color = palette.textPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                            if (cal.accountName.isNotBlank()) {
                                                Text(
                                                    text = cal.accountName,
                                                    color = palette.textSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                        if (selected) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val hasValidExportCalendar = writableCalendars.any { it.id == settings.exportCalendarId }
                        if (hasValidExportCalendar) {
                            OutlinedButton(
                                onClick = {
                                    val count = NoteStore.exportAllNotesToDeviceCalendar(
                                        context,
                                        settings.exportCalendarId
                                    )
                                    Toast.makeText(
                                        context,
                                        "Синхронизировано заметок: $count",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Синхронизировать существующие заметки", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Готово", color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalCalendarPalette.current
    Text(
        text = text,
        color = palette.textSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun OptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalCalendarPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) palette.activeFilterBg else Color.Transparent,
        border = if (selected) null else BorderStroke(1.dp, palette.pillBorder),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            color = if (selected) palette.activeFilterText else palette.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalCalendarPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = palette.textPrimary, fontSize = 13.sp)
            Spacer(Modifier.height(2.dp))
            Text(text = subtitle, color = palette.textSecondary, fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.accent
            )
        )
    }
}
