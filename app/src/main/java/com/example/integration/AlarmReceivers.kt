package com.example.integration

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            AlarmIntegrationManager.ACTION_AGENDA_ALARM -> {
                val taskId = intent.getStringExtra(AlarmIntegrationManager.EXTRA_TASK_ID).orEmpty()
                val title = intent.getStringExtra(AlarmIntegrationManager.EXTRA_TITLE)
                    ?.takeIf { it.isNotBlank() } ?: "Pengingat Agenda SakuHari"
                val notes = intent.getStringExtra(AlarmIntegrationManager.EXTRA_NOTES).orEmpty()
                val loudAlarm = intent.getBooleanExtra(AlarmIntegrationManager.EXTRA_LOUD_ALARM, true)
                val notificationId = intent.getIntExtra(
                    AlarmIntegrationManager.EXTRA_NOTIFICATION_ID,
                    AlarmIntegrationManager.requestCodeForTask(taskId)
                )
                val body = if (notes.isNotBlank()) notes else "Waktunya menjalankan agenda Anda di SakuHari."
                AlarmIntegrationManager.showAlarmNotification(
                    context = context,
                    notificationId = notificationId,
                    taskId = taskId,
                    title = title,
                    body = body,
                    loudAlarm = loudAlarm,
                    openTab = "AGENDA"
                )
            }

            AlarmIntegrationManager.ACTION_DAILY_FINANCE_ALARM -> {
                val notificationId = intent.getIntExtra(
                    AlarmIntegrationManager.EXTRA_NOTIFICATION_ID,
                    1_002
                )
                AlarmIntegrationManager.showAlarmNotification(
                    context = context,
                    notificationId = notificationId,
                    taskId = "",
                    title = "Waktunya Catat Keuangan Harian",
                    body = "Jangan lupa catat pemasukan & pengeluaran hari ini agar arus kas tetap rapi.",
                    loudAlarm = false,
                    openTab = "FINANCE"
                )
                // Re-arm for tomorrow at the configured daily reminder time
                val settings = IntegrationPrefsStore.getInstance(context).settings.value
                if (settings.dailyFinanceAlarmEnabled) {
                    AlarmIntegrationManager.scheduleDailyFinanceReminder(
                        context,
                        settings.dailyFinanceAlarmHour,
                        settings.dailyFinanceAlarmMinute
                    )
                }
            }
        }
    }
}

class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val notificationId = intent.getIntExtra(AlarmIntegrationManager.EXTRA_NOTIFICATION_ID, -1)
        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
        if (action == AlarmIntegrationManager.ACTION_SNOOZE_ALARM) {
            val taskId = intent.getStringExtra(AlarmIntegrationManager.EXTRA_TASK_ID).orEmpty()
            val title = intent.getStringExtra(AlarmIntegrationManager.EXTRA_TITLE).orEmpty()
                .ifBlank { "Pengingat Agenda SakuHari" }
            val notes = intent.getStringExtra(AlarmIntegrationManager.EXTRA_NOTES).orEmpty()
            val loudAlarm = intent.getBooleanExtra(AlarmIntegrationManager.EXTRA_LOUD_ALARM, true)
            AlarmIntegrationManager.scheduleSnoozeAlarm(
                context = context,
                taskId = taskId.ifBlank { "snooze" },
                title = title,
                notes = notes,
                loudAlarm = loudAlarm,
                snoozeMinutes = 10
            )
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            AlarmIntegrationManager.rescheduleAllStoredAlarms(context)
        }
    }
}
