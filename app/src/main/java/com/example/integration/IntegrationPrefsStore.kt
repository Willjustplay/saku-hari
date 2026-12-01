package com.example.integration

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

enum class AppThemeMode(val label: String) {
    SYSTEM("Otomatis"),
    LIGHT("Terang"),
    DARK("Gelap");

    companion object {
        fun fromRaw(raw: String?): AppThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

data class AppAppearanceSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val hideBalance: Boolean = false
)

data class IntegrationSettings(
    val showDeviceCalendarEvents: Boolean = true,
    val defaultSyncToCalendar: Boolean = false,
    val dailyFinanceAlarmEnabled: Boolean = false,
    val dailyFinanceAlarmHour: Int = 20,
    val dailyFinanceAlarmMinute: Int = 0
)

data class AgendaLocalMeta(
    val taskId: String,
    val alarmEnabled: Boolean = false,
    val alarmOffsetMinutes: Int = 0,
    val customAlarmTime: String? = null,
    val loudAlarm: Boolean = true,
    val calendarSyncEnabled: Boolean = false,
    val calendarEventId: Long? = null,
    val cachedTitle: String = "",
    val cachedDateKey: String = "",
    val cachedStartTime: String? = null,
    val cachedNotes: String = ""
)

/**
 * Device-local store for appearance settings, calendar/alarm integration toggles,
 * and per-agenda alarm & Android Calendar event ID mappings.
 * Kept device-local so Firestore documents remain 100% compatible with existing security rules.
 */
class IntegrationPrefsStore private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _profileName = MutableStateFlow(loadProfileName())
    val profileName: StateFlow<String> = _profileName.asStateFlow()

    private val _appearance = MutableStateFlow(loadAppearance())
    val appearance: StateFlow<AppAppearanceSettings> = _appearance.asStateFlow()

    private val _settings = MutableStateFlow(loadIntegrationSettings())
    val settings: StateFlow<IntegrationSettings> = _settings.asStateFlow()

    private val _agendaMetaMap = MutableStateFlow(loadAllAgendaMeta())
    val agendaMetaMap: StateFlow<Map<String, AgendaLocalMeta>> = _agendaMetaMap.asStateFlow()

    fun setProfileName(name: String) {
        val clean = name.trim().take(40).ifBlank { DEFAULT_PROFILE_NAME }
        prefs.edit().putString(KEY_PROFILE_NAME, clean).apply()
        _profileName.value = clean
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _appearance.update { it.copy(themeMode = mode) }
    }

    fun cycleThemeMode(): AppThemeMode {
        val next = when (_appearance.value.themeMode) {
            AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
            AppThemeMode.LIGHT -> AppThemeMode.DARK
            AppThemeMode.DARK -> AppThemeMode.SYSTEM
        }
        setThemeMode(next)
        return next
    }

