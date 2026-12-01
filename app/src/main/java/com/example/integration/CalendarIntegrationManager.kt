package com.example.integration

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AgendaItem
import com.example.data.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class DeviceCalendarEvent(
    val eventId: Long,
    val title: String,
    val description: String,
    val dateKey: String,
    val startTime: String?,
    val endTime: String?,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val calendarName: String,
    val displayColor: Int
)

object CalendarIntegrationManager {
    private const val TAG = "CalendarIntegration"
    private const val ONE_HOUR_MILLIS = 60L * 60L * 1000L
    private const val ONE_DAY_MILLIS = 24L * 60L * 60L * 1000L

    fun hasReadCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun hasWriteCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun hasFullCalendarPermission(context: Context): Boolean =
        hasReadCalendarPermission(context) && hasWriteCalendarPermission(context)

    suspend fun queryEventsForMonth(
        context: Context,
        monthKey: String,
        excludedEventIds: Set<Long> = emptySet()
    ): List<DeviceCalendarEvent> = withContext(Dispatchers.IO) {
        if (!hasReadCalendarPermission(context)) return@withContext emptyList()
        val (startDateKey, endDateKey) = Formatters.monthRangeDateKeys(monthKey)
        val rangeStart = (Formatters.dateKeyToEpochMillis(startDateKey, "00:00") ?: return@withContext emptyList()) - ONE_DAY_MILLIS
        val rangeEnd = (Formatters.dateKeyToEpochMillis(endDateKey, "23:59") ?: return@withContext emptyList()) + ONE_DAY_MILLIS
        queryInstancesInRange(context, rangeStart, rangeEnd, excludedEventIds)
    }

