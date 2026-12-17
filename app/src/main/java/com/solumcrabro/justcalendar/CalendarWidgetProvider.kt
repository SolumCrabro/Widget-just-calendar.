package com.solumcrabro.justcalendar

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class CalendarWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id -> updateOne(context, manager, id) }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, CalendarWidgetProvider::class.java)
            )
            ids.forEach { updateOne(context, manager, it) }
        }

        private fun updateOne(context: Context, manager: AppWidgetManager, id: Int) {
            val now = LocalDate.now()
            val locale = Locale("ru")
            val month = now.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
                .uppercase(locale)
            val first = now.withDayOfMonth(1)
            val offset = first.dayOfWeek.value - 1
            val days = first.lengthOfMonth()
            val cells = buildString {
                append("ПН   ВТ   СР   ЧТ   ПТ   СБ   ВС\n")
                repeat(offset) { append("     ") }
                for (day in 1..days) {
                    append(day.toString().padStart(2, ' '))
                    if ((offset + day) % 7 == 0) append('\n') else append("   ")
                }
            }
            val notes = NoteStore.load(context)
            val todayNotes = notes.filter { it.date == now.toString() }
            val noteText = if (todayNotes.isEmpty()) "На сегодня заметок нет" else
                todayNotes.joinToString("\n") { (if (it.done) "✓ " else "• ") + it.text }
            val views = RemoteViews(context.packageName, R.layout.calendar_widget).apply {
                setTextViewText(R.id.widget_month, month)
                setTextViewText(R.id.widget_dates, cells)
                setTextViewText(R.id.widget_notes, noteText)
                val intent = PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_month, intent)
                setOnClickPendingIntent(R.id.widget_dates, intent)
                setOnClickPendingIntent(R.id.widget_notes, intent)
            }
            manager.updateAppWidget(id, views)
        }
    }
}