    fun setUseDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
        _appearance.update { it.copy(useDynamicColor = enabled) }
    }

    fun toggleHideBalance() {
        val next = !_appearance.value.hideBalance
        prefs.edit().putBoolean(KEY_HIDE_BALANCE, next).apply()
        _appearance.update { it.copy(hideBalance = next) }
    }

    fun setHideBalance(hidden: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_BALANCE, hidden).apply()
        _appearance.update { it.copy(hideBalance = hidden) }
    }

    fun setShowDeviceCalendarEvents(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_DEVICE_CALENDAR, enabled).apply()
        _settings.update { it.copy(showDeviceCalendarEvents = enabled) }
    }

    fun setDefaultSyncToCalendar(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEFAULT_SYNC_CALENDAR, enabled).apply()
        _settings.update { it.copy(defaultSyncToCalendar = enabled) }
    }

    fun updateDailyFinanceAlarm(enabled: Boolean, hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        prefs.edit()
            .putBoolean(KEY_DAILY_FINANCE_ALARM_ENABLED, enabled)
            .putInt(KEY_DAILY_FINANCE_ALARM_HOUR, safeHour)
            .putInt(KEY_DAILY_FINANCE_ALARM_MINUTE, safeMinute)
            .apply()
        _settings.update {
            it.copy(
                dailyFinanceAlarmEnabled = enabled,
                dailyFinanceAlarmHour = safeHour,
                dailyFinanceAlarmMinute = safeMinute
            )
        }
    }

    fun getAgendaMeta(taskId: String): AgendaLocalMeta? = _agendaMetaMap.value[taskId]

    fun getAllAgendaMeta(): Map<String, AgendaLocalMeta> = _agendaMetaMap.value

    fun saveAgendaMeta(meta: AgendaLocalMeta) {
        if (meta.taskId.isBlank()) return
        val updated = _agendaMetaMap.value.toMutableMap().apply {
            put(meta.taskId, meta)
        }
        persistAgendaMetaMap(updated)
        _agendaMetaMap.value = updated
    }

    fun removeAgendaMeta(taskId: String) {
        if (taskId.isBlank() || !_agendaMetaMap.value.containsKey(taskId)) return
        val updated = _agendaMetaMap.value.toMutableMap().apply {
            remove(taskId)
        }
        persistAgendaMetaMap(updated)
        _agendaMetaMap.value = updated
    }

    fun replaceAgendaMetaMap(newMap: Map<String, AgendaLocalMeta>) {
        persistAgendaMetaMap(newMap)
        _agendaMetaMap.value = newMap.toMap()
    }

    fun mergeAgendaMetaMap(incoming: Map<String, AgendaLocalMeta>) {
        if (incoming.isEmpty()) return
        val merged = _agendaMetaMap.value.toMutableMap().apply {
            putAll(incoming)
        }
        persistAgendaMetaMap(merged)
        _agendaMetaMap.value = merged
    }

    private fun loadProfileName(): String =
        prefs.getString(KEY_PROFILE_NAME, DEFAULT_PROFILE_NAME)?.trim().orEmpty().ifBlank { DEFAULT_PROFILE_NAME }

    private fun loadAppearance(): AppAppearanceSettings = AppAppearanceSettings(
        themeMode = AppThemeMode.fromRaw(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)),
        useDynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false),
        hideBalance = prefs.getBoolean(KEY_HIDE_BALANCE, false)
    )

    private fun loadIntegrationSettings(): IntegrationSettings = IntegrationSettings(
        showDeviceCalendarEvents = prefs.getBoolean(KEY_SHOW_DEVICE_CALENDAR, true),
        defaultSyncToCalendar = prefs.getBoolean(KEY_DEFAULT_SYNC_CALENDAR, false),
        dailyFinanceAlarmEnabled = prefs.getBoolean(KEY_DAILY_FINANCE_ALARM_ENABLED, false),
        dailyFinanceAlarmHour = prefs.getInt(KEY_DAILY_FINANCE_ALARM_HOUR, 20).coerceIn(0, 23),
        dailyFinanceAlarmMinute = prefs.getInt(KEY_DAILY_FINANCE_ALARM_MINUTE, 0).coerceIn(0, 59)
    )

    private fun loadAllAgendaMeta(): Map<String, AgendaLocalMeta> {
        val raw = prefs.getString(KEY_AGENDA_META_JSON, null) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val map = linkedMapOf<String, AgendaLocalMeta>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val obj = root.optJSONObject(id) ?: continue
                map[id] = AgendaLocalMeta(
                    taskId = id,
                    alarmEnabled = obj.optBoolean("alarmEnabled", false),
                    alarmOffsetMinutes = obj.optInt("alarmOffsetMinutes", 0),
                    customAlarmTime = obj.optString("customAlarmTime", "").takeIf { it.isNotBlank() },
                    loudAlarm = obj.optBoolean("loudAlarm", true),
                    calendarSyncEnabled = obj.optBoolean("calendarSyncEnabled", false),
                    calendarEventId = if (obj.has("calendarEventId") && !obj.isNull("calendarEventId")) {
                        obj.optLong("calendarEventId").takeIf { it > 0L }
                    } else null,
                    cachedTitle = obj.optString("cachedTitle", ""),
                    cachedDateKey = obj.optString("cachedDateKey", ""),
                    cachedStartTime = obj.optString("cachedStartTime", "").takeIf { it.isNotBlank() },
                    cachedNotes = obj.optString("cachedNotes", "")
                )
            }
            map.toMap()
        }.getOrDefault(emptyMap())
    }

    private fun persistAgendaMetaMap(map: Map<String, AgendaLocalMeta>) {
        val root = JSONObject()
        map.forEach { (id, meta) ->
            val obj = JSONObject().apply {
                put("alarmEnabled", meta.alarmEnabled)
                put("alarmOffsetMinutes", meta.alarmOffsetMinutes)
                put("customAlarmTime", meta.customAlarmTime ?: "")
                put("loudAlarm", meta.loudAlarm)
                put("calendarSyncEnabled", meta.calendarSyncEnabled)
                if (meta.calendarEventId != null && meta.calendarEventId > 0L) {
                    put("calendarEventId", meta.calendarEventId)
                }
                put("cachedTitle", meta.cachedTitle)
                put("cachedDateKey", meta.cachedDateKey)
                put("cachedStartTime", meta.cachedStartTime ?: "")
                put("cachedNotes", meta.cachedNotes)
            }
            root.put(id, obj)
        }
        prefs.edit().putString(KEY_AGENDA_META_JSON, root.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "sakuhari_integrations"
        private const val DEFAULT_PROFILE_NAME = "Sahabat"
        private const val KEY_PROFILE_NAME = "profile_name"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "use_dynamic_color"
        private const val KEY_HIDE_BALANCE = "hide_balance"
        private const val KEY_SHOW_DEVICE_CALENDAR = "show_device_calendar"
        private const val KEY_DEFAULT_SYNC_CALENDAR = "default_sync_calendar"
        private const val KEY_DAILY_FINANCE_ALARM_ENABLED = "daily_finance_alarm_enabled"
        private const val KEY_DAILY_FINANCE_ALARM_HOUR = "daily_finance_alarm_hour"
        private const val KEY_DAILY_FINANCE_ALARM_MINUTE = "daily_finance_alarm_minute"
        private const val KEY_AGENDA_META_JSON = "agenda_meta_json"

        @Volatile
        private var INSTANCE: IntegrationPrefsStore? = null

        fun getInstance(context: Context): IntegrationPrefsStore =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: IntegrationPrefsStore(context).also { INSTANCE = it }
            }

        internal fun createForTest(context: Context): IntegrationPrefsStore =
            IntegrationPrefsStore(context)
    }
}
