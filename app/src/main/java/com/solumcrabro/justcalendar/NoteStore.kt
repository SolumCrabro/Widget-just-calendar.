package com.solumcrabro.justcalendar

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object NoteStore {
    private const val PREFS = "just_calendar"
    private const val KEY_NOTES = "notes"

    fun load(context: Context): List<Note> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_NOTES, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val item = array.getJSONObject(i)
                Note(
                    id = item.optLong("id"),
                    date = item.optString("date"),
                    text = item.optString("text"),
                    done = item.optBoolean("done"),
                    category = item.optString("category", "Личное")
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
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_NOTES, array.toString()).apply()
        CalendarWidgetProvider.updateAll(context)
    }
}
