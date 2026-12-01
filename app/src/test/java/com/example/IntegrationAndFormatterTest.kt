package com.example

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import com.example.data.Formatters
import com.example.integration.AgendaLocalMeta
import com.example.integration.AlarmIntegrationManager
import com.example.integration.AppThemeMode
import com.example.integration.CalendarIntegrationManager
import com.example.integration.IntegrationPrefsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IntegrationAndFormatterTest {

    @Test
    fun `monthDaysGrid aligns December 2026 Monday-first with 31 days`() {
        // 2026-12-01 is Tuesday -> 1 leading null (Monday), then 31 days
        val grid = Formatters.monthDaysGrid("2026-12")
        assertTrue(grid.size % 7 == 0)
        assertNull(grid[0])
        assertEquals("2026-12-01", grid[1])
        assertEquals(31, grid.count { it != null })
        assertEquals("2026-12-31", grid.filterNotNull().last())
    }

    @Test
    fun `monthRangeDateKeys returns first and last day including leap year`() {
        assertEquals("2024-02-01" to "2024-02-29", Formatters.monthRangeDateKeys("2024-02"))
        assertEquals("2026-02-01" to "2026-02-28", Formatters.monthRangeDateKeys("2026-02"))
    }

    @Test
    fun `parseTimeMinutes and formatTimeFromMinutes handle valid and wrap-around values`() {
        assertEquals(9 * 60 + 30, Formatters.parseTimeMinutes("09:30"))
        assertNull(Formatters.parseTimeMinutes("25:00"))
        assertNull(Formatters.parseTimeMinutes("bad"))
        assertEquals("23:45", Formatters.formatTimeFromMinutes(-15))
        assertEquals("00:10", Formatters.formatTimeFromMinutes(1450))
    }

    @Test
    fun `extractAlarmHourMinute subtracts offset and wraps midnight cleanly`() {
        assertEquals(8 to 45, AlarmIntegrationManager.extractAlarmHourMinute("09:00", null, 15))
        assertEquals(23 to 45, AlarmIntegrationManager.extractAlarmHourMinute("00:15", null, 30))
        assertEquals(7 to 30, AlarmIntegrationManager.extractAlarmHourMinute(null, "07:30", 15))
    }

    @Test
    fun `computeAlarmTriggerMillis calculates offset and rejects past times`() {
        val baseMillis = Formatters.dateKeyToEpochMillis("2026-12-10", "10:00")!!
        val nowBefore = baseMillis - 60 * 60_000L
        val trigger = AlarmIntegrationManager.computeAlarmTriggerMillis(
            dateKey = "2026-12-10",
            startTime = "10:00",
            customAlarmTime = null,
            offsetMinutes = 15,
            nowMillis = nowBefore
        )
        assertEquals(baseMillis - 15 * 60_000L, trigger)

        val nowAfter = baseMillis + 5 * 60_000L
        val pastTrigger = AlarmIntegrationManager.computeAlarmTriggerMillis(
            dateKey = "2026-12-10",
            startTime = "10:00",
            customAlarmTime = null,
            offsetMinutes = 15,
            nowMillis = nowAfter
        )
        assertNull(pastTrigger)
    }

    @Test
    fun `computeNextDailyTriggerMillis rolls over to tomorrow when time already passed`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 21, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val next = AlarmIntegrationManager.computeNextDailyTriggerMillis(20, 0, nowMillis = now)
        val cal = Calendar.getInstance().apply { timeInMillis = next }
        assertEquals(2, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(20, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, cal.get(Calendar.MINUTE))
    }

    @Test
    fun `formatCountdown formats minutes hours and days in Indonesian`() {
        val now = 1_700_000_000_000L
        assertEquals("Dalam 25 mnt", AlarmIntegrationManager.formatCountdown(now + 25 * 60_000L, now))
        assertEquals("Dalam 2 jam", AlarmIntegrationManager.formatCountdown(now + 120 * 60_000L, now))
        assertEquals("Dalam 2 jam 15 mnt", AlarmIntegrationManager.formatCountdown(now + 135 * 60_000L, now))
    }

    @Test
    fun `buildSystemClockAlarmIntent populates AlarmClock extras`() {
        val intent = AlarmIntegrationManager.buildSystemClockAlarmIntent(6, 30, "Rapat Pagi")
        assertEquals(AlarmClock.ACTION_SET_ALARM, intent.action)
        assertEquals(6, intent.getIntExtra(AlarmClock.EXTRA_HOUR, -1))
        assertEquals(30, intent.getIntExtra(AlarmClock.EXTRA_MINUTES, -1))
        assertEquals("Rapat Pagi", intent.getStringExtra(AlarmClock.EXTRA_MESSAGE))
        assertFalse(intent.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, true))
    }

    @Test
    fun `buildInsertEventIntent populates CalendarContract timed and all-day extras`() {
        val timed = CalendarIntegrationManager.buildInsertEventIntent(
            title = "Bayar Listrik",
            notes = "Via m-banking",
            dateKey = "2026-12-15",
            startTime = "09:00",
            endTime = "10:30",
            category = "Keuangan"
        )
        assertEquals(Intent.ACTION_INSERT, timed.action)
        assertEquals(CalendarContract.Events.CONTENT_URI, timed.data)
        assertEquals("Bayar Listrik", timed.getStringExtra(CalendarContract.Events.TITLE))
        assertFalse(timed.getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true))
        val begin = timed.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0L)
        val end = timed.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, 0L)
        assertEquals(90 * 60_000L, end - begin)

        val allDay = CalendarIntegrationManager.buildInsertEventIntent(
            title = "Cek Anggaran",
            notes = "",
            dateKey = "2026-12-16",
            startTime = null,
            endTime = null
        )
        assertTrue(allDay.getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false))
    }

    @Test
    fun `IntegrationPrefsStore persists theme, daily alarm, and per-task meta`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = IntegrationPrefsStore.createForTest(context)

        store.setThemeMode(AppThemeMode.DARK)
        store.setUseDynamicColor(true)
        store.setHideBalance(true)
        store.updateDailyFinanceAlarm(true, 19, 45)
        store.saveAgendaMeta(
            AgendaLocalMeta(
                taskId = "task_123",
                alarmEnabled = true,
                alarmOffsetMinutes = 15,
                loudAlarm = true,
                calendarSyncEnabled = true,
                calendarEventId = 9001L,
                cachedTitle = "Review Bulanan",
                cachedDateKey = "2026-12-20",
                cachedStartTime = "14:00"
            )
        )

        // Reload from SharedPreferences to verify actual persistence
        val reloaded = IntegrationPrefsStore.createForTest(context)
        assertEquals(AppThemeMode.DARK, reloaded.appearance.value.themeMode)
        assertTrue(reloaded.appearance.value.useDynamicColor)
        assertTrue(reloaded.appearance.value.hideBalance)
        assertTrue(reloaded.settings.value.dailyFinanceAlarmEnabled)
        assertEquals(19, reloaded.settings.value.dailyFinanceAlarmHour)
        assertEquals(45, reloaded.settings.value.dailyFinanceAlarmMinute)

        val meta = reloaded.getAgendaMeta("task_123")
        assertNotNull(meta)
        assertEquals(9001L, meta?.calendarEventId)
        assertEquals(15, meta?.alarmOffsetMinutes)
        assertEquals("Review Bulanan", meta?.cachedTitle)

        reloaded.removeAgendaMeta("task_123")
        assertNull(reloaded.getAgendaMeta("task_123"))

        assertEquals(AppThemeMode.SYSTEM, reloaded.cycleThemeMode())
        assertEquals(AppThemeMode.LIGHT, reloaded.cycleThemeMode())
        assertEquals(AppThemeMode.DARK, reloaded.cycleThemeMode())
    }

    @Test
    fun `timeAmbianceForHour transitions dynamically across morning noon afternoon and night`() {
        assertEquals("Selamat pagi", com.example.ui.timeAmbianceForHour(7).greeting)
        assertEquals("Selamat siang", com.example.ui.timeAmbianceForHour(12).greeting)
        assertEquals("Selamat sore", com.example.ui.timeAmbianceForHour(16).greeting)
        assertEquals("Selamat malam", com.example.ui.timeAmbianceForHour(22).greeting)
    }

    @Test
    fun `formatEventTimeRange formats all-day and timed device events`() {
        val allDay = com.example.integration.DeviceCalendarEvent(
            eventId = 1L,
            title = "Libur Nasional",
            description = "",
            dateKey = "2026-12-25",
            startTime = null,
            endTime = null,
            startMillis = 0L,
            endMillis = 0L,
            allDay = true,
            calendarName = "Hari Libur",
            displayColor = 0
        )
        assertEquals("Sepanjang hari", CalendarIntegrationManager.formatEventTimeRange(allDay))

        val timed = allDay.copy(allDay = false, startTime = "10:00", endTime = "11:30")
        assertEquals("10:00–11:30", CalendarIntegrationManager.formatEventTimeRange(timed))
    }
}
