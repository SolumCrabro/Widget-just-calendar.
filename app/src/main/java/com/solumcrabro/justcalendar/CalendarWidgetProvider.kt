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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        updateOne(context, manager, appWidgetId)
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
            val options = manager.getAppWidgetOptions(id)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            val compact = width < 220 || height < 145
            val now = LocalDate.now()
            val locale = Locale("ru")
            val month = now.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
                .uppercase(locale)
            val first = now.withDayOfMonth(1)
            val offset = first.dayOfWeek.value - 1
            val days = first.lengthOfMonth()
            val cells = if (compact) {
                now.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))
            } else buildString {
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
                setViewPadding(R.id.widget_root, if (compact) 8 else 16, if (compact) 8 else 16, if (compact) 8 else 16, if (compact) 8 else 16)
                setViewVisibility(R.id.widget_open, if (compact) android.view.View.GONE else android.view.View.VISIBLE)
                setInt(R.id.widget_notes, "setMaxLines", if (compact) 1 else 4)
                setTextViewTextSize(R.id.widget_month, android.util.TypedValue.COMPLEX_UNIT_SP, if (compact) 14f else 18f)
                setTextViewTextSize(R.id.widget_dates, android.util.TypedValue.COMPLEX_UNIT_SP, if (compact) 13f else 14f)
                setTextViewTextSize(R.id.widget_notes, android.util.TypedValue.COMPLEX_UNIT_SP, if (compact) 11f else 13f)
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
