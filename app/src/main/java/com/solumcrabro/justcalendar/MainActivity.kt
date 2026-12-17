package com.solumcrabro.justcalendar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Bg = Color(0xFF171719)
private val Panel = Color(0xFF242326)
private val Accent = Color(0xFFE47B5C)
private val Muted = Color(0xFF929095)
private val MainText = Color(0xFFF2EFF0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CalendarScreen() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var notes by remember { mutableStateOf(NoteStore.load(context)) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var showAdd by remember { mutableStateOf(false) }
    var newText by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("Личное") }
    var filter by remember { mutableStateOf("Все") }

    val dayNotes = notes.filter { it.date == selected.toString() }
    val doneCount = dayNotes.count { it.done }
    val monthTitle = month.atDay(1).format(
        DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))
    ).uppercase(Locale("ru"))

    fun persist(updated: List<Note>) {
        notes = updated
        NoteStore.save(context, updated)
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent, background = Bg, surface = Panel,
            onBackground = MainText, onSurface = MainText
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 22.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("JUST", color = Accent, fontSize = 13.sp)
                    Spacer(Modifier.width(8.dp))
                    Text("CALENDAR", color = MainText, fontSize = 13.sp)
                    Spacer(Modifier.weight(1f))
                    Text(selected.format(DateTimeFormatter.ofPattern("d MMM", Locale("ru"))),
                        color = Muted, fontSize = 13.sp)
                }
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(monthTitle, color = MainText, fontSize = 22.sp,
                        modifier = Modifier.weight(1f))
                    IconButton(onClick = { month = month.minusMonths(1) }) {
                        Icon(Icons.Default.ArrowBackIosNew, null, tint = Muted)
                    }
                    IconButton(onClick = { month = month.plusMonths(1) }) {
                        Icon(Icons.Default.ArrowForwardIos, null, tint = Muted)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth()) {
                    listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach {
                        Text(it, Modifier.weight(1f), color = Muted,
                            fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                Spacer(Modifier.height(8.dp))
                val first = month.atDay(1)
                val offset = first.dayOfWeek.value - 1
                val count = month.lengthOfMonth()
                val rows = (offset + count + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(rows) { week ->
                        Row(Modifier.fillMaxWidth()) {
                            repeat(7) { col ->
                                val day = week * 7 + col - offset + 1
                                Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp)) {
                                    if (day in 1..count) {
                                        val date = month.atDay(day)
                                        val hasNotes = notes.any { it.date == date.toString() }
                                        val isSelected = date == selected
                                        Column(
                                            Modifier.fillMaxSize()
                                                .background(if (isSelected) Accent else Color.Transparent,
                                                    RoundedCornerShape(12.dp))
                                                .clickable { selected = date },
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text("$day", color = if (isSelected) Color.White else MainText,
                                                fontSize = 16.sp)
                                            Spacer(Modifier.height(3.dp))
                                            Box(Modifier.size(5.dp).background(
                                                if (hasNotes) Accent else Color.Transparent, CircleShape
                                            ))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ЗАМЕТКИ И ДЕЛА", color = MainText, fontSize = 17.sp,
                        modifier = Modifier.weight(1f))
                    Text("${dayNotes.count { it.done }}/${dayNotes.size}",
                        color = Accent, fontSize = 13.sp)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Все", "Работа", "Личное").forEach { label ->
                        FilterChip(
                            selected = filter == label,
                            onClick = { filter = label },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Accent.copy(alpha = .22f),
                                selectedLabelColor = Accent
                            )
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                val visibleNotes = dayNotes.filter {
                    filter == "Все" || it.category == filter
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(visibleNotes, key = { it.id }) { note ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                persist(notes.map { if (it.id == note.id) it.copy(done = !it.done) else it })
                            }) {
                                Icon(Icons.Default.Check, null,
                                    tint = if (note.done) Accent else Muted)
                            }
                            Text(note.text, Modifier.weight(1f),
                                color = if (note.done) Muted else MainText,
                                textDecoration = if (note.done) TextDecoration.LineThrough else TextDecoration.None,
                                fontSize = 15.sp)
                            IconButton(onClick = { persist(notes.filterNot { it.id == note.id }) }) {
                                Icon(Icons.Default.Delete, null, tint = Muted)
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = .08f))
                    }
                }
                val progress = if (dayNotes.isEmpty()) 0f else doneCount.toFloat() / dayNotes.size
                Text("ПРОГРЕСС ДНЯ  •  $doneCount ИЗ ${dayNotes.size}",
                    color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(7.dp))
                LinearProgressIndicator(
                    progress = { progress }, modifier = Modifier.fillMaxWidth().height(5.dp),
                    color = Accent, trackColor = Color.White.copy(alpha = .10f)
                )
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = { newText = ""; newCategory = "Личное"; showAdd = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Accent.copy(alpha = .20f), contentColor = Accent
                    )
                ) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Новая заметка")
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Новая заметка") },
            text = {
                Column {
                    OutlinedTextField(
                        value = newText, onValueChange = { newText = it },
                        label = { Text("Текст заметки") },
                        placeholder = { Text("Например: позвонить в сервис") }
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Работа", "Личное").forEach { category ->
                            FilterChip(
                                selected = newCategory == category,
                                onClick = { newCategory = category },
                                label = { Text(category) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Дата: ${selected.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru")))}",
                        color = Muted, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newText.isNotBlank()) {
                        val updated = notes + Note(
                            id = System.currentTimeMillis(),
                            date = selected.toString(),
                            text = newText.trim(),
                            category = newCategory
                        )
                        notes = updated
                        NoteStore.save(context, updated)
                    }
                    showAdd = false
                }) { Text("Добавить", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("Отмена") }
            }
        )
    }
}
