package com.solumcrabro.justcalendar

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PARAM_DATE = ActionParameters.Key<String>("date")
private val PARAM_MONTH_DELTA = ActionParameters.Key<Int>("month_delta")
private val PARAM_NOTE_ID = ActionParameters.Key<Long>("note_id")
private val PARAM_FILTER = ActionParameters.Key<String>("filter")

class SelectDateAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val raw = parameters[PARAM_DATE] ?: return
        val date = runCatching { LocalDate.parse(raw) }.getOrNull() ?: return
        NoteStore.saveWidgetDate(context, date)
        CalendarGlanceWidget().updateAll(context)
    }
}

class ChangeMonthAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val delta = parameters[PARAM_MONTH_DELTA] ?: return
        val current = NoteStore.loadWidgetMonth(context)
        NoteStore.saveWidgetMonth(context, current.plusMonths(delta.toLong()))
        CalendarGlanceWidget().updateAll(context)
    }
}

class ToggleNoteDoneAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val noteId = parameters[PARAM_NOTE_ID] ?: return
        NoteStore.toggleDone(context, noteId)
        CalendarGlanceWidget().updateAll(context)
    }
}

class SelectFilterAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val filter = parameters[PARAM_FILTER] ?: return
        NoteStore.saveWidgetFilter(context, filter)
        CalendarGlanceWidget().updateAll(context)
    }
}

private data class WidgetPalette(
    val isDark: Boolean,
    val bgRes: Int,
    val cardBg: Color,
    val pillRes: Int,
    val filterInactiveRes: Int,
    val activeFilterBg: Color,
    val activeFilterText: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textCompleted: Color,
    val divider: Color,
    val progressTrack: Color,
    val dotColor: Color
)

private data class WidgetSnapshot(
    val notes: List<Note>,
    val selectedDate: LocalDate,
    val currentMonth: YearMonth,
    val filter: String,
    val settings: AppSettings,
    val palette: WidgetPalette,
    val holidays: Map<LocalDate, List<String>>,
    val deviceEvents: List<DeviceCalendarEvent>
) {
    fun fs(baseSp: Float): TextUnit = (baseSp * settings.widgetFontScale.factor).sp

    val datesWithContent: Set<String>
        get() = buildSet {
            notes.forEach { add(it.date) }
            deviceEvents.forEach { add(it.date.toString()) }
        }
}

class CalendarGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = NoteStore.loadWidgetState(context)

        provideContent {
            val rawState by remember { NoteStore.observeWidgetState(context) }
                .collectAsState(initial = initialState)
            val settings = rawState.settings
            val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val isDark = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }
            val accent = settings.accent
            val palette = if (isDark) {
                WidgetPalette(
                    isDark = true,
                    bgRes = R.drawable.widget_bg_dark,
                    cardBg = Color(0xFF2B2A2F),
                    pillRes = R.drawable.widget_pill_dark,
                    filterInactiveRes = R.drawable.widget_filter_inactive_dark,
                    activeFilterBg = accent.darkPillBg,
                    activeFilterText = accent.darkPillText,
                    accent = accent.darkColor,
                    textPrimary = Color(0xFFF3F1F2),
                    textSecondary = Color(0xFF918F96),
                    textCompleted = Color(0xFF6E6C73),
                    divider = Color(0x1EFFFFFF),
                    progressTrack = Color(0x22FFFFFF),
                    dotColor = Color(0xFFB5B3BA)
                )
            } else {
                WidgetPalette(
                    isDark = false,
                    bgRes = R.drawable.widget_bg_light,
                    cardBg = Color(0xFFFFFFFF),
                    pillRes = R.drawable.widget_pill_light,
                    filterInactiveRes = R.drawable.widget_filter_inactive_light,
                    activeFilterBg = accent.lightColor.copy(alpha = 0.16f),
                    activeFilterText = accent.lightColor,
                    accent = accent.lightColor,
                    textPrimary = Color(0xFF1D1C1B),
                    textSecondary = Color(0xFF7B7771),
                    textCompleted = Color(0xFFA09C96),
                    divider = Color(0xFFE5DFD7),
                    progressTrack = Color(0xFFE3DFD8),
                    dotColor = Color(0xFF8C8882)
                )
            }

            val rangeStart = rawState.currentMonth.atDay(1).minusDays(7)
            val rangeEnd = rawState.currentMonth.atEndOfMonth().plusDays(14)

            val holidays = if (settings.showHolidays) {
                val years = setOf(rangeStart.year, rawState.selectedDate.year, rangeEnd.year)
                buildMap {
                    years.forEach { y ->
                        putAll(HolidayProvider.holidaysForYear(y, settings.holidayRegion))
                    }
                }
            } else {
                emptyMap()
            }

            val exportedIds = rawState.notes.mapNotNull { it.calendarEventId }.toSet()
            val deviceEvents = if (settings.readDeviceCalendar && DeviceCalendarSync.hasReadPermission(context)) {
                DeviceCalendarSync.loadEventsInRange(context, rangeStart, rangeEnd, exportedIds)
            } else {
                emptyList()
            }

            val snapshot = WidgetSnapshot(
                notes = rawState.notes,
                selectedDate = rawState.selectedDate,
                currentMonth = rawState.currentMonth,
                filter = rawState.filter,
                settings = settings,
                palette = palette,
                holidays = holidays,
                deviceEvents = deviceEvents
            )

            val size = LocalSize.current
            val effectiveMode = when (settings.widgetDaysMode) {
                WidgetDaysMode.AUTO -> when {
                    size.height >= 265.dp -> WidgetDaysMode.MONTH
                    size.height >= 190.dp -> WidgetDaysMode.DAYS_14
                    size.width >= 320.dp -> WidgetDaysMode.DAYS_7
                    else -> WidgetDaysMode.DAYS_5
                }
                else -> settings.widgetDaysMode
            }

            val wideHorizontal = size.width >= 370.dp && size.width > size.height
            when (effectiveMode) {
                WidgetDaysMode.DAYS_5 -> CompactHorizontalWidget(context, snapshot, dayCount = 5)
                WidgetDaysMode.DAYS_7 -> if (size.height >= 200.dp && !wideHorizontal) {
                    MultiDayVerticalWidget(context, snapshot, weekCount = 1)
                } else {
                    CompactHorizontalWidget(context, snapshot, dayCount = 7)
                }
                WidgetDaysMode.DAYS_14 -> if (wideHorizontal) {
                    MultiDayHorizontalWidget(context, snapshot, weekCount = 2)
                } else {
                    MultiDayVerticalWidget(context, snapshot, weekCount = 2)
                }
                WidgetDaysMode.MONTH, WidgetDaysMode.AUTO -> if (wideHorizontal) {
                    LargeHorizontalWidget(context, snapshot)
                } else {
                    LargeVerticalWidget(context, snapshot)
                }
            }
        }
    }
}

