package com.solumcrabro.justcalendar

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

object ReminderScheduler {
    const val CHANNEL_ID = "just_calendar_reminders"
    const val ACTION_SHOW_REMINDER = "com.solumcrabro.justcalendar.ACTION_SHOW_REMINDER"
    const val ACTION_MARK_DONE = "com.solumcrabro.justcalendar.ACTION_MARK_DONE"
    const val EXTRA_NOTE_ID = "extra_note_id"
    const val EXTRA_NOTE_DATE = "extra_note_date"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Напоминания календаря",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Уведомления о запланированных делах и заметках"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun schedule(context: Context, note: Note) {
        cancel(context, note.id, dismissNotification = true)
        if (note.done || !note.reminderEnabled || note.time.isNullOrBlank()) return

        val triggerAtMillis = triggerTimeMillis(note) ?: return
        if (triggerAtMillis <= System.currentTimeMillis()) return

        scheduleAlarm(context, note, triggerAtMillis)
    }

    fun cancel(context: Context, noteId: Long, dismissNotification: Boolean = true) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = reminderPendingIntent(context, noteId, null)
        alarmManager.cancel(pending)
        pending.cancel()
        if (dismissNotification) {
            NotificationManagerCompat.from(context).cancel(requestCode(noteId))
        }
    }

    fun rescheduleAll(context: Context, cancelPast: Boolean = false) {
        val now = System.currentTimeMillis()
        NoteStore.load(context).forEach { note ->
            if (!note.done && note.reminderEnabled && !note.time.isNullOrBlank()) {
                val triggerAtMillis = triggerTimeMillis(note)
                if (triggerAtMillis != null && triggerAtMillis > now) {
                    cancel(context, note.id, dismissNotification = false)
                    scheduleAlarm(context, note, triggerAtMillis)
                } else if (cancelPast) {
                    cancel(context, note.id, dismissNotification = false)
                }
            }
        }
    }

    private fun triggerTimeMillis(note: Note): Long? = runCatching {
        val date = LocalDate.parse(note.date)
        val time = LocalTime.parse(note.time)
        ZonedDateTime.of(date, time, ZoneId.systemDefault()).toInstant().toEpochMilli()
    }.getOrNull()

    private fun scheduleAlarm(context: Context, note: Note, triggerAtMillis: Long) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = reminderPendingIntent(context, note.id, note.date)

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        runCatching {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pending
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pending
                )
            }
        }
    }

    fun requestCode(noteId: Long): Int = (noteId xor (noteId ushr 32)).toInt() and 0x7FFFFFFF

    private fun reminderPendingIntent(
        context: Context,
        noteId: Long,
        noteDate: String?
    ): PendingIntent {
        val intent = Intent(context.applicationContext, ReminderReceiver::class.java).apply {
            action = ACTION_SHOW_REMINDER
            putExtra(EXTRA_NOTE_ID, noteId)
            if (noteDate != null) putExtra(EXTRA_NOTE_DATE, noteDate)
        }
        return PendingIntent.getBroadcast(
            context.applicationContext,
            requestCode(noteId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
