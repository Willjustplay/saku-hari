package com.example.integration

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.Formatters
import java.util.Calendar
import java.util.Locale

data class AlarmScheduleResult(
    val scheduled: Boolean,
    val triggerMillis: Long? = null,
    val isExact: Boolean = false,
    val message: String? = null
)

object AlarmIntegrationManager {
    private const val TAG = "AlarmIntegration"

    const val CHANNEL_ALARM = "sakuhari_alarm_channel"
    const val CHANNEL_REMINDER = "sakuhari_reminder_channel"

    const val ACTION_AGENDA_ALARM = "com.example.sakuhari.ACTION_AGENDA_ALARM"
    const val ACTION_DAILY_FINANCE_ALARM = "com.example.sakuhari.ACTION_DAILY_FINANCE_ALARM"
    const val ACTION_DISMISS_ALARM = "com.example.sakuhari.ACTION_DISMISS_ALARM"
    const val ACTION_SNOOZE_ALARM = "com.example.sakuhari.ACTION_SNOOZE_ALARM"

    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_NOTES = "extra_notes"
    const val EXTRA_LOUD_ALARM = "extra_loud_alarm"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_OPEN_TAB = "extra_open_tab"

    private const val DAILY_FINANCE_REQUEST_CODE = 1_001
    private const val DAILY_FINANCE_NOTIFICATION_ID = 1_002
    private const val TEST_ALARM_NOTIFICATION_ID = 1_003