@Composable
private fun CompactHorizontalWidget(
    context: Context,
    state: WidgetSnapshot,
    dayCount: Int
) {
    val p = state.palette
    val ru = Locale("ru")
    val dayNotes = state.notes.filter { it.date == state.selectedDate.toString() }
    val doneCount = dayNotes.count { it.done }
    val progress = if (dayNotes.isEmpty()) 0f else doneCount.toFloat() / dayNotes.size
    val percent = (progress * 100).toInt()
    val visibleNotes = Note.sortForDisplay(
        dayNotes.filter { state.filter == Note.CATEGORY_ALL || it.category == state.filter }
    )
    val dayHolidays = state.holidays[state.selectedDate].orEmpty()
    val dayEvents = state.deviceEvents.filter { it.date == state.selectedDate }
    val datesWithContent = state.datesWithContent

    val monthYearLabel = state.selectedDate
        .format(DateTimeFormatter.ofPattern("LLLL yyyy", ru))
        .replaceFirstChar { it.titlecase(ru) }
    val monthShort = state.selectedDate
        .format(DateTimeFormatter.ofPattern("MMM", ru))
        .replace(".", "")
        .uppercase(ru)
    val weekdayShort = state.selectedDate
        .format(DateTimeFormatter.ofPattern("EE", ru))
        .replace(".", "")
        .uppercase(ru)

    val today = LocalDate.now()
    val monday = state.selectedDate.with(DayOfWeek.MONDAY)
    val stripStart = if (dayCount >= 7) {
        monday
    } else {
        if (state.selectedDate.dayOfWeek.value <= 5) monday else monday.plusDays(2)
    }
    val stripDays = (0 until dayCount).map { stripStart.plusDays(it.toLong()) }

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(p.bgRes))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.selectedDate != today) "Сегодня" else monthYearLabel,
                    style = TextStyle(
                        color = ColorProvider(
                            if (state.selectedDate != today) p.accent else p.textSecondary
                        ),
                        fontSize = state.fs(10f),
                        fontWeight = if (state.selectedDate != today) FontWeight.Medium else FontWeight.Normal
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(
                            actionRunCallback<SelectDateAction>(
                                actionParametersOf(PARAM_DATE to today.toString())
                            )
                        )
                )
                Text(
                    text = "‹",
                    style = TextStyle(
                        color = ColorProvider(p.textSecondary),
                        fontSize = state.fs(14f),
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = GlanceModifier
                        .clickable(
                            actionRunCallback<SelectDateAction>(
                                actionParametersOf(
                                    PARAM_DATE to state.selectedDate.minusWeeks(1).toString()
                                )
                            )
                        )
                        .padding(horizontal = 4.dp)
                )
                Text(
                    text = "›",
                    style = TextStyle(
                        color = ColorProvider(p.textSecondary),
                        fontSize = state.fs(14f),
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = GlanceModifier
                        .clickable(
                            actionRunCallback<SelectDateAction>(
                                actionParametersOf(
                                    PARAM_DATE to state.selectedDate.plusWeeks(1).toString()
                                )
                            )
                        )
                        .padding(horizontal = 4.dp)
                )
            }

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .clickable(actionStartActivity(openAppIntent(context, state.selectedDate))),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.selectedDate.dayOfMonth}",
                    style = TextStyle(
                        color = ColorProvider(p.textPrimary),
                        fontSize = state.fs(25f),
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(GlanceModifier.width(5.dp))
                Text(
                    text = "$monthShort · $weekdayShort",
                    style = TextStyle(
                        color = ColorProvider(p.textPrimary),
                        fontSize = state.fs(12f),
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }

            Spacer(GlanceModifier.height(6.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stripDays.forEach { date ->
                    val isSelected = date == state.selectedDate
                    val isHoliday = state.holidays.containsKey(date)
                    val hasContent = datesWithContent.contains(date.toString())
                    val dow = date.format(DateTimeFormatter.ofPattern("EE", ru))
                        .replace(".", "")
                        .replaceFirstChar { it.titlecase(ru) }

                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .then(
                                if (isSelected) {
                                    GlanceModifier
                                        .background(ColorProvider(p.accent))
                                        .cornerRadius(9.dp)
                                } else {
                                    GlanceModifier
                                }
                            )
                            .clickable(
                                actionRunCallback<SelectDateAction>(
                                    actionParametersOf(PARAM_DATE to date.toString())
                                )
                            )
                            .padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = dow,
                            style = TextStyle(
                                color = ColorProvider(if (isSelected) Color.White else p.textSecondary),
                                fontSize = state.fs(if (dayCount >= 7) 8.5f else 9.5f)
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "${date.dayOfMonth}",
                            style = TextStyle(
                                color = ColorProvider(
                                    when {
                                        isSelected -> Color.White
                                        isHoliday -> p.accent
                                        else -> p.textPrimary
                                    }
                                ),
                                fontSize = state.fs(if (dayCount >= 7) 11f else 12.5f),
                                fontWeight = if (isSelected || isHoliday) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = if (hasContent || isHoliday) "•" else " ",
                            style = TextStyle(
                                color = ColorProvider(
                                    when {
                                        isSelected -> Color.White
                                        isHoliday -> p.accent
                                        else -> p.dotColor
                                    }
                                ),
                                fontSize = state.fs(8f)
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Box(
            modifier = GlanceModifier
                .width(1.dp)
                .fillMaxHeight()
                .background(ColorProvider(p.divider))
        ) {}

        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .padding(start = 8.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dayPrefix(state.selectedDate, ru),
                    style = TextStyle(
                        color = ColorProvider(p.textPrimary),
                        fontSize = state.fs(11f),
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity(openAppIntent(context, state.selectedDate)))
                )
                Text(
                    text = "$percent%",
                    style = TextStyle(
                        color = ColorProvider(p.textSecondary),
                        fontSize = state.fs(9.5f)
                    )
                )
                Spacer(GlanceModifier.width(4.dp))
                LinearProgressIndicator(
                    progress = progress,
                    modifier = GlanceModifier.width(28.dp).height(4.dp).cornerRadius(2.dp),
                    color = ColorProvider(p.accent),
                    backgroundColor = ColorProvider(p.progressTrack)
                )
                Spacer(GlanceModifier.width(4.dp))
                OpenAppIcon(context = context, selectedDate = state.selectedDate)
            }

            Spacer(GlanceModifier.height(5.dp))

            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxWidth()
                    .clickable(actionStartActivity(openAppIntent(context, state.selectedDate)))
            ) {
                if (dayHolidays.isEmpty() && visibleNotes.isEmpty() && dayEvents.isEmpty()) {
                    Text(
                        text = "Заметок нет",
                        style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = state.fs(11f))
                    )
                } else {
                    var remaining = 2
                    dayHolidays.take(1).forEach { holiday ->
                        Text(
                            text = "★ $holiday",
                            style = TextStyle(
                                color = ColorProvider(p.accent),
                                fontSize = state.fs(10.5f),
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                        remaining -= 1
                    }
                    visibleNotes.take(remaining.coerceAtLeast(0)).forEach { note ->
                        WidgetNoteItem(note = note, state = state, compact = true)
                        remaining -= 1
                    }
                    if (remaining > 0) {
                        dayEvents.take(remaining).forEach { event ->
                            Text(
                                text = "◦ ${if (event.time != null) "${event.title} (${event.time})" else event.title}",
                                style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = state.fs(10.5f)),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            WidgetBottomBar(
                context = context,
                state = state,
                compact = true,
                stacked = LocalSize.current.width < 360.dp
            )
        }
    }
}

@Composable
private fun MultiDayVerticalWidget(
    context: Context,
    state: WidgetSnapshot,
    weekCount: Int
) {
    val p = state.palette
    val ru = Locale("ru")
    val dayNotes = state.notes.filter { it.date == state.selectedDate.toString() }
    val doneCount = dayNotes.count { it.done }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(p.bgRes))
            .padding(12.dp)
    ) {
        WidgetMultiWeekCalendar(
            context = context,
            state = state,
            weekCount = weekCount,
            doneCount = doneCount,
            totalCount = dayNotes.size,
            ru = ru
        )

        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .height(1.dp)
                .background(ColorProvider(p.divider))
        ) {}

        Column(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
            WidgetNotesSection(
                context = context,
                state = state,
                dayNotes = dayNotes,
                ru = ru
            )
        }
    }
}

@Composable
private fun MultiDayHorizontalWidget(
    context: Context,
    state: WidgetSnapshot,
    weekCount: Int
) {
    val p = state.palette
    val ru = Locale("ru")
    val dayNotes = state.notes.filter { it.date == state.selectedDate.toString() }
    val doneCount = dayNotes.count { it.done }

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(p.bgRes))
            .padding(12.dp)
    ) {
        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .padding(end = 10.dp)
        ) {
            WidgetMultiWeekCalendar(
                context = context,
                state = state,
                weekCount = weekCount,
                doneCount = doneCount,
                totalCount = dayNotes.size,
                ru = ru
            )
        }

        Box(
            modifier = GlanceModifier
                .width(1.dp)
                .fillMaxHeight()
                .background(ColorProvider(p.divider))
        ) {}

        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .padding(start = 10.dp)
        ) {
            WidgetNotesSection(
                context = context,
                state = state,
                dayNotes = dayNotes,
                ru = ru
            )
        }
    }
}

@Composable
private fun LargeHorizontalWidget(context: Context, state: WidgetSnapshot) {
    val p = state.palette
    val ru = Locale("ru")
    val dayNotes = state.notes.filter { it.date == state.selectedDate.toString() }
    val doneCount = dayNotes.count { it.done }

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(p.bgRes))
            .padding(14.dp)
    ) {
        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .padding(end = 12.dp)
        ) {
            if (LocalSize.current.height < 240.dp) {
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    item {
                        WidgetMonthCalendar(
                            context = context,
                            state = state,
                            doneCount = doneCount,
                            totalCount = dayNotes.size,
                            ru = ru
                        )
                    }
                }
            } else {
                WidgetMonthCalendar(
                    context = context,
                    state = state,
                    doneCount = doneCount,
                    totalCount = dayNotes.size,
                    ru = ru
                )
            }
        }

        Box(
            modifier = GlanceModifier
                .width(1.dp)
                .fillMaxHeight()
                .background(ColorProvider(p.divider))
        ) {}

        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .padding(start = 12.dp)
        ) {
            WidgetNotesSection(
                context = context,
                state = state,
                dayNotes = dayNotes,
                ru = ru
            )
        }
    }
}