    private fun queryInstancesInRange(
        context: Context,
        startMillis: Long,
        endMillis: Long,
        excludedEventIds: Set<Long>
    ): List<DeviceCalendarEvent> {
        val events = mutableListOf<DeviceCalendarEvent>()
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startMillis)
        ContentUris.appendId(builder, endMillis)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.DISPLAY_COLOR
        )

        val selection = "${CalendarContract.Instances.VISIBLE} = 1"
        val sortOrder = "${CalendarContract.Instances.BEGIN} ASC"

        try {
            context.contentResolver.query(
                builder.build(),
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idxId = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val idxTitle = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val idxDesc = cursor.getColumnIndex(CalendarContract.Instances.DESCRIPTION)
                val idxBegin = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val idxEnd = cursor.getColumnIndex(CalendarContract.Instances.END)
                val idxAllDay = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                val idxCalName = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)
                val idxColor = cursor.getColumnIndex(CalendarContract.Instances.DISPLAY_COLOR)

                while (cursor.moveToNext()) {
                    val eventId = if (idxId >= 0) cursor.getLong(idxId) else continue
                    if (eventId in excludedEventIds) continue
                    val title = if (idxTitle >= 0) cursor.getString(idxTitle).orEmpty().trim() else ""
                    if (title.isBlank()) continue
                    val description = if (idxDesc >= 0) cursor.getString(idxDesc).orEmpty().trim() else ""
                    val begin = if (idxBegin >= 0) cursor.getLong(idxBegin) else 0L
                    val end = if (idxEnd >= 0) cursor.getLong(idxEnd) else begin + ONE_HOUR_MILLIS
                    val allDay = idxAllDay >= 0 && cursor.getInt(idxAllDay) == 1
                    val calName = if (idxCalName >= 0) cursor.getString(idxCalName).orEmpty().ifBlank { "Kalender" } else "Kalender"
                    val displayColor = if (idxColor >= 0) cursor.getInt(idxColor) else 0xFF1E5F74.toInt()

                    // CalendarContract stores all-day event timestamps at UTC midnight
                    val calTz = if (allDay) TimeZone.getTimeZone("UTC") else TimeZone.getDefault()
                    val startCal = Calendar.getInstance(calTz).apply { timeInMillis = begin }
                    val dateKey = Formatters.dateKeyFromCalendar(startCal)
                    val startTimeLabel = if (allDay) null else Formatters.formatClockFromCalendar(startCal)
                    val endTimeLabel = if (allDay || end <= begin) {
                        null
                    } else {
                        val endCal = Calendar.getInstance(calTz).apply { timeInMillis = end }
                        Formatters.formatClockFromCalendar(endCal)
                    }

                    events.add(
                        DeviceCalendarEvent(
                            eventId = eventId,
                            title = title,
                            description = description,
                            dateKey = dateKey,
                            startTime = startTimeLabel,
                            endTime = endTimeLabel,
                            startMillis = begin,
                            endMillis = end,
                            allDay = allDay,
                            calendarName = calName,
                            displayColor = displayColor
                        )
                    )
                }
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "Calendar read permission denied", se)
        } catch (e: Exception) {
            Log.w(TAG, "Failed querying device calendar instances", e)
        }
        return events
    }

    suspend fun upsertAgendaEvent(
        context: Context,
        title: String,
        notes: String,
        dateKey: String,
        startTime: String?,
        endTime: String?,
        category: String,
        existingEventId: Long?,
        reminderMinutes: Int? = 15
    ): Long? = withContext(Dispatchers.IO) {
        if (!hasWriteCalendarPermission(context)) return@withContext null
        val calendarId = findWritableCalendarId(context) ?: return@withContext null

        val isAllDay = startTime.isNullOrBlank()
        val startMillis: Long
        val endMillis: Long
        val eventTimeZone: String

        if (isAllDay) {
            startMillis = Formatters.dateKeyToEpochMillis(dateKey, null, utc = true) ?: return@withContext null
            endMillis = startMillis + ONE_DAY_MILLIS
            eventTimeZone = "UTC"
        } else {
            startMillis = Formatters.dateKeyToEpochMillis(dateKey, startTime, utc = false) ?: return@withContext null
            val parsedEnd = Formatters.dateKeyToEpochMillis(dateKey, endTime, utc = false)
            endMillis = if (parsedEnd != null && parsedEnd > startMillis) parsedEnd else startMillis + ONE_HOUR_MILLIS
            eventTimeZone = TimeZone.getDefault().id
        }

        val fullDescription = buildString {
            if (notes.isNotBlank()) {
                append(notes.trim())
                append("\n\n")
            }
            append("Kategori: $category • Disinkronkan dari SakuHari")
        }

        val values = ContentValues().apply {
            put(CalendarContract.Events.TITLE, title.trim())
            put(CalendarContract.Events.DESCRIPTION, fullDescription)
            put(CalendarContract.Events.DTSTART, startMillis)
            put(CalendarContract.Events.DTEND, endMillis)
            put(CalendarContract.Events.ALL_DAY, if (isAllDay) 1 else 0)
            put(CalendarContract.Events.EVENT_TIMEZONE, eventTimeZone)
        }

        return@withContext try {
            if (existingEventId != null && existingEventId > 0L) {
                val updateUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingEventId)
                val updatedRows = context.contentResolver.update(updateUri, values, null, null)
                if (updatedRows > 0) {
                    return@withContext existingEventId
                }
            }
            values.put(CalendarContract.Events.CALENDAR_ID, calendarId)
            val insertedUri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            val newId = insertedUri?.lastPathSegment?.toLongOrNull()
            if (newId != null && reminderMinutes != null && reminderMinutes >= 0) {
                runCatching {
                    val reminderValues = ContentValues().apply {
                        put(CalendarContract.Reminders.EVENT_ID, newId)
                        put(CalendarContract.Reminders.MINUTES, reminderMinutes)
                        put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                    }
                    context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, reminderValues)
                }
            }
            newId
        } catch (se: SecurityException) {
            Log.w(TAG, "Calendar write permission denied", se)
            null
        } catch (e: Exception) {
            Log.w(TAG, "Failed upserting calendar event", e)
            null
        }
    }

    suspend fun deleteCalendarEvent(context: Context, eventId: Long): Boolean = withContext(Dispatchers.IO) {
        if (!hasWriteCalendarPermission(context) || eventId <= 0L) return@withContext false
        return@withContext try {
            val deleteUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            context.contentResolver.delete(deleteUri, null, null) > 0
        } catch (e: Exception) {
            Log.w(TAG, "Failed deleting calendar event $eventId", e)
            false
        }
    }

    private fun findWritableCalendarId(context: Context): Long? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.VISIBLE
        )
        val selection = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?"
        val selectionArgs = arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString())

        return try {
            var fallbackId: Long? = null
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                val idxId = cursor.getColumnIndex(CalendarContract.Calendars._ID)
                val idxPrimary = cursor.getColumnIndex(CalendarContract.Calendars.IS_PRIMARY)
                val idxVisible = cursor.getColumnIndex(CalendarContract.Calendars.VISIBLE)
                while (cursor.moveToNext()) {
                    val id = if (idxId >= 0) cursor.getLong(idxId) else continue
                    val isPrimary = idxPrimary >= 0 && cursor.getInt(idxPrimary) == 1
                    val isVisible = idxVisible < 0 || cursor.getInt(idxVisible) == 1
                    if (isPrimary && isVisible) return id
                    if (fallbackId == null && isVisible) fallbackId = id
                }
            }
            fallbackId
        } catch (e: Exception) {
            Log.w(TAG, "Failed finding writable calendar", e)
            null
        }
    }

    /**
     * Builds a zero-permission Intent that opens the user's Calendar app pre-filled with the event.
     */
    fun buildInsertEventIntent(
        title: String,
        notes: String,
        dateKey: String,
        startTime: String?,
        endTime: String?,
        category: String = "Pribadi"
    ): Intent {
        val isAllDay = startTime.isNullOrBlank()
        val beginMillis = if (isAllDay) {
            Formatters.dateKeyToEpochMillis(dateKey, "09:00", utc = false) ?: System.currentTimeMillis()
        } else {
            Formatters.dateKeyToEpochMillis(dateKey, startTime, utc = false) ?: System.currentTimeMillis()
        }
        val endMillis = if (isAllDay) {
            beginMillis + ONE_HOUR_MILLIS
        } else {
            val parsedEnd = Formatters.dateKeyToEpochMillis(dateKey, endTime, utc = false)
            if (parsedEnd != null && parsedEnd > beginMillis) parsedEnd else beginMillis + ONE_HOUR_MILLIS
        }
        val description = buildString {
            if (notes.isNotBlank()) {
                append(notes.trim())
                append("\n")
            }
            append("Kategori: $category (SakuHari)")
        }
        return Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title.trim())
            putExtra(CalendarContract.Events.DESCRIPTION, description)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
            putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, isAllDay)
        }
    }

    fun buildOpenCalendarIntent(dateKey: String): Intent {
        val millis = Formatters.dateKeyToEpochMillis(dateKey, "08:00") ?: System.currentTimeMillis()
        val uri = CalendarContract.CONTENT_URI.buildUpon()
            .appendPath("time")
            .appendPath(millis.toString())
            .build()
        return Intent(Intent.ACTION_VIEW).setData(uri)
    }

    fun launchInsertEvent(
        context: Context,
        title: String,
        notes: String,
        dateKey: String,
        startTime: String?,
        endTime: String?,
        category: String = "Pribadi"
    ): Boolean = runCatching {
        val intent = buildInsertEventIntent(title, notes, dateKey, startTime, endTime, category)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun launchInsertEvent(context: Context, item: AgendaItem): Boolean =
        launchInsertEvent(
            context = context,
            title = item.title,
            notes = item.notes,
            dateKey = item.dateKey,
            startTime = item.startTime,
            endTime = item.endTime,
            category = item.category
        )

    fun openCalendarAtDate(context: Context, dateKey: String): Boolean = runCatching {
        val intent = buildOpenCalendarIntent(dateKey)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun formatEventTimeRange(event: DeviceCalendarEvent): String {
        if (event.allDay || event.startTime.isNullOrBlank()) return "Sepanjang hari"
        return if (!event.endTime.isNullOrBlank()) {
            String.format(Locale.US, "%s–%s", event.startTime, event.endTime)
        } else {
            event.startTime
        }
    }
}
