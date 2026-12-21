package com.solumcrabro.justcalendar

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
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
    val urgentRes: Int,
    val pillRes: Int,
    val filterActiveRes: Int,
    val filterInactiveRes: Int,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textCompleted: Color,
    val activeFilterText: Color,
    val divider: Color,
    val progressTrack: Color,
    val dotColor: Color
)

private data class WidgetSnapshot(
    val notes: List<Note>,
    val selectedDate: LocalDate,
    val currentMonth: YearMonth,
    val filter: String,
    val palette: WidgetPalette
)

class CalendarGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_WIDE, LARGE_WIDE, LARGE_TALL)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = NoteStore.loadWidgetState(context)

        provideContent {
            val rawState by remember { NoteStore.observeWidgetState(context) }
                .collectAsState(initial = initialState)
            val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val isDark = when (rawState.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }
            val palette = if (isDark) {
                WidgetPalette(
                    isDark = true,
                    bgRes = R.drawable.widget_bg_dark,
                    urgentRes = R.drawable.widget_urgent_dark,
                    pillRes = R.drawable.widget_pill_dark,
                    filterActiveRes = R.drawable.widget_filter_active_dark,
                    filterInactiveRes = R.drawable.widget_filter_inactive_dark,
                    accent = Color(0xFFD96846),
                    textPrimary = Color(0xFFF3F1F2),
                    textSecondary = Color(0xFF918F96),
                    textCompleted = Color(0xFF6E6C73),
                    activeFilterText = Color(0xFFF0997B),
                    divider = Color(0x1EFFFFFF),
                    progressTrack = Color(0x22FFFFFF),
                    dotColor = Color(0xFFB5B3BA)
                )
            } else {
                WidgetPalette(
                    isDark = false,
                    bgRes = R.drawable.widget_bg_light,
                    urgentRes = R.drawable.widget_urgent_light,
                    pillRes = R.drawable.widget_pill_light,
                    filterActiveRes = R.drawable.widget_filter_active_light,
                    filterInactiveRes = R.drawable.widget_filter_inactive_light,
                    accent = Color(0xFFCE603D),
                    textPrimary = Color(0xFF1D1C1B),
                    textSecondary = Color(0xFF7B7771),
                    textCompleted = Color(0xFFA09C96),
                    activeFilterText = Color(0xFF232120),
                    divider = Color(0xFFE5DFD7),
                    progressTrack = Color(0xFFE3DFD8),
                    dotColor = Color(0xFF8C8882)
                )
            }

            val snapshot = WidgetSnapshot(
                notes = rawState.notes,
                selectedDate = rawState.selectedDate,
                currentMonth = rawState.currentMonth,
                filter = rawState.filter,
                palette = palette
            )

            val size = LocalSize.current
            when {
                size.height < 200.dp -> CompactHorizontalWidget(context, snapshot)
                size.width >= 340.dp && size.width > size.height -> LargeHorizontalWidget(context, snapshot)
                else -> LargeVerticalWidget(context, snapshot)
            }
        }
    }

    companion object {
        val COMPACT_WIDE = DpSize(250.dp, 110.dp)
        val LARGE_WIDE = DpSize(380.dp, 220.dp)
        val LARGE_TALL = DpSize(250.dp, 320.dp)
    }
}