@Composable
private fun LargeVerticalWidget(context: Context, state: WidgetSnapshot) {
    val p = state.palette
    val ru = Locale("ru")
    val dayNotes = state.notes.filter { it.date == state.selectedDate.toString() }
    val doneCount = dayNotes.count { it.done }

    if (LocalSize.current.height < 260.dp) {
        val visibleNotes = Note.sortForDisplay(
            dayNotes.filter { state.filter == Note.CATEGORY_ALL || it.category == state.filter }
        )
        val dayHolidays = state.holidays[state.selectedDate].orEmpty()
        val dayEvents = state.deviceEvents.filter { it.date == state.selectedDate }

        LazyColumn(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(p.bgRes))
                .padding(12.dp)
        ) {
            item {
                WidgetMonthCalendar(
                    context = context,
                    state = state,
                    doneCount = doneCount,
                    totalCount = dayNotes.size,
                    ru = ru
                )
            }
            item {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .height(1.dp)
                        .background(ColorProvider(p.divider))
                ) {}
            }
            item {
                Text(
                    text = "${dayPrefix(state.selectedDate, ru)} • ЗАМЕТКИ И ДЕЛА",
                    style = TextStyle(
                        color = ColorProvider(p.textPrimary),
                        fontSize = state.fs(12f),
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier
                        .padding(bottom = 4.dp)
                        .clickable(actionStartActivity(openAppIntent(context, state.selectedDate)))
                )
            }
            items(dayHolidays, itemId = { it.hashCode().toLong() }) { holiday ->
                Text(
                    text = "★ $holiday",
                    style = TextStyle(
                        color = ColorProvider(p.accent),
                        fontSize = state.fs(11f),
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
            items(visibleNotes, itemId = { it.id }) { note ->
                WidgetNoteItem(note = note, state = state, compact = true)
            }
            items(dayEvents, itemId = { it.id xor 0x333333L }) { event ->
                Text(
                    text = "◦ ${if (event.time != null) "${event.title} (${event.time})" else event.title}",
                    style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = state.fs(11f)),
                    maxLines = 1,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .clickable(actionStartActivity(openAppIntent(context, state.selectedDate)))
                        .padding(vertical = 2.dp)
                )
            }
            item {
                Box(modifier = GlanceModifier.fillMaxWidth().padding(top = 6.dp)) {
                    WidgetBottomBar(
                        context = context,
                        state = state,
                        compact = false,
                        stacked = LocalSize.current.width < 320.dp
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(p.bgRes))
            .padding(14.dp)
    ) {
        WidgetMonthCalendar(
            context = context,
            state = state,
            doneCount = doneCount,
            totalCount = dayNotes.size,
            ru = ru
        )

        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .height(1.dp)
                .background(ColorProvider(p.divider))
        ) {}

        Column(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
            WidgetNotesSection(
                context = context,
                state = state,
                dayNotes = dayNotes,
                ru = ru
            )
        }
    }
}

@Composable
private fun WidgetMultiWeekCalendar(
    context: Context,
    state: WidgetSnapshot,
    weekCount: Int,
    doneCount: Int,
    totalCount: Int,
    ru: Locale
) {
    val p = state.palette
    val today = LocalDate.now()
    val datesWithContent = state.datesWithContent
    val startMonday = state.selectedDate.with(DayOfWeek.MONDAY)
    val monthTitle = state.selectedDate
        .format(DateTimeFormatter.ofPattern("LLLL yyyy", ru))
        .uppercase(ru)
    val selectedPill = state.selectedDate
        .format(DateTimeFormatter.ofPattern("EE, d", ru))
        .replace(".", "")
        .replaceFirstChar { it.titlecase(ru) }

    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = monthTitle,
                style = TextStyle(
                    color = ColorProvider(p.textPrimary),
                    fontSize = state.fs(13f),
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(openAppIntent(context, state.selectedDate)))
            )
            Text(
                text = "‹",
                style = TextStyle(
                    color = ColorProvider(p.textSecondary),
                    fontSize = state.fs(16f),
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .clickable(
                        actionRunCallback<SelectDateAction>(
                            actionParametersOf(
                                PARAM_DATE to state.selectedDate.minusWeeks(weekCount.toLong()).toString()
                            )
                        )
                    )
                    .padding(horizontal = 5.dp)
            )
            Text(
                text = "›",
                style = TextStyle(
                    color = ColorProvider(p.textSecondary),
                    fontSize = state.fs(16f),
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .clickable(
                        actionRunCallback<SelectDateAction>(
                            actionParametersOf(
                                PARAM_DATE to state.selectedDate.plusWeeks(weekCount.toLong()).toString()
                            )
                        )
                    )
                    .padding(horizontal = 5.dp)
            )
            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(p.pillRes))
                    .clickable(
                        actionRunCallback<SelectDateAction>(
                            actionParametersOf(PARAM_DATE to today.toString())
                        )
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = selectedPill,
                    style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = state.fs(9.5f)),
                    maxLines = 1
                )
            }
            Spacer(GlanceModifier.width(4.dp))
            OpenAppIcon(context = context, selectedDate = state.selectedDate)
        }

        Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 5.dp, bottom = 3.dp)) {
            listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { dow ->
                Box(modifier = GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                    Text(
                        text = dow,
                        style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = state.fs(9.5f))
                    )
                }
            }
        }

        Column(modifier = GlanceModifier.fillMaxWidth()) {
            for (week in 0 until weekCount) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (col in 0 until 7) {
                        val date = startMonday.plusDays((week * 7 + col).toLong())
                        val isSelected = date == state.selectedDate
                        val isToday = date == today
                        val isHoliday = state.holidays.containsKey(date)
                        val hasContent = datesWithContent.contains(date.toString())

                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .then(
                                    when {
                                        isSelected -> GlanceModifier
                                            .background(ColorProvider(p.accent))
                                            .cornerRadius(9.dp)
                                        isToday -> GlanceModifier.background(
                                            ImageProvider(R.drawable.widget_today_ring)
                                        )
                                        else -> GlanceModifier
                                    }
                                )
                                .clickable(
                                    actionRunCallback<SelectDateAction>(
                                        actionParametersOf(PARAM_DATE to date.toString())
                                    )
                                )
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${date.dayOfMonth}",
                                style = TextStyle(
                                    color = ColorProvider(
                                        when {
                                            isSelected -> Color.White
                                            isHoliday -> p.accent
                                            else -> p.textPrimary
                                        }
                                    ),
                                    fontSize = state.fs(12f),
                                    fontWeight = if (isSelected || isToday || isHoliday) FontWeight.Bold else FontWeight.Normal
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = if (hasContent || isHoliday) "•" else " ",
                                style = TextStyle(
                                    color = ColorProvider(
                                        when {
                                            isSelected -> Color.White
                                            isHoliday -> p.accent
                                            else -> p.dotColor
                                        }
                                    ),
                                    fontSize = state.fs(8f)
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        WidgetProgressBlock(state = state, doneCount = doneCount, totalCount = totalCount)
    }
}

@Composable
private fun WidgetMonthCalendar(
    context: Context,
    state: WidgetSnapshot,
    doneCount: Int,
    totalCount: Int,
    ru: Locale
) {
    val p = state.palette
    val today = LocalDate.now()
    val datesWithContent = state.datesWithContent
    val monthTitle = state.currentMonth.atDay(1)
        .format(DateTimeFormatter.ofPattern("LLLL yyyy", ru))
        .uppercase(ru)
    val selectedPill = state.selectedDate
        .format(DateTimeFormatter.ofPattern("EEEE, d", ru))
        .replaceFirstChar { it.titlecase(ru) }

    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = monthTitle,
                style = TextStyle(
                    color = ColorProvider(p.textPrimary),
                    fontSize = state.fs(14f),
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(openAppIntent(context, state.selectedDate)))
            )

            Text(
                text = "‹",
                style = TextStyle(
                    color = ColorProvider(p.textSecondary),
                    fontSize = state.fs(18f),
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .clickable(
                        actionRunCallback<ChangeMonthAction>(
                            actionParametersOf(PARAM_MONTH_DELTA to -1)
                        )
                    )
                    .padding(horizontal = 5.dp)
            )
            Text(
                text = "›",
                style = TextStyle(
                    color = ColorProvider(p.textSecondary),
                    fontSize = state.fs(18f),
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .clickable(
                        actionRunCallback<ChangeMonthAction>(
                            actionParametersOf(PARAM_MONTH_DELTA to 1)
                        )
                    )
                    .padding(horizontal = 5.dp)
            )

            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(p.pillRes))
                    .clickable(
                        actionRunCallback<SelectDateAction>(
                            actionParametersOf(PARAM_DATE to today.toString())
                        )
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = selectedPill,
                    style = TextStyle(
                        color = ColorProvider(p.textSecondary),
                        fontSize = state.fs(10f)
                    ),
                    maxLines = 1
                )
            }
            Spacer(GlanceModifier.width(4.dp))
            OpenAppIcon(context = context, selectedDate = state.selectedDate)
        }

        Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 6.dp, bottom = 3.dp)) {
            listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { dow ->
                Box(
                    modifier = GlanceModifier.defaultWeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dow,
                        style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = state.fs(10f))
                    )
                }
            }
        }

        val first = state.currentMonth.atDay(1)
        val offset = first.dayOfWeek.value - 1
        val daysCount = state.currentMonth.lengthOfMonth()
        val rows = (offset + daysCount + 6) / 7

        Column(modifier = GlanceModifier.fillMaxWidth()) {
            for (week in 0 until rows) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (col in 0 until 7) {
                        val day = week * 7 + col - offset + 1
                        if (day in 1..daysCount) {
                            val date = state.currentMonth.atDay(day)
                            val isSelected = date == state.selectedDate
                            val isToday = date == today
                            val isHoliday = state.holidays.containsKey(date)
                            val hasContent = datesWithContent.contains(date.toString())

                            Column(
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .then(
                                        when {
                                            isSelected -> GlanceModifier
                                                .background(ColorProvider(p.accent))
                                                .cornerRadius(9.dp)
                                            isToday -> GlanceModifier.background(
                                                ImageProvider(R.drawable.widget_today_ring)
                                            )
                                            else -> GlanceModifier
                                        }
                                    )
                                    .clickable(
                                        actionRunCallback<SelectDateAction>(
                                            actionParametersOf(PARAM_DATE to date.toString())
                                        )
                                    )
                                    .padding(vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$day",
                                    style = TextStyle(
                                        color = ColorProvider(
                                            when {
                                                isSelected -> Color.White
                                                isHoliday -> p.accent
                                                else -> p.textPrimary
                                            }
                                        ),
                                        fontSize = state.fs(12f),
                                        fontWeight = if (isSelected || isToday || isHoliday) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = if (hasContent || isHoliday) "•" else " ",
                                    style = TextStyle(
                                        color = ColorProvider(
                                            when {
                                                isSelected -> Color.White
                                                isHoliday -> p.accent
                                                else -> p.dotColor
                                            }
                                        ),
                                        fontSize = state.fs(8f)
                                    ),
                                    maxLines = 1
                                )
                            }
                        } else {
                            Box(modifier = GlanceModifier.defaultWeight()) {}
                        }
                    }
                }
            }
        }

        WidgetProgressBlock(state = state, doneCount = doneCount, totalCount = totalCount)
    }
}