    val leadTimeOptions: List<Pair<Int, String>> = listOf(
        0 to "Tepat waktu",
        5 to "5 mnt sebelum",
        15 to "15 mnt sebelum",
        30 to "30 mnt sebelum",
        60 to "1 jam sebelum"
    )

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarmAudio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            context.getString(R.string.channel_alarm_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_alarm_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 450L, 250L, 450L, 250L, 650L)
            setSound(alarmSound, alarmAudio)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDER,
            context.getString(R.string.channel_reminder_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_reminder_desc)
            enableVibration(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(alarmChannel)
        manager.createNotificationChannel(reminderChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun buildExactAlarmSettingsIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    fun openExactAlarmSettings(context: Context): Boolean {
        val intent = buildExactAlarmSettingsIntent(context) ?: return false
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Computes the exact trigger timestamp for an agenda item's alarm.
     * Returns null if date/time is invalid or already in the past relative to [nowMillis].
     */
    fun computeAlarmTriggerMillis(
        dateKey: String,
        startTime: String?,
        customAlarmTime: String?,
        offsetMinutes: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        val effectiveTime = when {
            !startTime.isNullOrBlank() -> startTime
            !customAlarmTime.isNullOrBlank() -> customAlarmTime
            else -> "08:00"
        }
        val baseMillis = Formatters.dateKeyToEpochMillis(dateKey, effectiveTime) ?: return null
        val appliedOffset = if (!startTime.isNullOrBlank()) offsetMinutes.coerceAtLeast(0) else 0
        val triggerMillis = baseMillis - appliedOffset * 60_000L
        return if (triggerMillis > nowMillis) triggerMillis else null
    }

    /**
     * Computes (hour, minute) suitable for Android's AlarmClock.ACTION_SET_ALARM.
     */
    fun extractAlarmHourMinute(
        startTime: String?,
        customAlarmTime: String?,
        offsetMinutes: Int = 0
    ): Pair<Int, Int> {
        val baseMinutes = Formatters.parseTimeMinutes(startTime)
            ?: Formatters.parseTimeMinutes(customAlarmTime)
            ?: (8 * 60)
        val appliedOffset = if (!startTime.isNullOrBlank()) offsetMinutes.coerceAtLeast(0) else 0
        val normalized = ((baseMinutes - appliedOffset) % 1440 + 1440) % 1440
        return (normalized / 60) to (normalized % 60)
    }

    fun computeNextDailyTriggerMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    fun formatCountdown(triggerMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diffMillis = triggerMillis - nowMillis
        if (diffMillis <= 0L) return "Segera"
        val totalMinutes = (diffMillis + 59_999L) / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            totalMinutes < 60L -> "Dalam $totalMinutes mnt"
            hours < 24L && minutes == 0L -> "Dalam $hours jam"
            hours < 24L -> "Dalam $hours jam $minutes mnt"
            else -> {
                val cal = Calendar.getInstance().apply { timeInMillis = triggerMillis }
                val days = hours / 24L
                val timeStr = Formatters.formatClockFromCalendar(cal)
                if (days == 1L) "Besok, $timeStr" else "$days hari lagi, $timeStr"
            }
        }
    }

    fun requestCodeForTask(taskId: String): Int =
        ((taskId.hashCode() and 0x0FFF_FFFF) * 4) + 10_000

    fun scheduleAgendaAlarm(
        context: Context,
        taskId: String,
        title: String,
        notes: String,
        dateKey: String,
        startTime: String?,
        meta: AgendaLocalMeta
    ): AlarmScheduleResult {
        ensureNotificationChannels(context)
        if (!meta.alarmEnabled) {
            cancelAgendaAlarm(context, taskId)
            return AlarmScheduleResult(scheduled = false)
        }

        val triggerMillis = computeAlarmTriggerMillis(
            dateKey = dateKey,
            startTime = startTime,
            customAlarmTime = meta.customAlarmTime,
            offsetMinutes = meta.alarmOffsetMinutes
        ) ?: run {
            cancelAgendaAlarm(context, taskId)
            return AlarmScheduleResult(
                scheduled = false,
                message = "Waktu alarm sudah lewat; agenda tetap disimpan."
            )
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return AlarmScheduleResult(scheduled = false, message = "Layanan alarm perangkat tidak tersedia.")

        val requestCode = requestCodeForTask(taskId)
        val alarmIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_AGENDA_ALARM
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_NOTES, notes)
            putExtra(EXTRA_LOUD_ALARM, meta.loudAlarm)
            putExtra(EXTRA_NOTIFICATION_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isExact = scheduleWithBestStrategy(
            context = context,
            alarmManager = alarmManager,
            triggerMillis = triggerMillis,
            loudAlarm = meta.loudAlarm,
            pendingIntent = pendingIntent,
            openTab = "AGENDA",
            requestCode = requestCode
        )

        return AlarmScheduleResult(
            scheduled = true,
            triggerMillis = triggerMillis,
            isExact = isExact
        )
    }

    fun cancelAgendaAlarm(context: Context, taskId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = requestCodeForTask(taskId)
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_AGENDA_ALARM
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
        NotificationManagerCompat.from(context).cancel(requestCode)
    }

    fun scheduleSnoozeAlarm(
        context: Context,
        taskId: String,
        title: String,
        notes: String,
        loudAlarm: Boolean,
        snoozeMinutes: Int = 10
    ) {
        ensureNotificationChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L
        val requestCode = requestCodeForTask("${taskId}_snooze")
        val alarmIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_AGENDA_ALARM
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_NOTES, notes)
            putExtra(EXTRA_LOUD_ALARM, loudAlarm)
            putExtra(EXTRA_NOTIFICATION_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleWithBestStrategy(
            context = context,
            alarmManager = alarmManager,
            triggerMillis = triggerMillis,
            loudAlarm = loudAlarm,
            pendingIntent = pendingIntent,
            openTab = "AGENDA",
            requestCode = requestCode
        )
    }

    fun scheduleDailyFinanceReminder(context: Context, hour: Int, minute: Int): Long {
        ensureNotificationChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return computeNextDailyTriggerMillis(hour, minute)
        val triggerMillis = computeNextDailyTriggerMillis(hour, minute)
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_DAILY_FINANCE_ALARM
            putExtra(EXTRA_NOTIFICATION_ID, DAILY_FINANCE_NOTIFICATION_ID)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            DAILY_FINANCE_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleWithBestStrategy(
            context = context,
            alarmManager = alarmManager,
            triggerMillis = triggerMillis,
            loudAlarm = false,
            pendingIntent = pendingIntent,
            openTab = "FINANCE",
            requestCode = DAILY_FINANCE_REQUEST_CODE
        )
        return triggerMillis
    }

    fun cancelDailyFinanceReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_DAILY_FINANCE_ALARM
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            DAILY_FINANCE_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
        NotificationManagerCompat.from(context).cancel(DAILY_FINANCE_NOTIFICATION_ID)
    }

    fun rescheduleAllStoredAlarms(context: Context) {
        ensureNotificationChannels(context)
        val store = IntegrationPrefsStore.getInstance(context)
        val settings = store.settings.value
        if (settings.dailyFinanceAlarmEnabled) {
            scheduleDailyFinanceReminder(
                context,
                settings.dailyFinanceAlarmHour,
                settings.dailyFinanceAlarmMinute
            )
        }
        val now = System.currentTimeMillis()
        store.getAllAgendaMeta().values.forEach { meta ->
            if (meta.alarmEnabled && meta.cachedDateKey.isNotBlank() && meta.cachedTitle.isNotBlank()) {
                val trigger = computeAlarmTriggerMillis(
                    dateKey = meta.cachedDateKey,
                    startTime = meta.cachedStartTime,
                    customAlarmTime = meta.customAlarmTime,
                    offsetMinutes = meta.alarmOffsetMinutes,
                    nowMillis = now
                )
                if (trigger != null) {
                    scheduleAgendaAlarm(
                        context = context,
                        taskId = meta.taskId,
                        title = meta.cachedTitle,
                        notes = meta.cachedNotes,
                        dateKey = meta.cachedDateKey,
                        startTime = meta.cachedStartTime,
                        meta = meta
                    )
                }
            }
        }
    }

    fun showAlarmNotification(
        context: Context,
        notificationId: Int,
        taskId: String,
        title: String,
        body: String,
        loudAlarm: Boolean,
        openTab: String
    ): Boolean {
        ensureNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false

        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_TAB, openTab)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notificationId,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, AlarmActionReceiver::class.java).apply {
            action = ACTION_DISMISS_ALARM
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val dismissPending = PendingIntent.getBroadcast(
            context,
            notificationId + 1,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(
            context,
            if (loudAlarm) CHANNEL_ALARM else CHANNEL_REMINDER
        )
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentPending)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(if (loudAlarm) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (loudAlarm) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .addAction(0, context.getString(R.string.action_dismiss_alarm), dismissPending)

        if (taskId.isNotBlank()) {
            val snoozeIntent = Intent(context, AlarmActionReceiver::class.java).apply {
                action = ACTION_SNOOZE_ALARM
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_TASK_ID, taskId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_NOTES, body)
                putExtra(EXTRA_LOUD_ALARM, loudAlarm)
            }
            val snoozePending = PendingIntent.getBroadcast(
                context,
                notificationId + 2,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, context.getString(R.string.action_snooze_10), snoozePending)
        }

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "Notification permission denied", se)
            false
        }
    }

    fun triggerTestAlarmNotification(context: Context, loudAlarm: Boolean = true): Boolean =
        showAlarmNotification(
            context = context,
            notificationId = TEST_ALARM_NOTIFICATION_ID,
            taskId = "test_alarm",
            title = "Uji Alarm SakuHari",
            body = "Koneksi alarm & pengingat aktif! Ketuk untuk membuka jadwal Anda.",
            loudAlarm = loudAlarm,
            openTab = "AGENDA"
        )

    /**
     * Builds an Intent that directly creates an alarm inside the user's native Clock / Alarm app.
     */
    fun buildSystemClockAlarmIntent(
        hour: Int,
        minute: Int,
        message: String,
        skipUi: Boolean = false
    ): Intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
        putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
        putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
        putExtra(AlarmClock.EXTRA_MESSAGE, message.trim().ifBlank { "Pengingat SakuHari" })
        putExtra(AlarmClock.EXTRA_SKIP_UI, skipUi)
    }

    fun openSystemClockAlarm(
        context: Context,
        hour: Int,
        minute: Int,
        message: String
    ): Boolean = runCatching {
        val intent = buildSystemClockAlarmIntent(hour, minute, message, skipUi = false)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    private fun scheduleWithBestStrategy(
        context: Context,
        alarmManager: AlarmManager,
        triggerMillis: Long,
        loudAlarm: Boolean,
        pendingIntent: PendingIntent,
        openTab: String,
        requestCode: Int
    ): Boolean {
        val canExact = canScheduleExactAlarms(context)
        return try {
            if (canExact && loudAlarm) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    requestCode + 500_000,
                    Intent(context, MainActivity::class.java).apply {
                        putExtra(EXTRA_OPEN_TAB, openTab)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerMillis, showIntent),
                    pendingIntent
                )
                true
            } else if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
                true
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
                false
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "Exact alarm denied, falling back to inexact alarm", se)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
            false
        }
    }

    fun formatHourMinute(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
}
