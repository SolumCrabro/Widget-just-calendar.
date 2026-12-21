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
                Note(
                    id = item.optLong("id"),
                    date = item.optString("date"),
                    text = item.optString("text"),
                    done = item.optBoolean("done", false),
                    category = item.optString("category", Note.CATEGORY_PERSONAL),
                    time = rawTime,
                    isImportant = item.optBoolean("isImportant", false),
                    reminderEnabled = item.optBoolean("reminderEnabled", false)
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
            })
        }
        prefs(context).edit().putString(KEY_NOTES, array.toString()).apply()
        CalendarWidgetProvider.updateAll(context)
    }

    fun upsertNote(context: Context, note: Note): List<Note> {
        val current = load(context)
        val existing = current.firstOrNull { it.id == note.id }
        val merged = if (existing != null) {
            note.copy(done = existing.done)
        } else {
            note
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
        val updated = load(context).filterNot { it.id == noteId }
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

    fun loadTheme(context: Context): ThemeMode =
        ThemeMode.fromKey(prefs(context).getString(KEY_THEME, ThemeMode.DARK.key))

    fun saveTheme(context: Context, mode: ThemeMode) {
        prefs(context).edit().putString(KEY_THEME, mode.key).apply()
        CalendarWidgetProvider.updateAll(context)
    }

    fun observeTheme(context: Context): Flow<ThemeMode> = callbackFlow {
        val sp = prefs(context)
        trySend(loadTheme(context))
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_THEME || key == null) {
                trySend(loadTheme(context))
            }
        }
        sp.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { sp.unregisterOnSharedPreferenceChangeListener(listener) }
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
        val themeMode: ThemeMode
    )

    fun loadWidgetState(context: Context): WidgetState = WidgetState(
        notes = load(context),
        selectedDate = loadWidgetDate(context),
        currentMonth = loadWidgetMonth(context),
        filter = loadWidgetFilter(context),
        themeMode = loadTheme(context)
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