@Composable
private fun WidgetProgressBlock(
    state: WidgetSnapshot,
    doneCount: Int,
    totalCount: Int
) {
    val p = state.palette
    val progress = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount
    val percent = (progress * 100).toInt()

    Column(modifier = GlanceModifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Прогресс дня · $doneCount из $totalCount",
                style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = state.fs(10f)),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            Text(
                text = "$percent%",
                style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = state.fs(10f))
            )
        }

        LinearProgressIndicator(
            progress = progress,
            modifier = GlanceModifier.fillMaxWidth().height(5.dp).cornerRadius(3.dp),
            color = ColorProvider(p.accent),
            backgroundColor = ColorProvider(p.progressTrack)
        )
    }
}

@Composable
private fun ColumnScope.WidgetNotesSection(
    context: Context,
    state: WidgetSnapshot,
    dayNotes: List<Note>,
    ru: Locale
) {
    val p = state.palette
    val visibleNotes = Note.sortForDisplay(
        dayNotes.filter { state.filter == Note.CATEGORY_ALL || it.category == state.filter }
    )
    val dayHolidays = state.holidays[state.selectedDate].orEmpty()
    val dayEvents = state.deviceEvents.filter { it.date == state.selectedDate }

    Text(
        text = "${dayPrefix(state.selectedDate, ru)} • ЗАМЕТКИ И ДЕЛА",
        style = TextStyle(
            color = ColorProvider(p.textPrimary),
            fontSize = state.fs(12.5f),
            fontWeight = FontWeight.Bold
        ),
        maxLines = 1,
        modifier = GlanceModifier.clickable(
            actionStartActivity(openAppIntent(context, state.selectedDate))
        )
    )

    Spacer(GlanceModifier.height(6.dp))

    if (dayHolidays.isEmpty() && visibleNotes.isEmpty() && dayEvents.isEmpty()) {
        Box(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxWidth()
                .clickable(actionStartActivity(openAppIntent(context, state.selectedDate))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "На этот день заметок нет",
                style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = state.fs(12f))
            )
        }
    } else {
        LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
            items(dayHolidays, itemId = { it.hashCode().toLong() }) { holiday ->
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                        .background(ColorProvider(p.activeFilterBg))
                        .cornerRadius(8.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "★ $holiday",
                        style = TextStyle(
                            color = ColorProvider(p.activeFilterText),
                            fontSize = state.fs(11.5f),
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }
            items(visibleNotes, itemId = { it.id }) { note ->
                Column(modifier = GlanceModifier.fillMaxWidth()) {
                    WidgetNoteItem(note = note, state = state, compact = false)
                    if (!(!note.done && note.isImportant)) {
                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(ColorProvider(p.divider))
                        ) {}
                    } else {
                        Spacer(GlanceModifier.height(4.dp))
                    }
                }
            }
            items(dayEvents, itemId = { it.id xor 0x333333L }) { event ->
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .clickable(actionStartActivity(openAppIntent(context, state.selectedDate)))
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "◦ ",
                        style = TextStyle(color = ColorProvider(p.accent), fontSize = state.fs(12f))
                    )
                    Text(
                        text = if (event.time != null) "${event.title} (${event.time})" else event.title,
                        style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = state.fs(11.5f)),
                        maxLines = 1
                    )
                }
            }
        }
    }

    Spacer(GlanceModifier.height(6.dp))

    WidgetBottomBar(
        context = context,
        state = state,
        compact = false,
        stacked = (LocalSize.current.width < 460.dp && LocalSize.current.width > LocalSize.current.height) ||
            LocalSize.current.width < 290.dp
    )
}

