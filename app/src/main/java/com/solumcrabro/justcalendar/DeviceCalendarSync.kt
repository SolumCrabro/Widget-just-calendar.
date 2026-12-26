package com.solumcrabro.justcalendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.TimeZone

data class DeviceCalendarInfo(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val isPrimary: Boolean
)

data class DeviceCalendarEvent(
    val id: Long,
    val date: LocalDate,
    val title: String,
    val time: String?,
    val calendarName: String
)

object DeviceCalendarSync {

    private const val OWNED_EVENT_DESCRIPTION_PREFIX = "Just Calendar • "

    fun hasReadPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

    fun hasWritePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

    fun listWritableCalendars(context: Context): List<DeviceCalendarInfo> {
        if (!hasReadPermission(context)) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.IS_PRIMARY
        )
        val selection = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${CalendarContract.Calendars.VISIBLE} = 1"
        val args = arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString())

        val result = mutableListOf<DeviceCalendarInfo>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                args,
                "${CalendarContract.Calendars.IS_PRIMARY} DESC, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val accIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                val primaryIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.IS_PRIMARY)
                while (cursor.moveToNext()) {
                    result += DeviceCalendarInfo(
                        id = cursor.getLong(idIdx),
                        displayName = cursor.getString(nameIdx) ?: "Календарь",
                        accountName = cursor.getString(accIdx) ?: "",
                        isPrimary = cursor.getInt(primaryIdx) == 1
                    )
                }
            }
        }
        return result
    }

    fun loadEventsInRange(
        context: Context,
        start: LocalDate,
        end: LocalDate,
        excludeEventIds: Set<Long> = emptySet()
    ): List<DeviceCalendarEvent> {
        if (!hasReadPermission(context)) return emptyList()
        val zone = ZoneId.systemDefault()
        val events = mutableListOf<DeviceCalendarEvent>()
        val seenKeys = hashSetOf<Triple<Long, LocalDate, String?>>()
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
        runCatching {
            val startMillis = start.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val endMillis = end.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()

            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, startMillis)
            ContentUris.appendId(builder, endMillis)

            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.CALENDAR_DISPLAY_NAME
            )

            context.contentResolver.query(
                builder.build(),
                projection,
                "${CalendarContract.Instances.VISIBLE} = 1",
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val calIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val eventId = cursor.getLong(idIdx)
                    if (eventId in excludeEventIds) continue
                    val title = cursor.getString(titleIdx)?.trim().orEmpty()
                    if (title.isEmpty()) continue
                    val begin = cursor.getLong(beginIdx)
                    val endMillisEvent = cursor.getLong(endIdx)
                    val isAllDay = cursor.getInt(allDayIdx) == 1
                    val calName = cursor.getString(calIdx) ?: "Календарь"

                    val eventStartDate: LocalDate
                    val eventEndDate: LocalDate
                    val eventTime: String?
                    if (isAllDay) {
                        eventStartDate = Instant.ofEpochMilli(begin).atZone(ZoneOffset.UTC).toLocalDate()
                        val rawEnd = if (endMillisEvent > begin) {
                            Instant.ofEpochMilli(endMillisEvent).atZone(ZoneOffset.UTC).toLocalDate().minusDays(1)
                        } else {
                            eventStartDate
                        }
                        eventEndDate = if (rawEnd.isBefore(eventStartDate)) eventStartDate else rawEnd
                        eventTime = null
                    } else {
                        val startZdt = Instant.ofEpochMilli(begin).atZone(zone)
                        eventStartDate = startZdt.toLocalDate()
                        val rawEnd = if (endMillisEvent > begin) {
                            Instant.ofEpochMilli(endMillisEvent - 1L).atZone(zone).toLocalDate()
                        } else {
                            eventStartDate
                        }
                        eventEndDate = if (rawEnd.isBefore(eventStartDate)) eventStartDate else rawEnd
                        eventTime = startZdt.toLocalTime().format(timeFmt)
                    }

                    val clampedStart = if (eventStartDate.isBefore(start)) start else eventStartDate
                    val clampedEnd = if (eventEndDate.isAfter(end)) end else eventEndDate
                    var day = clampedStart
                    while (!day.isAfter(clampedEnd)) {
                        val dayTime = if (day == eventStartDate) eventTime else null
                        if (seenKeys.add(Triple(eventId, day, dayTime))) {
                            events += DeviceCalendarEvent(
                                id = eventId,
                                date = day,
                                title = title,
                                time = dayTime,
                                calendarName = calName
                            )
                        }
                        day = day.plusDays(1)
                    }
                }
            }
        }
        return events
    }

    fun isCalendarWritable(context: Context, calendarId: Long): Boolean {
        if (calendarId <= 0L || !hasReadPermission(context)) return false
        return runCatching {
            val selection =
                "${CalendarContract.Calendars._ID} = ? AND " +
                    "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND " +
                    "${CalendarContract.Calendars.DELETED} = 0"
            val args = arrayOf(
                calendarId.toString(),
                CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()
            )
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(CalendarContract.Calendars._ID),
                selection,
                args,
                null
            )?.use { cursor -> cursor.moveToFirst() } ?: false
        }.getOrDefault(false)
    }

    private fun ownedEventCalendarId(context: Context, eventId: Long): Long? {
        if (!hasReadPermission(context) || eventId <= 0L) return null
        return runCatching {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            context.contentResolver.query(
                uri,
                arrayOf(CalendarContract.Events.DESCRIPTION, CalendarContract.Events.CALENDAR_ID),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst() &&
                    cursor.getString(0)?.startsWith(OWNED_EVENT_DESCRIPTION_PREFIX) == true
                ) {
                    cursor.getLong(1)
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    fun upsertEvent(context: Context, note: Note, calendarId: Long): Long? {
        if (!hasWritePermission(context) || !isCalendarWritable(context, calendarId)) return note.calendarEventId
        val date = runCatching { LocalDate.parse(note.date) }.getOrNull() ?: return note.calendarEventId
        val parsedTime = note.time?.let { runCatching { LocalTime.parse(it) }.getOrNull() }

        return runCatching {
            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, note.text)
                put(CalendarContract.Events.DESCRIPTION, "$OWNED_EVENT_DESCRIPTION_PREFIX${note.category}")
                if (parsedTime == null) {
                    val startUtc = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    val endUtc = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    put(CalendarContract.Events.DTSTART, startUtc)
                    put(CalendarContract.Events.DTEND, endUtc)
                    put(CalendarContract.Events.ALL_DAY, 1)
                    put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
                } else {
                    val zone = ZoneId.systemDefault()
                    val start = ZonedDateTime.of(date, parsedTime, zone).toInstant().toEpochMilli()
                    val end = start + 60L * 60L * 1000L
                    put(CalendarContract.Events.DTSTART, start)
                    put(CalendarContract.Events.DTEND, end)
                    put(CalendarContract.Events.ALL_DAY, 0)
                    put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
                }
            }
            val existingId = note.calendarEventId
            val existingCalendarId = if (existingId != null && existingId > 0L) {
                ownedEventCalendarId(context, existingId)
            } else {
                null
            }
            if (existingId != null && existingCalendarId == calendarId) {
                val updateUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingId)
                val updated = context.contentResolver.update(updateUri, values, null, null)
                if (updated > 0) return@runCatching existingId
            }
            val inserted = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            val newId = inserted?.lastPathSegment?.toLongOrNull()
            if (newId != null && existingId != null && existingCalendarId != null && existingCalendarId != calendarId) {
                runCatching {
                    val oldUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingId)
                    context.contentResolver.delete(oldUri, null, null)
                }
            }
            newId
        }.getOrNull() ?: note.calendarEventId
    }

    fun deleteEvent(context: Context, eventId: Long?) {
        if (eventId == null || eventId <= 0L || !hasWritePermission(context)) return
        if (ownedEventCalendarId(context, eventId) == null) return
        runCatching {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            context.contentResolver.delete(uri, null, null)
        }
    }
}
