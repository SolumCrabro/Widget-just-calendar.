package com.solumcrabro.justcalendar

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

object NoteStore {
    private const val PREFS = "just_calendar"
    private const val KEY_NOTES = "notes"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_ACCENT = "accent_preset"
    private const val KEY_WIDGET_DAYS_MODE = "widget_days_mode"
    private const val KEY_WIDGET_FONT_SCALE = "widget_font_scale"
    private const val KEY_SHOW_HOLIDAYS = "show_holidays"
    private const val KEY_HOLIDAY_REGION = "holiday_region"
    private const val KEY_READ_DEVICE_CALENDAR = "read_device_calendar"
    private const val KEY_EXPORT_DEVICE_CALENDAR = "export_device_calendar"
    private const val KEY_EXPORT_CALENDAR_ID = "export_calendar_id"
    private const val KEY_WIDGET_DATE = "widget_selected_date"
    private const val KEY_WIDGET_DATE_SET_ON = "widget_selected_date_set_on"
    private const val KEY_WIDGET_MONTH = "widget_month"
    private const val KEY_WIDGET_FILTER = "widget_filter"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context): List<Note> {
        val raw = prefs(context).getString(KEY_NOTES, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val item = array.getJSONObject(i)
                val rawTime = item.optString("time", "").takeIf { it.isNotBlank() }
                val rawEventId = if (item.has("calendarEventId")) item.optLong("calendarEventId", -1L) else -1L
                Note(
                    id = item.optLong("id"),
                    date = item.optString("date"),
                    text = item.optString("text"),
                    done = item.optBoolean("done", false),
                    category = item.optString("category", Note.CATEGORY_PERSONAL),
                    time = rawTime,
                    isImportant = item.optBoolean("isImportant", false),
                    reminderEnabled = item.optBoolean("reminderEnabled", false),
                    calendarEventId = rawEventId.takeIf { it > 0L }
                )
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, notes: List<Note>) {
        val array = JSONArray()
        notes.forEach { note ->
            array.put(JSONObject().apply {
                put("id", note.id)
                put("date", note.date)
                put("text", note.text)
                put("done", note.done)
                put("category", note.category)
                if (!note.time.isNullOrBlank()) put("time", note.time)
                put("isImportant", note.isImportant)
                put("reminderEnabled", note.reminderEnabled)
                note.calendarEventId?.let { put("calendarEventId", it) }
            })
        }
        prefs(context).edit().putString(KEY_NOTES, array.toString()).apply()
        CalendarWidgetProvider.updateAll(context)
    }

    fun upsertNote(context: Context, note: Note): List<Note> {
        val current = load(context)
        val existing = current.firstOrNull { it.id == note.id }
        var merged = if (existing != null) {
            note.copy(
                done = existing.done,
                calendarEventId = existing.calendarEventId ?: note.calendarEventId
            )
        } else {
            note
        }
        val settings = loadSettings(context)
        if (settings.exportToDeviceCalendar && settings.exportCalendarId > 0L) {
            val eventId = DeviceCalendarSync.upsertEvent(context, merged, settings.exportCalendarId)
            if (eventId != merged.calendarEventId) {
                merged = merged.copy(calendarEventId = eventId)
            }
        }
        val updated = if (existing != null) {
            current.map { if (it.id == merged.id) merged else it }
        } else {
            current + merged
        }
        save(context, updated)
        ReminderScheduler.schedule(context, merged)
        return updated
    }

    fun deleteNote(context: Context, noteId: Long): List<Note> {
        val current = load(context)
        val target = current.firstOrNull { it.id == noteId }
        val settings = loadSettings(context)
        if (settings.exportToDeviceCalendar && target?.calendarEventId != null) {
            DeviceCalendarSync.deleteEvent(context, target.calendarEventId)
        }
        val updated = current.filterNot { it.id == noteId }
        ReminderScheduler.cancel(context, noteId)
        save(context, updated)
        return updated
    }

    fun toggleDone(context: Context, noteId: Long): List<Note> {
        val current = load(context)
        var toggled: Note? = null
        val updated = current.map { note ->
            if (note.id == noteId) {
                note.copy(done = !note.done).also { toggled = it }
            } else {
                note
            }
        }
        save(context, updated)
        toggled?.let { ReminderScheduler.schedule(context, it) }
        return updated
    }

    fun markDone(context: Context, noteId: Long): List<Note> {
        val current = load(context)
        var changed: Note? = null
        val updated = current.map { note ->
            if (note.id == noteId && !note.done) {
                note.copy(done = true).also { changed = it }
            } else {
                note
            }
        }
        if (changed != null) {
            save(context, updated)
            ReminderScheduler.cancel(context, noteId)
        }
        return updated
    }

    fun exportAllNotesToDeviceCalendar(context: Context, calendarId: Long): Int {
        if (calendarId <= 0L || !DeviceCalendarSync.hasWritePermission(context)) return 0
        val current = load(context)
        var exportedCount = 0
        val updated = current.map { note ->
            val eventId = DeviceCalendarSync.upsertEvent(context, note, calendarId)
            if (eventId != null && eventId > 0L) {
                exportedCount += 1
                note.copy(calendarEventId = eventId)
            } else {
                note
            }
        }
        if (exportedCount > 0) {
            save(context, updated)
        }
        return exportedCount
    }

    fun observeNotes(context: Context): Flow<List<Note>> = callbackFlow {
        val sp = prefs(context)
        trySend(load(context))
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_NOTES || key == null) {
                trySend(load(context))
            }
        }
        sp.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { sp.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun loadSettings(context: Context): AppSettings {
        val sp = prefs(context)
        return AppSettings(
            themeMode = ThemeMode.fromKey(sp.getString(KEY_THEME, ThemeMode.DARK.key)),
            accent = AccentPreset.fromKey(sp.getString(KEY_ACCENT, AccentPreset.TERRACOTTA.key)),
            widgetDaysMode = WidgetDaysMode.fromKey(sp.getString(KEY_WIDGET_DAYS_MODE, WidgetDaysMode.AUTO.key)),
            widgetFontScale = WidgetFontScale.fromKey(sp.getString(KEY_WIDGET_FONT_SCALE, WidgetFontScale.NORMAL.key)),
            showHolidays = sp.getBoolean(KEY_SHOW_HOLIDAYS, false),
            holidayRegion = HolidayRegion.fromKey(sp.getString(KEY_HOLIDAY_REGION, HolidayRegion.AUTO.key)),
            readDeviceCalendar = sp.getBoolean(KEY_READ_DEVICE_CALENDAR, false),
            exportToDeviceCalendar = sp.getBoolean(KEY_EXPORT_DEVICE_CALENDAR, false),
            exportCalendarId = sp.getLong(KEY_EXPORT_CALENDAR_ID, -1L)
        )
    }

    fun saveSettings(context: Context, settings: AppSettings) {
        prefs(context).edit()
            .putString(KEY_THEME, settings.themeMode.key)
            .putString(KEY_ACCENT, settings.accent.key)
            .putString(KEY_WIDGET_DAYS_MODE, settings.widgetDaysMode.key)
            .putString(KEY_WIDGET_FONT_SCALE, settings.widgetFontScale.key)
            .putBoolean(KEY_SHOW_HOLIDAYS, settings.showHolidays)
            .putString(KEY_HOLIDAY_REGION, settings.holidayRegion.key)
            .putBoolean(KEY_READ_DEVICE_CALENDAR, settings.readDeviceCalendar)
            .putBoolean(KEY_EXPORT_DEVICE_CALENDAR, settings.exportToDeviceCalendar)
            .putLong(KEY_EXPORT_CALENDAR_ID, settings.exportCalendarId)
            .apply()
        CalendarWidgetProvider.updateAll(context)
    }

    fun observeSettings(context: Context): Flow<AppSettings> = callbackFlow {
        val sp = prefs(context)
        trySend(loadSettings(context))
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            trySend(loadSettings(context))
        }
        sp.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { sp.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun loadTheme(context: Context): ThemeMode = loadSettings(context).themeMode

    fun saveTheme(context: Context, mode: ThemeMode) {
        saveSettings(context, loadSettings(context).copy(themeMode = mode))
    }

    fun loadWidgetDate(context: Context): LocalDate {
        val sp = prefs(context)
        val today = LocalDate.now()
        val setOn = sp.getString(KEY_WIDGET_DATE_SET_ON, null)
        if (setOn != null && setOn != today.toString()) {
            return today
        }
        val raw = sp.getString(KEY_WIDGET_DATE, null)
        return runCatching { if (raw != null) LocalDate.parse(raw) else today }
            .getOrElse { today }
    }

    fun saveWidgetDate(context: Context, date: LocalDate) {
        prefs(context).edit()
            .putString(KEY_WIDGET_DATE, date.toString())
            .putString(KEY_WIDGET_DATE_SET_ON, LocalDate.now().toString())
            .putString(KEY_WIDGET_MONTH, YearMonth.from(date).toString())
            .apply()
    }

    fun loadWidgetMonth(context: Context): YearMonth {
        val sp = prefs(context)
        val today = LocalDate.now()
        val setOn = sp.getString(KEY_WIDGET_DATE_SET_ON, null)
        if (setOn != null && setOn != today.toString()) {
            return YearMonth.from(today)
        }
        val raw = sp.getString(KEY_WIDGET_MONTH, null)
        return runCatching { if (raw != null) YearMonth.parse(raw) else YearMonth.from(loadWidgetDate(context)) }
            .getOrElse { YearMonth.now() }
    }

    fun saveWidgetMonth(context: Context, month: YearMonth) {
        prefs(context).edit()
            .putString(KEY_WIDGET_MONTH, month.toString())
            .putString(KEY_WIDGET_DATE_SET_ON, LocalDate.now().toString())
            .apply()
    }

    fun loadWidgetFilter(context: Context): String =
        prefs(context).getString(KEY_WIDGET_FILTER, Note.CATEGORY_ALL) ?: Note.CATEGORY_ALL

    fun saveWidgetFilter(context: Context, filter: String) {
        prefs(context).edit().putString(KEY_WIDGET_FILTER, filter).apply()
    }

    data class WidgetState(
        val notes: List<Note>,
        val selectedDate: LocalDate,
        val currentMonth: YearMonth,
        val filter: String,
        val settings: AppSettings
    )

    fun loadWidgetState(context: Context): WidgetState = WidgetState(
        notes = load(context),
        selectedDate = loadWidgetDate(context),
        currentMonth = loadWidgetMonth(context),
        filter = loadWidgetFilter(context),
        settings = loadSettings(context)
    )

    fun observeWidgetState(context: Context): Flow<WidgetState> = callbackFlow {
        val sp = prefs(context)
        trySend(loadWidgetState(context))
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            trySend(loadWidgetState(context))
        }
        sp.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { sp.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}