@Composable
private fun WidgetNoteItem(note: Note, state: WidgetSnapshot, compact: Boolean) {
    val palette = state.palette
    val toggleAction = actionRunCallback<ToggleNoteDoneAction>(
        actionParametersOf(PARAM_NOTE_ID to note.id)
    )

    if (!note.done && note.isImportant) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(ColorProvider(palette.cardBg))
                .cornerRadius(9.dp)
                .clickable(toggleAction),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .width(4.dp)
                    .height(if (compact) 26.dp else 32.dp)
                    .background(ColorProvider(palette.accent))
            ) {}
            Spacer(GlanceModifier.width(6.dp))
            Image(
                provider = ImageProvider(R.drawable.ic_widget_warning),
                contentDescription = "Важно",
                modifier = GlanceModifier.size(if (compact) 13.dp else 15.dp)
            )
            Spacer(GlanceModifier.width(5.dp))
            Text(
                text = note.displayText(),
                style = TextStyle(
                    color = ColorProvider(palette.textPrimary),
                    fontSize = state.fs(if (compact) 10.5f else 12f),
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1,
                modifier = GlanceModifier.padding(end = 6.dp)
            )
        }
    } else {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(toggleAction)
                .padding(vertical = if (compact) 3.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (note.done) "✓ " else "• ",
                style = TextStyle(
                    color = ColorProvider(if (note.done) palette.textCompleted else palette.textSecondary),
                    fontSize = state.fs(if (compact) 10.5f else 12f)
                )
            )
            Text(
                text = note.displayText(),
                style = TextStyle(
                    color = ColorProvider(if (note.done) palette.textCompleted else palette.textPrimary),
                    fontSize = state.fs(if (compact) 10.5f else 12f),
                    textDecoration = if (note.done) TextDecoration.LineThrough else TextDecoration.None
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OpenAppIcon(context: Context, selectedDate: LocalDate) {
    Box(
        modifier = GlanceModifier
            .clickable(actionStartActivity(openAppIntent(context, selectedDate)))
            .padding(2.dp)
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_open),
            contentDescription = "Открыть приложение",
            modifier = GlanceModifier.size(15.dp)
        )
    }
}

@Composable
private fun WidgetBottomBar(
    context: Context,
    state: WidgetSnapshot,
    compact: Boolean,
    stacked: Boolean
) {
    val filters = if (compact) {
        listOf(Note.CATEGORY_ALL, Note.CATEGORY_WORK)
    } else {
        listOf(Note.CATEGORY_ALL, Note.CATEGORY_WORK, Note.CATEGORY_PERSONAL)
    }

    if (stacked) {
        Column(modifier = GlanceModifier.fillMaxWidth()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WidgetAddAndVoiceControls(context = context, state = state, compact = compact)
            }
            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WidgetFilterPills(state = state, filters = filters, compact = compact)
            }
        }
    } else {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WidgetAddAndVoiceControls(context = context, state = state, compact = compact)
            Spacer(GlanceModifier.defaultWeight())
            WidgetFilterPills(state = state, filters = filters, compact = compact)
        }
    }
}