@Composable
private fun CompactHorizontalWidget(context: Context, state: WidgetSnapshot) {
    val p = state.palette
    val ru = Locale("ru")
    val dayNotes = state.notes.filter { it.date == state.selectedDate.toString() }
    val doneCount = dayNotes.count { it.done }
    val progress = if (dayNotes.isEmpty()) 0f else doneCount.toFloat() / dayNotes.size
    val percent = (progress * 100).toInt()
    val visibleNotes = Note.sortForDisplay(
        dayNotes.filter { state.filter == Note.CATEGORY_ALL || it.category == state.filter }
    )
    val datesWithNotes = state.notes.map { it.date }.toSet()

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
    val stripStart = if (state.selectedDate.dayOfWeek.value <= 5) monday else monday.plusDays(2)
    val stripDays = (0 until 5).map { stripStart.plusDays(it.toLong()) }

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(p.bgRes))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .padding(end = 10.dp),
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
                        fontSize = 10.sp,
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
                        fontSize = 14.sp,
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
                        fontSize = 14.sp,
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
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    text = "$monthShort · $weekdayShort",
                    style = TextStyle(
                        color = ColorProvider(p.textPrimary),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }

            Spacer(GlanceModifier.height(8.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stripDays.forEach { date ->
                    val isSelected = date == state.selectedDate
                    val hasNotes = datesWithNotes.contains(date.toString())
                    val dow = date.format(DateTimeFormatter.ofPattern("EE", ru))
                        .replace(".", "")
                        .replaceFirstChar { it.titlecase(ru) }

                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .then(
                                if (isSelected) {
                                    GlanceModifier.background(ImageProvider(R.drawable.widget_selected_day))
                                } else {
                                    GlanceModifier
                                }
                            )
                            .clickable(
                                actionRunCallback<SelectDateAction>(
                                    actionParametersOf(PARAM_DATE to date.toString())
                                )
                            )
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = dow,
                            style = TextStyle(
                                color = ColorProvider(if (isSelected) Color.White else p.textSecondary),
                                fontSize = 10.sp
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "${date.dayOfMonth}",
                            style = TextStyle(
                                color = ColorProvider(if (isSelected) Color.White else p.textPrimary),
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = if (hasNotes) "•" else " ",
                            style = TextStyle(
                                color = ColorProvider(if (isSelected) Color.White else p.dotColor),
                                fontSize = 9.sp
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
                .padding(start = 10.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${dayPrefix(state.selectedDate, ru)} · ЗАМЕТКИ",
                    style = TextStyle(
                        color = ColorProvider(p.textPrimary),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight()
                )
                Text(
                    text = "$percent%",
                    style = TextStyle(
                        color = ColorProvider(p.textSecondary),
                        fontSize = 10.sp
                    )
                )
                Spacer(GlanceModifier.width(5.dp))
                LinearProgressIndicator(
                    progress = progress,
                    modifier = GlanceModifier.width(38.dp).height(5.dp).cornerRadius(3.dp),
                    color = ColorProvider(p.accent),
                    backgroundColor = ColorProvider(p.progressTrack)
                )
            }

            Spacer(GlanceModifier.height(6.dp))

            Column(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                if (visibleNotes.isEmpty()) {
                    Text(
                        text = "Заметок нет",
                        style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = 11.sp)
                    )
                } else {
                    visibleNotes.take(2).forEach { note ->
                        WidgetNoteItem(note = note, palette = p, compact = true)
                        Spacer(GlanceModifier.height(4.dp))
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
            WidgetMonthCalendar(
                context = context,
                state = state,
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

        Spacer(GlanceModifier.height(10.dp))
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ColorProvider(p.divider))
        ) {}
        Spacer(GlanceModifier.height(10.dp))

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
private fun WidgetMonthCalendar(
    context: Context,
    state: WidgetSnapshot,
    doneCount: Int,
    totalCount: Int,
    ru: Locale
) {
    val p = state.palette
    val today = LocalDate.now()
    val datesWithNotes = state.notes.map { it.date }.toSet()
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
                    fontSize = 14.sp,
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
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .clickable(
                        actionRunCallback<ChangeMonthAction>(
                            actionParametersOf(PARAM_MONTH_DELTA to -1)
                        )
                    )
                    .padding(horizontal = 6.dp)
            )
            Text(
                text = "›",
                style = TextStyle(
                    color = ColorProvider(p.textSecondary),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .clickable(
                        actionRunCallback<ChangeMonthAction>(
                            actionParametersOf(PARAM_MONTH_DELTA to 1)
                        )
                    )
                    .padding(horizontal = 6.dp)
            )

            Spacer(GlanceModifier.width(4.dp))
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
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
            }
        }

        Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp)) {
            listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { dow ->
                Box(
                    modifier = GlanceModifier.defaultWeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dow,
                        style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = 10.sp)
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
                            val hasNotes = datesWithNotes.contains(date.toString())

                            Column(
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .then(
                                        when {
                                            isSelected -> GlanceModifier.background(
                                                ImageProvider(R.drawable.widget_selected_day)
                                            )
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
                                        color = ColorProvider(if (isSelected) Color.White else p.textPrimary),
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = if (hasNotes) "•" else " ",
                                    style = TextStyle(
                                        color = ColorProvider(if (isSelected) Color.White else p.dotColor),
                                        fontSize = 8.sp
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

        val progress = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount
        val percent = (progress * 100).toInt()

        Column(modifier = GlanceModifier.fillMaxWidth().padding(top = 6.dp)) {
            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Прогресс дня · $doneCount из $totalCount",
                    style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = 10.sp),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight()
                )
                Text(
                    text = "$percent%",
                    style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = 10.sp)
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

    Text(
        text = "${dayPrefix(state.selectedDate, ru)} • ЗАМЕТКИ И ДЕЛА",
        style = TextStyle(
            color = ColorProvider(p.textPrimary),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        ),
        maxLines = 1,
        modifier = GlanceModifier.clickable(
            actionStartActivity(openAppIntent(context, state.selectedDate))
        )
    )

    Spacer(GlanceModifier.height(8.dp))

    if (visibleNotes.isEmpty()) {
        Box(
            modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "На этот день заметок нет",
                style = TextStyle(color = ColorProvider(p.textSecondary), fontSize = 12.sp)
            )
        }
    } else {
        LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
            items(visibleNotes, itemId = { it.id }) { note ->
                Column(modifier = GlanceModifier.fillMaxWidth()) {
                    WidgetNoteItem(note = note, palette = p, compact = false)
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
        }
    }

    Spacer(GlanceModifier.height(8.dp))

    WidgetBottomBar(
        context = context,
        state = state,
        compact = false,
        stacked = LocalSize.current.width < 460.dp && LocalSize.current.width > LocalSize.current.height ||
            LocalSize.current.width < 290.dp
    )
}

@Composable
private fun WidgetNoteItem(note: Note, palette: WidgetPalette, compact: Boolean) {
    val toggleAction = actionRunCallback<ToggleNoteDoneAction>(
        actionParametersOf(PARAM_NOTE_ID to note.id)
    )

    if (!note.done && note.isImportant) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(ImageProvider(palette.urgentRes))
                .clickable(toggleAction)
                .padding(start = 10.dp, end = 8.dp, top = if (compact) 5.dp else 7.dp, bottom = if (compact) 5.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_warning),
                contentDescription = "Важно",
                modifier = GlanceModifier.size(if (compact) 13.dp else 15.dp)
            )
            Spacer(GlanceModifier.width(6.dp))
            Text(
                text = note.displayText(),
                style = TextStyle(
                    color = ColorProvider(palette.textPrimary),
                    fontSize = if (compact) 11.sp else 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    } else {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(toggleAction)
                .padding(vertical = if (compact) 3.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (note.done) "✓ " else "• ",
                style = TextStyle(
                    color = ColorProvider(if (note.done) palette.textCompleted else palette.textSecondary),
                    fontSize = if (compact) 11.sp else 12.sp
                )
            )
            Text(
                text = note.displayText(),
                style = TextStyle(
                    color = ColorProvider(if (note.done) palette.textCompleted else palette.textPrimary),
                    fontSize = if (compact) 11.sp else 12.sp,
                    textDecoration = if (note.done) TextDecoration.LineThrough else TextDecoration.None
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WidgetBottomBar(
    context: Context,
    state: WidgetSnapshot,
    compact: Boolean,
    stacked: Boolean
) {
    val p = state.palette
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
                fontSize = if (compact) 10.sp else 11.sp,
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
                .background(ImageProvider(if (active) p.filterActiveRes else p.filterInactiveRes))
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
                    fontSize = 10.sp,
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
