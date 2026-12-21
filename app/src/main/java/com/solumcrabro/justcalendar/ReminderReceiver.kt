package com.solumcrabro.justcalendar

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val noteId = intent.getLongExtra(ReminderScheduler.EXTRA_NOTE_ID, -1L)
        if (noteId == -1L) return

        when (intent.action) {
            ReminderScheduler.ACTION_MARK_DONE -> {
                NoteStore.markDone(context, noteId)
                NotificationManagerCompat.from(context).cancel(ReminderScheduler.requestCode(noteId))
            }

            ReminderScheduler.ACTION_SHOW_REMINDER -> {
                val note = NoteStore.load(context).firstOrNull { it.id == noteId } ?: return
                if (note.done) return

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    return
                }

                ReminderScheduler.ensureChannel(context)

                val notifId = ReminderScheduler.requestCode(noteId)
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(MainActivity.EXTRA_DATE, note.date)
                }
                val openPending = PendingIntent.getActivity(
                    context,
                    notifId,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val doneIntent = Intent(context, ReminderReceiver::class.java).apply {
                    action = ReminderScheduler.ACTION_MARK_DONE
                    putExtra(ReminderScheduler.EXTRA_NOTE_ID, note.id)
                }
                val donePending = PendingIntent.getBroadcast(
                    context,
                    notifId xor 0x5555,
                    doneIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val title = buildString {
                    if (note.isImportant) append("Важное дело") else append("Напоминание")
                    if (!note.time.isNullOrBlank()) append(" · ").append(note.time)
                }

                val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(title)
                    .setContentText(note.text)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(note.text))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(openPending)
                    .addAction(0, "Выполнено", donePending)
                    .build()

                NotificationManagerCompat.from(context).notify(notifId, notification)
            }
        }
    }
}