@Composable
private fun WidgetAddAndVoiceControls(
    context: Context,
    state: WidgetSnapshot,
    compact: Boolean
) {
    val p = state.palette
    Box(
        modifier = GlanceModifier
            .background(ImageProvider(p.pillRes))
            .clickable(
                actionStartActivity(
                    openAppIntent(context, state.selectedDate, openAdd = true)
                )
            )
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = if (compact) "+ Заметка" else "+ Новая заметка",
            style = TextStyle(
                color = ColorProvider(p.textPrimary),
                fontSize = state.fs(if (compact) 10f else 11f),
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )
    }

    Spacer(GlanceModifier.width(6.dp))

    Box(
        modifier = GlanceModifier
            .clickable(
                actionStartActivity(
                    openAppIntent(context, state.selectedDate, openVoice = true)
                )
            )
            .padding(4.dp)
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_mic),
            contentDescription = "Голосовой ввод",
            modifier = GlanceModifier.size(16.dp)
        )
    }
}

@Composable
private fun WidgetFilterPills(
    state: WidgetSnapshot,
    filters: List<String>,
    compact: Boolean
) {
    val p = state.palette
    filters.forEachIndexed { idx, label ->
        if (idx > 0) Spacer(GlanceModifier.width(4.dp))
        val active = state.filter == label
        Box(
            modifier = GlanceModifier
                .then(
                    if (active) {
                        GlanceModifier
                            .background(ColorProvider(p.activeFilterBg))
                            .cornerRadius(12.dp)
                    } else {
                        GlanceModifier.background(ImageProvider(p.filterInactiveRes))
                    }
                )
                .clickable(
                    actionRunCallback<SelectFilterAction>(
                        actionParametersOf(PARAM_FILTER to label)
                    )
                )
                .padding(horizontal = if (compact) 7.dp else 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = label,
                style = TextStyle(
                    color = ColorProvider(if (active) p.activeFilterText else p.textSecondary),
                    fontSize = state.fs(10f),
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal
                ),
                maxLines = 1
            )
        }
    }
}

private fun dayPrefix(date: LocalDate, locale: Locale): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "СЕГОДНЯ"
        today.plusDays(1) -> "ЗАВТРА"
        today.minusDays(1) -> "ВЧЕРА"
        else -> date.format(DateTimeFormatter.ofPattern("d MMM", locale))
            .uppercase(locale)
            .replace(".", "")
    }
}

private fun openAppIntent(
    context: Context,
    date: LocalDate,
    openAdd: Boolean = false,
    openVoice: Boolean = false
): Intent = Intent(context, MainActivity::class.java).apply {
    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    putExtra(MainActivity.EXTRA_DATE, date.toString())
    if (openAdd) putExtra(MainActivity.EXTRA_OPEN_ADD, true)
    if (openVoice) putExtra(MainActivity.EXTRA_OPEN_VOICE, true)
}
