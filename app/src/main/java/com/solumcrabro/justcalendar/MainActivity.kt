package com.solumcrabro.justcalendar

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class LaunchRequest(
    val id: Int = 0,
    val date: LocalDate? = null,
    val openAdd: Boolean = false,
    val openVoice: Boolean = false
)

class MainActivity : ComponentActivity() {
    private val launchRequestState = mutableStateOf(LaunchRequest())
    private var requestCounter = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderScheduler.ensureChannel(this)
        ReminderScheduler.rescheduleAll(this)
        handleIncomingIntent(intent)
        setContent {
            val settings by NoteStore.observeSettings(this)
                .collectAsState(initial = NoteStore.loadSettings(this))
            JustCalendarTheme(
                themeMode = settings.themeMode,
                accent = settings.accent
            ) {
                CalendarScreen(
                    settings = settings,
                    launchRequest = launchRequestState.value,
                    onUpdateSettings = { updated -> NoteStore.saveSettings(this, updated) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val rawDate = intent.getStringExtra(EXTRA_DATE)
        val parsedDate = rawDate?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }?.takeIf { it.year in 1900..2100 }
        val openAdd = intent.getBooleanExtra(EXTRA_OPEN_ADD, false)
        val openVoice = intent.getBooleanExtra(EXTRA_OPEN_VOICE, false)
        if (parsedDate != null || openAdd || openVoice) {
            requestCounter += 1
            launchRequestState.value = LaunchRequest(
                id = requestCounter,
                date = parsedDate,
                openAdd = openAdd,
                openVoice = openVoice
            )
            intent.removeExtra(EXTRA_OPEN_ADD)
            intent.removeExtra(EXTRA_OPEN_VOICE)
        }
    }

    companion object {
        const val EXTRA_DATE = "extra_date"
        const val EXTRA_OPEN_ADD = "extra_open_add"
        const val EXTRA_OPEN_VOICE = "extra_open_voice"
    }
}

@Composable
private fun CalendarScreen(
    settings: AppSettings,
    launchRequest: LaunchRequest,
    onUpdateSettings: (AppSettings) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalCalendarPalette.current
    val ruLocale = remember { Locale("ru") }

    val notes by NoteStore.observeNotes(context).collectAsState(initial = NoteStore.load(context))
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var filter by remember { mutableStateOf(Note.CATEGORY_ALL) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var showEditor by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<Note?>(null) }
    var prefilledVoiceText by remember { mutableStateOf("") }
    var handledRequestId by remember { mutableIntStateOf(0) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                editingNote = null
                prefilledVoiceText = spoken
                showEditor = true
            }
        }
    }

    fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Продиктуйте заметку")
        }
        runCatching {
            voiceLauncher.launch(intent)
        }.onFailure {
            Toast.makeText(context, "Голосовой ввод недоступен на устройстве", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(launchRequest.id) {
        if (launchRequest.id > handledRequestId) {
            handledRequestId = launchRequest.id
            launchRequest.date?.let { date ->
                selectedDate = date
                currentMonth = YearMonth.from(date)
            }
            if (launchRequest.openVoice) {
                startVoiceInput()
            } else if (launchRequest.openAdd) {
                editingNote = null
                prefilledVoiceText = ""
                showEditor = true
            }
        }
    }

    val monthHolidays = remember(currentMonth, settings.showHolidays, settings.holidayRegion) {
        if (settings.showHolidays) {
            HolidayProvider.holidaysForMonth(currentMonth, settings.holidayRegion)
        } else {
            emptyMap()
        }
    }

    val exportedEventIds = remember(notes) {
        notes.mapNotNull { it.calendarEventId }.toSet()
    }

    var calendarRefreshTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                calendarRefreshTick += 1
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val monthDeviceEvents = remember(
        currentMonth,
        settings.readDeviceCalendar,
        exportedEventIds,
        calendarRefreshTick
    ) {
        if (settings.readDeviceCalendar && DeviceCalendarSync.hasReadPermission(context)) {
            DeviceCalendarSync.loadEventsInRange(
                context = context,
                start = currentMonth.atDay(1),
                end = currentMonth.atEndOfMonth(),
                excludeEventIds = exportedEventIds
            )
        } else {
            emptyList()
        }
    }

    val selectedHolidays = remember(selectedDate, settings.showHolidays, settings.holidayRegion) {
        if (settings.showHolidays) {
            HolidayProvider.holidaysForDate(selectedDate, settings.holidayRegion)
        } else {
            emptyList()
        }
    }

    val selectedDeviceEvents = remember(monthDeviceEvents, selectedDate, searchVisible, searchQuery) {
        val dayEvents = monthDeviceEvents.filter { it.date == selectedDate }
        if (searchVisible && searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase(ruLocale)
            dayEvents.filter { it.title.lowercase(ruLocale).contains(q) }
        } else {
            dayEvents
        }
    }

    val dayNotes = remember(notes, selectedDate) {
        notes.filter { it.date == selectedDate.toString() }
    }
    val doneCount = remember(dayNotes) { dayNotes.count { it.done } }
    val visibleNotes = remember(dayNotes, filter, searchQuery, searchVisible) {
        val byCategory = dayNotes.filter {
            filter == Note.CATEGORY_ALL || it.category == filter
        }
        val byQuery = if (searchVisible && searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase(ruLocale)
            byCategory.filter {
                it.text.lowercase(ruLocale).contains(q) ||
                    (it.time?.contains(q) == true)
            }
        } else {
            byCategory
        }
        Note.sortForDisplay(byQuery)
    }

    val datesWithContent = remember(notes, monthDeviceEvents) {
        buildSet {
            notes.forEach { add(it.date) }
            monthDeviceEvents.forEach { add(it.date.toString()) }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = palette.windowBg
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            val isLandscape = maxWidth >= 600.dp
            val isCompactWidth = maxWidth < 400.dp
            val panelShape = RoundedCornerShape(24.dp)
            val panelBrush = Brush.verticalGradient(
                listOf(palette.surfaceTop, palette.surfaceBottom)
            )
            val borderBrush = Brush.verticalGradient(
                listOf(palette.surfaceTopSheen, palette.surfaceBorder, palette.surfaceBorder)
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(
                        elevation = if (palette.isDark) 18.dp else 10.dp,
                        shape = panelShape,
                        ambientColor = Color.Black.copy(alpha = 0.45f),
                        spotColor = Color.Black.copy(alpha = 0.45f)
                    )
                    .clip(panelShape)
                    .background(panelBrush)
                    .border(1.dp, borderBrush, panelShape)
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                if (isLandscape) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        CalendarPanel(
                            modifier = Modifier
                                .weight(0.45f)
                                .fillMaxHeight()
                                .padding(end = 16.dp),
                            currentMonth = currentMonth,
                            selectedDate = selectedDate,
                            datesWithContent = datesWithContent,
                            holidayDates = monthHolidays.keys,
                            doneCount = doneCount,
                            totalCount = dayNotes.size,
                            onPrevMonth = { currentMonth = currentMonth.minusMonths(1) },
                            onNextMonth = { currentMonth = currentMonth.plusMonths(1) },
                            onSelectDate = { date ->
                                selectedDate = date
                                NoteStore.saveWidgetDate(context, date)
                                CalendarWidgetProvider.updateAll(context)
                            },
                            onJumpToday = {
                                val today = LocalDate.now()
                                selectedDate = today
                                currentMonth = YearMonth.from(today)
                                NoteStore.saveWidgetDate(context, today)
                                CalendarWidgetProvider.updateAll(context)
                            },
                            onOpenSettings = { showSettings = true }
                        )

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(palette.divider)
                        )

                        NotesPanel(
                            modifier = Modifier
                                .weight(0.55f)
                                .fillMaxHeight()
                                .padding(start = 16.dp),
                            selectedDate = selectedDate,
                            notes = visibleNotes,
                            holidays = selectedHolidays,
                            deviceEvents = selectedDeviceEvents,
                            filter = filter,
                            searchVisible = searchVisible,
                            searchQuery = searchQuery,
                            compactAddLabel = false,
                            onFilterChange = { filter = it },
                            onToggleSearch = {
                                searchVisible = !searchVisible
                                if (!searchVisible) searchQuery = ""
                            },
                            onSearchQueryChange = { searchQuery = it },
                            onToggleDone = { note -> NoteStore.toggleDone(context, note.id) },
                            onEditNote = { note ->
                                editingNote = note
                                prefilledVoiceText = ""
                                showEditor = true
                            },
                            onAddNote = {
                                editingNote = null
                                prefilledVoiceText = ""
                                showEditor = true
                            },
                            onVoiceInput = { startVoiceInput() }
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        CalendarPanel(
                            modifier = Modifier.fillMaxWidth(),
                            currentMonth = currentMonth,
                            selectedDate = selectedDate,
                            datesWithContent = datesWithContent,
                            holidayDates = monthHolidays.keys,
                            doneCount = doneCount,
                            totalCount = dayNotes.size,
                            onPrevMonth = { currentMonth = currentMonth.minusMonths(1) },
                            onNextMonth = { currentMonth = currentMonth.plusMonths(1) },
                            onSelectDate = { date ->
                                selectedDate = date
                                NoteStore.saveWidgetDate(context, date)
                                CalendarWidgetProvider.updateAll(context)
                            },
                            onJumpToday = {
                                val today = LocalDate.now()
                                selectedDate = today
                                currentMonth = YearMonth.from(today)
                                NoteStore.saveWidgetDate(context, today)
                                CalendarWidgetProvider.updateAll(context)
                            },
                            onOpenSettings = { showSettings = true }
                        )

                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(Modifier.height(14.dp))

                        NotesPanel(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            selectedDate = selectedDate,
                            notes = visibleNotes,
                            holidays = selectedHolidays,
                            deviceEvents = selectedDeviceEvents,
                            filter = filter,
                            searchVisible = searchVisible,
                            searchQuery = searchQuery,
                            compactAddLabel = isCompactWidth,
                            onFilterChange = { filter = it },
                            onToggleSearch = {
                                searchVisible = !searchVisible
                                if (!searchVisible) searchQuery = ""
                            },
                            onSearchQueryChange = { searchQuery = it },
                            onToggleDone = { note -> NoteStore.toggleDone(context, note.id) },
                            onEditNote = { note ->
                                editingNote = note
                                prefilledVoiceText = ""
                                showEditor = true
                            },
                            onAddNote = {
                                editingNote = null
                                prefilledVoiceText = ""
                                showEditor = true
                            },
                            onVoiceInput = { startVoiceInput() }
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        NoteEditorDialog(
            selectedDate = selectedDate,
            initialNote = editingNote,
            prefilledText = prefilledVoiceText,
            onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() },
            onSave = { saved -> NoteStore.upsertNote(context, saved) },
            onDelete = { toDelete -> NoteStore.deleteNote(context, toDelete.id) },
            onDismiss = {
                showEditor = false
                editingNote = null
                prefilledVoiceText = ""
            }
        )
    }

    if (showSettings) {
        SettingsDialog(
            settings = settings,
            onUpdateSettings = onUpdateSettings,
            onDismiss = { showSettings = false }
        )
    }
}

@Composable
private fun CalendarPanel(
    modifier: Modifier,
    currentMonth: YearMonth,
    selectedDate: LocalDate,
    datesWithContent: Set<String>,
    holidayDates: Set<LocalDate>,
    doneCount: Int,
    totalCount: Int,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onJumpToday: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalCalendarPalette.current
    val ruLocale = remember { Locale("ru") }
    val today = remember { LocalDate.now() }

    val monthTitle = remember(currentMonth) {
        currentMonth.atDay(1)
            .format(DateTimeFormatter.ofPattern("LLLL yyyy", ruLocale))
            .uppercase(ruLocale)
    }
    val selectedDayPill = remember(selectedDate) {
        val raw = selectedDate.format(DateTimeFormatter.ofPattern("EEEE, d", ruLocale))
        raw.replaceFirstChar { it.titlecase(ruLocale) }
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = monthTitle,
                color = palette.textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            IconButton(onClick = onPrevMonth, modifier = Modifier.size(30.dp)) {
                Icon(
                    Icons.Rounded.ChevronLeft,
                    contentDescription = "Предыдущий месяц",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onNextMonth, modifier = Modifier.size(30.dp)) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = "Следующий месяц",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.width(4.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.pillBg,
                border = BorderStroke(1.dp, palette.pillBorder),
                modifier = Modifier.clickable { onJumpToday() }
            ) {
                Text(
                    text = selectedDayPill,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }

            Spacer(Modifier.width(4.dp))

            IconButton(onClick = onOpenSettings, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Настройки",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { dayName ->
                Text(
                    text = dayName,
                    modifier = Modifier.weight(1f),
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        val firstDay = currentMonth.atDay(1)
        val offset = firstDay.dayOfWeek.value - 1
        val daysInMonth = currentMonth.lengthOfMonth()
        val rows = (offset + daysInMonth + 6) / 7

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(rows) { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    repeat(7) { col ->
                        val day = week * 7 + col - offset + 1
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .padding(horizontal = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (day in 1..daysInMonth) {
                                val date = currentMonth.atDay(day)
                                val isSelected = date == selectedDate
                                val isToday = date == today
                                val isHoliday = date in holidayDates
                                val hasNotes = datesWithContent.contains(date.toString())
                                val cellShape = RoundedCornerShape(10.dp)

                                Column(
                                    modifier = Modifier
                                        .size(width = 38.dp, height = 40.dp)
                                        .then(
                                            if (isSelected) {
                                                Modifier
                                                    .shadow(
                                                        elevation = 8.dp,
                                                        shape = cellShape,
                                                        ambientColor = palette.accent,
                                                        spotColor = palette.accent
                                                    )
                                                    .clip(cellShape)
                                                    .background(palette.accent)
                                            } else if (isToday) {
                                                Modifier
                                                    .clip(cellShape)
                                                    .border(
                                                        1.dp,
                                                        palette.accent.copy(alpha = 0.55f),
                                                        cellShape
                                                    )
                                            } else {
                                                Modifier.clip(cellShape)
                                            }
                                        )
                                        .clickable { onSelectDate(date) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "$day",
                                        color = when {
                                            isSelected -> Color.White
                                            isHoliday -> palette.accent
                                            else -> palette.textPrimary
                                        },
                                        fontSize = 15.sp,
                                        fontWeight = if (isSelected || isToday || isHoliday) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    (hasNotes || isHoliday) && isSelected -> Color.White
                                                    isHoliday -> palette.accent
                                                    hasNotes -> palette.dotColor
                                                    else -> Color.Transparent
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        val progress = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount
        val percent = (progress * 100).toInt()

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Прогресс дня · $doneCount из $totalCount ${pluralTasks(totalCount)}",
                color = palette.textSecondary,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = palette.pillBg,
                border = BorderStroke(1.dp, palette.pillBorder)
            ) {
                Text(
                    text = "$percent%",
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(palette.progressTrack)
        ) {
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.accent)
                )
            }
        }
    }
}

@Composable
private fun NotesPanel(
    modifier: Modifier,
    selectedDate: LocalDate,
    notes: List<Note>,
    holidays: List<String>,
    deviceEvents: List<DeviceCalendarEvent>,
    filter: String,
    searchVisible: Boolean,
    searchQuery: String,
    compactAddLabel: Boolean,
    onFilterChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleDone: (Note) -> Unit,
    onEditNote: (Note) -> Unit,
    onAddNote: () -> Unit,
    onVoiceInput: () -> Unit
) {
    val palette = LocalCalendarPalette.current
    val ruLocale = remember { Locale("ru") }
    val dayPrefix = remember(selectedDate) {
        val today = LocalDate.now()
        when (selectedDate) {
            today -> "СЕГОДНЯ"
            today.plusDays(1) -> "ЗАВТРА"
            today.minusDays(1) -> "ВЧЕРА"
            else -> selectedDate.format(DateTimeFormatter.ofPattern("d MMM", ruLocale))
                .uppercase(ruLocale)
                .replace(".", "")
        }
    }

    Column(modifier = modifier) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = palette.textPrimary, fontWeight = FontWeight.Bold)) {
                    append(dayPrefix)
                }
                withStyle(SpanStyle(color = palette.accent, fontWeight = FontWeight.Bold)) {
                    append(" • ")
                }
                withStyle(SpanStyle(color = palette.textPrimary, fontWeight = FontWeight.Bold)) {
                    append("ЗАМЕТКИ И ДЕЛА")
                }
            },
            fontSize = 16.sp,
            letterSpacing = 0.4.sp
        )

        AnimatedVisibility(visible = searchVisible) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                placeholder = { Text("Поиск по заметкам...", fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Очистить",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            )
        }

        Spacer(Modifier.height(10.dp))

        if (notes.isEmpty() && holidays.isEmpty() && deviceEvents.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (searchVisible && searchQuery.isNotBlank()) {
                        "Ничего не найдено"
                    } else {
                        "На этот день заметок нет"
                    },
                    color = palette.textSecondary,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(holidays, key = { "holiday_$it" }) { holiday ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.activeFilterBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Celebration,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = holiday,
                                color = palette.activeFilterText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                items(notes, key = { it.id }) { note ->
                    if (!note.done && note.isImportant) {
                        ImportantNoteCard(
                            note = note,
                            onToggleDone = { onToggleDone(note) },
                            onEdit = { onEditNote(note) }
                        )
                        Spacer(Modifier.height(6.dp))
                    } else {
                        StandardNoteRow(
                            note = note,
                            onToggleDone = { onToggleDone(note) },
                            onEdit = { onEditNote(note) }
                        )
                        HorizontalDivider(color = palette.divider)
                    }
                }

                items(deviceEvents, key = { "cal_${it.id}_${it.date}_${it.time}" }) { event ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Event,
                            contentDescription = "Событие календаря",
                            tint = palette.accent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (event.time != null) "${event.title} (${event.time})" else event.title,
                                color = palette.textPrimary,
                                fontSize = 14.sp
                            )
                            Text(
                                text = event.calendarName,
                                color = palette.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    HorizontalDivider(color = palette.divider)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.pillBg,
                border = BorderStroke(1.dp, palette.pillBorder),
                modifier = Modifier.clickable { onAddNote() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (compactAddLabel) "Заметка" else "Новая заметка",
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            IconButton(onClick = onVoiceInput, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Rounded.Mic,
                    contentDescription = "Голосовой ввод",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            IconButton(onClick = onToggleSearch, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = "Поиск",
                    tint = if (searchVisible) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(Modifier.width(6.dp))

            listOf(Note.CATEGORY_ALL, Note.CATEGORY_WORK, Note.CATEGORY_PERSONAL).forEach { label ->
                val active = filter == label
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (active) palette.activeFilterBg else Color.Transparent,
                    border = if (active) null else BorderStroke(1.dp, palette.pillBorder),
                    modifier = Modifier.clickable { onFilterChange(label) }
                ) {
                    Text(
                        text = label,
                        color = if (active) palette.activeFilterText else palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportantNoteCard(
    note: Note,
    onToggleDone: () -> Unit,
    onEdit: () -> Unit
) {
    val palette = LocalCalendarPalette.current
    val shape = RoundedCornerShape(12.dp)

    Surface(
        shape = shape,
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.cardBorder),
        shadowElevation = if (palette.isDark) 2.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(48.dp)
                    .background(palette.accent)
            )
            Box(
                modifier = Modifier
                    .clickable { onToggleDone() }
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Warning,
                    contentDescription = "Отметить выполненным",
                    tint = palette.warning,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = note.displayText(),
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp, top = 10.dp, bottom = 10.dp)
            )
            if (note.reminderEnabled && !note.time.isNullOrBlank()) {
                Icon(
                    Icons.Rounded.NotificationsActive,
                    contentDescription = "Напоминание включено",
                    tint = palette.accent,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun StandardNoteRow(
    note: Note,
    onToggleDone: () -> Unit,
    onEdit: () -> Unit
) {
    val palette = LocalCalendarPalette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable { onToggleDone() },
            contentAlignment = Alignment.Center
        ) {
            if (note.done) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "Снять отметку",
                    tint = palette.textCompleted,
                    modifier = Modifier.size(17.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(palette.textSecondary)
                )
            }
        }

        Spacer(Modifier.width(6.dp))

        Text(
            text = note.displayText(),
            color = if (note.done) palette.textCompleted else palette.textPrimary,
            textDecoration = if (note.done) TextDecoration.LineThrough else TextDecoration.None,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )

        if (!note.done && note.reminderEnabled && !note.time.isNullOrBlank()) {
            Icon(
                Icons.Rounded.NotificationsActive,
                contentDescription = "Напоминание включено",
                tint = palette.accent,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(15.dp)
            )
        }
    }
}

private fun pluralTasks(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> "дел"
        mod10 == 1 -> "дело"
        mod10 in 2..4 -> "дела"
        else -> "дел"
    }
}
