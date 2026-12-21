package com.solumcrabro.justcalendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorDialog(
    selectedDate: LocalDate,
    initialNote: Note?,
    prefilledText: String = "",
    onRequestNotificationPermission: () -> Unit,
    onSave: (Note) -> Unit,
    onDelete: ((Note) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalCalendarPalette.current
    val ruLocale = remember { Locale("ru") }
    var text by remember(initialNote, prefilledText) {
        mutableStateOf(initialNote?.text ?: prefilledText)
    }
    var category by remember(initialNote) {
        mutableStateOf(initialNote?.category ?: Note.CATEGORY_PERSONAL)
    }
    var isImportant by remember(initialNote) {
        mutableStateOf(initialNote?.isImportant ?: false)
    }
    var timeText by remember(initialNote) {
        mutableStateOf(initialNote?.time)
    }
    var reminderEnabled by remember(initialNote) {
        mutableStateOf(initialNote?.reminderEnabled ?: false)
    }
    var showTimePicker by remember { mutableStateOf(false) }

    val dateLabel = remember(selectedDate, initialNote) {
        val date = initialNote?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: selectedDate
        date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", ruLocale))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceTop,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialNote == null) "Новая заметка" else "Редактировать",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (initialNote != null && onDelete != null) {
                    IconButton(
                        onClick = {
                            onDelete(initialNote)
                            onDismiss()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Удалить",
                            tint = palette.textSecondary
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Текст заметки") },
                    placeholder = { Text("Например: сдать проект до 18:00") },
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Note.CATEGORY_WORK, Note.CATEGORY_PERSONAL).forEach { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(item) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.activeFilterBg,
                                selectedLabelColor = palette.activeFilterText
                            )
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.cardBg,
                    border = BorderStroke(
                        1.dp,
                        if (isImportant) palette.accent.copy(alpha = 0.6f) else palette.cardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isImportant = !isImportant }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (isImportant) palette.warning else palette.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Важное дело",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = isImportant,
                            onCheckedChange = { isImportant = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = palette.accent
                            )
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.cardBg,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimePicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = if (timeText != null) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (timeText != null) "Время: $timeText" else "Указать время",
                            color = if (timeText != null) palette.textPrimary else palette.textSecondary,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (timeText != null) {
                            IconButton(
                                onClick = {
                                    timeText = null
                                    reminderEnabled = false
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Очистить время",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (timeText != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.cardBg,
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = !reminderEnabled
                                reminderEnabled = next
                                if (next) onRequestNotificationPermission()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = if (reminderEnabled) palette.accent else palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Напомнить в $timeText",
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = reminderEnabled,
                                onCheckedChange = {
                                    reminderEnabled = it
                                    if (it) onRequestNotificationPermission()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = palette.accent
                                )
                            )
                        }
                    }
                }

                Text(
                    text = "Дата: $dateLabel",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = text.trim()
                    if (trimmed.isNotEmpty()) {
                        val saved = if (initialNote != null) {
                            initialNote.copy(
                                text = trimmed,
                                category = category,
                                time = timeText,
                                isImportant = isImportant,
                                reminderEnabled = reminderEnabled && timeText != null
                            )
                        } else {
                            Note(
                                id = System.currentTimeMillis(),
                                date = selectedDate.toString(),
                                text = trimmed,
                                done = false,
                                category = category,
                                time = timeText,
                                isImportant = isImportant,
                                reminderEnabled = reminderEnabled && timeText != null
                            )
                        }
                        onSave(saved)
                        onDismiss()
                    }
                }
            ) {
                Text(
                    text = if (initialNote == null) "Добавить" else "Сохранить",
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = palette.textSecondary)
            }
        }
    )

    if (showTimePicker) {
        val parsed = remember(timeText) {
            timeText?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
                ?: LocalTime.now().plusHours(1).withMinute(0)
        }
        val state = rememberTimePickerState(
            initialHour = parsed.hour,
            initialMinute = parsed.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = palette.surfaceTop,
            title = { Text("Выберите время", color = palette.textPrimary, fontSize = 17.sp) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(4.dp))
                    TimePicker(state = state)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    timeText = String.format(Locale.US, "%02d:%02d", state.hour, state.minute)
                    showTimePicker = false
                }) {
                    Text("Готово", color = palette.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Отмена", color = palette.textSecondary)
                }
            }
        )
    }
}
