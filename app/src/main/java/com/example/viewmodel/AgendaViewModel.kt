package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AgendaItem
import com.example.data.AgendaRepository
import com.example.data.Formatters
import com.example.data.TaskPriority
import com.example.data.UiState
import com.example.data.friendlyFirestoreErrorMessage
import com.example.integration.AgendaLocalMeta
import com.example.integration.AlarmIntegrationManager
import com.example.integration.CalendarIntegrationManager
import com.example.integration.DeviceCalendarEvent
import com.example.integration.IntegrationPrefsStore
import com.example.integration.IntegrationSettings
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TaskStatusFilter(val label: String) {
    ALL("Semua"),
    ACTIVE("Aktif"),
    COMPLETED("Selesai")
}

data class UpcomingAlarmInfo(
    val taskId: String,
    val title: String,
    val dateKey: String,
    val timeLabel: String,
    val triggerMillis: Long,
    val loudAlarm: Boolean,
    val isAlarmEnabled: Boolean
)

data class DayAgendaView(
    val selectedDateKey: String = Formatters.todayDateKey(),
    val visibleMonthKey: String = Formatters.currentMonthKey(),
    val schedules: List<AgendaItem> = emptyList(),
    val tasks: List<AgendaItem> = emptyList(),
    val deviceEvents: List<DeviceCalendarEvent> = emptyList(),
    val totalDayItems: Int = 0,
    val completedDayItems: Int = 0,
    val datesWithItems: Set<String> = emptySet(),
    val datesWithDeviceEvents: Set<String> = emptySet(),
    val metaMap: Map<String, AgendaLocalMeta> = emptyMap()
)

data class TodayAgendaSummary(
    val totalCount: Int = 0,
    val completedCount: Int = 0,
    val previewItems: List<AgendaItem> = emptyList(),
    val todayDeviceEventCount: Int = 0,
    val activeAlarmCount: Int = 0,
    val nextUpcoming: UpcomingAlarmInfo? = null,
    val metaMap: Map<String, AgendaLocalMeta> = emptyMap()
)

class AgendaViewModel(
    private val repository: AgendaRepository,
    private val currentUserId: String,
    appContext: Context
) : ViewModel() {

    private val context: Context = appContext.applicationContext
    private val prefsStore: IntegrationPrefsStore = IntegrationPrefsStore.getInstance(context)

    private val _uiMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val uiMessage: SharedFlow<String> = _uiMessage.asSharedFlow()

    private val _selectedDateKey = MutableStateFlow(Formatters.todayDateKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _visibleMonthKey = MutableStateFlow(Formatters.currentMonthKey())
    val visibleMonthKey: StateFlow<String> = _visibleMonthKey.asStateFlow()

    private val _statusFilter = MutableStateFlow(TaskStatusFilter.ALL)
    val statusFilter: StateFlow<TaskStatusFilter> = _statusFilter.asStateFlow()

    private val _priorityFilter = MutableStateFlow<TaskPriority?>(null)
    val priorityFilter: StateFlow<TaskPriority?> = _priorityFilter.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _deviceCalendarEvents = MutableStateFlow<List<DeviceCalendarEvent>>(emptyList())
    val deviceCalendarEvents: StateFlow<List<DeviceCalendarEvent>> = _deviceCalendarEvents.asStateFlow()

    private val _isCalendarLoading = MutableStateFlow(false)
    val isCalendarLoading: StateFlow<Boolean> = _isCalendarLoading.asStateFlow()

    val integrationSettings: StateFlow<IntegrationSettings> = prefsStore.settings
    val agendaMetaMap: StateFlow<Map<String, AgendaLocalMeta>> = prefsStore.agendaMetaMap

    val tasksState: StateFlow<UiState<List<AgendaItem>>> = repository.observeTasks(currentUserId)
        .map<List<AgendaItem>, UiState<List<AgendaItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing tasks", rootError)
            emit(UiState.Error(friendlyFirestoreErrorMessage(rootError)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private data class AgendaFilterInputs(
        val dateKey: String,
        val visibleMonthKey: String,
        val statusFilter: TaskStatusFilter,
        val priorityFilter: TaskPriority?
    )

    private val filterInputsFlow = combine(
        _selectedDateKey,
        _visibleMonthKey,
        _statusFilter,
        _priorityFilter
    ) { dateKey, monthKey, statusFilter, priorityFilter ->
        AgendaFilterInputs(dateKey, monthKey, statusFilter, priorityFilter)
    }

    val dayAgendaView: StateFlow<DayAgendaView> = combine(
        tasksState,
        filterInputsFlow,
        _deviceCalendarEvents,
        agendaMetaMap,
        integrationSettings
    ) { state, filters, deviceEvents, metaMap, settings ->
        val all = (state as? UiState.Success)?.data.orEmpty()
        val datesWithItems = all.map { it.dateKey }.toSet()
        val forDay = all.filter { it.dateKey == filters.dateKey }

        val filtered = forDay.filter { item ->
            val matchStatus = when (filters.statusFilter) {
                TaskStatusFilter.ALL -> true
                TaskStatusFilter.ACTIVE -> !item.completed
                TaskStatusFilter.COMPLETED -> item.completed
            }
            val matchPriority = filters.priorityFilter == null || item.taskPriority == filters.priorityFilter
            matchStatus && matchPriority
        }

        val schedules = filtered
            .filter { it.hasScheduleTime }
            .sortedWith(compareBy<AgendaItem> { it.startTime ?: "99:99" }.thenBy { it.completed })

        val tasks = filtered
            .filter { !it.hasScheduleTime }
            .sortedWith(
                compareBy<AgendaItem> { it.completed }
                    .thenBy { it.taskPriority.sortOrder }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )

        val visibleDeviceEvents = if (settings.showDeviceCalendarEvents) deviceEvents else emptyList()
        val dayDeviceEvents = visibleDeviceEvents
            .filter { it.dateKey == filters.dateKey }
            .sortedWith(compareBy<DeviceCalendarEvent> { !it.allDay }.thenBy { it.startMillis })

        DayAgendaView(
            selectedDateKey = filters.dateKey,
            visibleMonthKey = filters.visibleMonthKey,
            schedules = schedules,
            tasks = tasks,
            deviceEvents = dayDeviceEvents,
            totalDayItems = forDay.size,
            completedDayItems = forDay.count { it.completed },
            datesWithItems = datesWithItems,
            datesWithDeviceEvents = visibleDeviceEvents.map { it.dateKey }.toSet(),
            metaMap = metaMap
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DayAgendaView()
    )

    val upcomingAlarms: StateFlow<List<UpcomingAlarmInfo>> = combine(
        tasksState,
        agendaMetaMap
    ) { state, metaMap ->
        val now = System.currentTimeMillis()
        val items = (state as? UiState.Success)?.data.orEmpty()
        items.mapNotNull { item ->
            if (item.completed) return@mapNotNull null
            val meta = metaMap[item.id] ?: return@mapNotNull null
            if (!meta.alarmEnabled) return@mapNotNull null
            val trigger = AlarmIntegrationManager.computeAlarmTriggerMillis(
                dateKey = item.dateKey,
                startTime = item.startTime,
                customAlarmTime = meta.customAlarmTime,
                offsetMinutes = meta.alarmOffsetMinutes,
                nowMillis = now
            ) ?: return@mapNotNull null
            val (h, m) = AlarmIntegrationManager.extractAlarmHourMinute(
                startTime = item.startTime,
                customAlarmTime = meta.customAlarmTime,
                offsetMinutes = meta.alarmOffsetMinutes
            )
            UpcomingAlarmInfo(
                taskId = item.id,
                title = item.title,
                dateKey = item.dateKey,
                timeLabel = AlarmIntegrationManager.formatHourMinute(h, m),
                triggerMillis = trigger,
                loudAlarm = meta.loudAlarm,
                isAlarmEnabled = true
            )
        }.sortedBy { it.triggerMillis }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val todaySummary: StateFlow<TodayAgendaSummary> = combine(
        tasksState,
        _deviceCalendarEvents,
        agendaMetaMap,
        upcomingAlarms,
        integrationSettings
    ) { state, deviceEvents, metaMap, activeAlarms, settings ->
        val today = Formatters.todayDateKey()
        val now = System.currentTimeMillis()
        val allItems = (state as? UiState.Success)?.data.orEmpty()
        val todayItems = allItems.filter { it.dateKey == today }
        val sorted = todayItems.sortedWith(
            compareBy<AgendaItem> { it.completed }
                .thenBy { if (it.hasScheduleTime) 0 else 1 }
                .thenBy { it.startTime ?: "99:99" }
                .thenBy { it.taskPriority.sortOrder }
        )

        val todayDeviceCount = if (settings.showDeviceCalendarEvents) {
            deviceEvents.count { it.dateKey == today }
        } else 0

        val nextFromAlarm = activeAlarms.firstOrNull()
        val nextTimedToday = todayItems
            .filter { !it.completed && it.hasScheduleTime }
            .mapNotNull { item ->
                val startMillis = Formatters.dateKeyToEpochMillis(item.dateKey, item.startTime) ?: return@mapNotNull null
                if (startMillis <= now) return@mapNotNull null
                UpcomingAlarmInfo(
                    taskId = item.id,
                    title = item.title,
                    dateKey = item.dateKey,
                    timeLabel = item.startTime.orEmpty(),
                    triggerMillis = startMillis,
                    loudAlarm = metaMap[item.id]?.loudAlarm ?: false,
                    isAlarmEnabled = metaMap[item.id]?.alarmEnabled ?: false
                )
            }
            .minByOrNull { it.triggerMillis }

        val nextUpcoming = listOfNotNull(nextFromAlarm, nextTimedToday).minByOrNull { it.triggerMillis }
        val totalActiveAlarms = activeAlarms.size + if (settings.dailyFinanceAlarmEnabled) 1 else 0

        TodayAgendaSummary(
            totalCount = todayItems.size,
            completedCount = todayItems.count { it.completed },
            previewItems = sorted.take(4),
            todayDeviceEventCount = todayDeviceCount,
            activeAlarmCount = totalActiveAlarms,
            nextUpcoming = nextUpcoming,
            metaMap = metaMap
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = TodayAgendaSummary()
    )

    init {
        refreshDeviceCalendar()
    }

    fun selectDate(dateKey: String) {
        _selectedDateKey.value = dateKey
        val targetMonth = Formatters.monthKeyFromDateKey(dateKey)
        if (_visibleMonthKey.value != targetMonth) {
            _visibleMonthKey.value = targetMonth
            refreshDeviceCalendar()
        }
    }

    fun shiftCalendarMonth(deltaMonths: Int) {
        _visibleMonthKey.value = Formatters.shiftMonthKey(_visibleMonthKey.value, deltaMonths)
        refreshDeviceCalendar()
    }

    fun jumpToToday() {
        val today = Formatters.todayDateKey()
        _selectedDateKey.value = today
        val currentMonth = Formatters.currentMonthKey()
        if (_visibleMonthKey.value != currentMonth) {
            _visibleMonthKey.value = currentMonth
            refreshDeviceCalendar()
        }
    }

    fun updateStatusFilter(filter: TaskStatusFilter) {
        _statusFilter.value = filter
    }

    fun updatePriorityFilter(priority: TaskPriority?) {
        _priorityFilter.value = if (_priorityFilter.value == priority) null else priority
    }

    fun refreshDeviceCalendar() {
        viewModelScope.launch {
            if (!prefsStore.settings.value.showDeviceCalendarEvents ||
                !CalendarIntegrationManager.hasReadCalendarPermission(context)
            ) {
                _deviceCalendarEvents.value = emptyList()
                return@launch
            }
            _isCalendarLoading.value = true
            val excludedIds = prefsStore.getAllAgendaMeta().values
                .mapNotNull { it.calendarEventId }
                .toSet()
            val monthsToQuery = setOf(_visibleMonthKey.value, Formatters.currentMonthKey())
            val merged = linkedMapOf<String, DeviceCalendarEvent>()
            monthsToQuery.forEach { month ->
                CalendarIntegrationManager.queryEventsForMonth(
                    context = context,
                    monthKey = month,
                    excludedEventIds = excludedIds
                ).forEach { event ->
                    merged["${event.eventId}_${event.startMillis}"] = event
                }
            }
            _deviceCalendarEvents.value = merged.values.sortedBy { it.startMillis }
            _isCalendarLoading.value = false
        }
    }

    fun saveAgendaItem(
        existingItem: AgendaItem?,
        title: String,
        notes: String,
        dateKey: String,
        startTime: String?,
        endTime: String?,
        priority: TaskPriority,
        category: String,
        alarmEnabled: Boolean = false,
        alarmOffsetMinutes: Int = 0,
        customAlarmTime: String? = null,
        loudAlarm: Boolean = true,
        syncToCalendar: Boolean = false,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val existingMeta = existingItem?.id?.let { prefsStore.getAgendaMeta(it) }

            val saveResult: Result<String> = if (existingItem == null) {
                repository.addTask(
                    userId = currentUserId,
                    title = title,
                    notes = notes,
                    dateKey = dateKey,
                    startTime = startTime,
                    endTime = endTime,
                    priority = priority,
                    category = category
                )
            } else {
                repository.updateTask(
                    userId = currentUserId,
                    taskId = existingItem.id,
                    title = title,
                    notes = notes,
                    dateKey = dateKey,
                    startTime = startTime,
                    endTime = endTime,
                    priority = priority,
                    category = category,
                    completed = existingItem.completed
                ).map { existingItem.id }
            }

            saveResult.onSuccess { taskId ->
                val statusExtras = mutableListOf<String>()

                // Handle Android Calendar two-way sync
                var syncedEventId = existingMeta?.calendarEventId
                if (syncToCalendar) {
                    if (CalendarIntegrationManager.hasWriteCalendarPermission(context)) {
                        val upserted = CalendarIntegrationManager.upsertAgendaEvent(
                            context = context,
                            title = title,
                            notes = notes,
                            dateKey = dateKey,
                            startTime = startTime,
                            endTime = endTime,
                            category = category,
                            existingEventId = syncedEventId,
                            reminderMinutes = if (alarmEnabled) alarmOffsetMinutes else 15
                        )
                        if (upserted != null) {
                            syncedEventId = upserted
                            statusExtras.add("tersinkron ke Kalender")
                        } else {
                            statusExtras.add("kalender perangkat tidak ditemukan")
                        }
                    } else {
                        statusExtras.add("izin tulis kalender belum aktif")
                    }
                } else if (syncedEventId != null && CalendarIntegrationManager.hasWriteCalendarPermission(context)) {
                    CalendarIntegrationManager.deleteCalendarEvent(context, syncedEventId)
                    syncedEventId = null
                }

                val newMeta = AgendaLocalMeta(
                    taskId = taskId,
                    alarmEnabled = alarmEnabled,
                    alarmOffsetMinutes = alarmOffsetMinutes,
                    customAlarmTime = if (startTime.isNullOrBlank()) customAlarmTime else null,
                    loudAlarm = loudAlarm,
                    calendarSyncEnabled = syncToCalendar && syncedEventId != null,
                    calendarEventId = syncedEventId,
                    cachedTitle = title.trim(),
                    cachedDateKey = dateKey,
                    cachedStartTime = startTime,
                    cachedNotes = notes.trim()
                )
                prefsStore.saveAgendaMeta(newMeta)

                // Handle AlarmManager scheduling
                if (alarmEnabled && existingItem?.completed != true) {
                    val alarmResult = AlarmIntegrationManager.scheduleAgendaAlarm(
                        context = context,
                        taskId = taskId,
                        title = title.trim(),
                        notes = notes.trim(),
                        dateKey = dateKey,
                        startTime = startTime,
                        meta = newMeta
                    )
                    if (alarmResult.scheduled) {
                        statusExtras.add("alarm aktif")
                    } else if (alarmResult.message != null) {
                        statusExtras.add("waktu alarm sudah lewat")
                    }
                } else {
                    AlarmIntegrationManager.cancelAgendaAlarm(context, taskId)
                }

                refreshDeviceCalendar()
                val baseMsg = if (existingItem == null) "Agenda ditambahkan" else "Agenda diperbarui"
                val finalMsg = if (statusExtras.isEmpty()) baseMsg else "$baseMsg • ${statusExtras.joinToString(", ")}"
                _uiMessage.tryEmit(finalMsg)
                _isSaving.value = false
                onComplete()
            }.onFailure { err ->
                _isSaving.value = false
                _uiMessage.tryEmit(friendlyFirestoreErrorMessage(err))
            }
        }
    }

    fun toggleCompleted(item: AgendaItem) {
        viewModelScope.launch {
            val nextState = !item.completed
            repository.toggleCompleted(currentUserId, item.id, nextState)
                .onSuccess {
                    val meta = prefsStore.getAgendaMeta(item.id)
                    if (meta != null && meta.alarmEnabled) {
                        if (nextState) {
                            AlarmIntegrationManager.cancelAgendaAlarm(context, item.id)
                        } else {
                            AlarmIntegrationManager.scheduleAgendaAlarm(
                                context = context,
                                taskId = item.id,
                                title = item.title,
                                notes = item.notes,
                                dateKey = item.dateKey,
                                startTime = item.startTime,
                                meta = meta
                            )
                        }
                    }
                }
                .onFailure { err ->
                    _uiMessage.tryEmit(friendlyFirestoreErrorMessage(err))
                }
        }
    }

    fun quickToggleTaskAlarm(item: AgendaItem) {
        val currentMeta = prefsStore.getAgendaMeta(item.id)
        val enableNext = !(currentMeta?.alarmEnabled ?: false)
        val updatedMeta = (currentMeta ?: AgendaLocalMeta(taskId = item.id)).copy(
            alarmEnabled = enableNext,
            customAlarmTime = if (item.startTime.isNullOrBlank()) (currentMeta?.customAlarmTime ?: "08:00") else null,
            loudAlarm = currentMeta?.loudAlarm ?: true,
            cachedTitle = item.title,
            cachedDateKey = item.dateKey,
            cachedStartTime = item.startTime,
            cachedNotes = item.notes
        )
        prefsStore.saveAgendaMeta(updatedMeta)
        if (enableNext) {
            val result = AlarmIntegrationManager.scheduleAgendaAlarm(
                context = context,
                taskId = item.id,
                title = item.title,
                notes = item.notes,
                dateKey = item.dateKey,
                startTime = item.startTime,
                meta = updatedMeta
            )
            if (result.scheduled && result.triggerMillis != null) {
                val countdown = AlarmIntegrationManager.formatCountdown(result.triggerMillis)
                _uiMessage.tryEmit("Alarm aktif • $countdown")
            } else {
                prefsStore.saveAgendaMeta(updatedMeta.copy(alarmEnabled = false))
                _uiMessage.tryEmit(result.message ?: "Waktu jadwal sudah terlewat untuk alarm.")
            }
        } else {
            AlarmIntegrationManager.cancelAgendaAlarm(context, item.id)
            _uiMessage.tryEmit("Alarm untuk \"${item.title}\" dinonaktifkan")
        }
    }

    fun cancelAlarmForTask(taskId: String) {
        val existing = prefsStore.getAgendaMeta(taskId) ?: return
        prefsStore.saveAgendaMeta(existing.copy(alarmEnabled = false))
        AlarmIntegrationManager.cancelAgendaAlarm(context, taskId)
        _uiMessage.tryEmit("Alarm dinonaktifkan")
    }

    fun importDeviceCalendarEvent(event: DeviceCalendarEvent) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addTask(
                userId = currentUserId,
                title = event.title.take(120),
                notes = event.description.ifBlank { "Diimpor dari ${event.calendarName}" }.take(400),
                dateKey = event.dateKey,
                startTime = if (event.allDay) null else event.startTime,
                endTime = if (event.allDay) null else event.endTime,
                priority = TaskPriority.MEDIUM,
                category = "Pribadi"
            )
            _isSaving.value = false
            result.onSuccess { taskId ->
                prefsStore.saveAgendaMeta(
                    AgendaLocalMeta(
                        taskId = taskId,
                        alarmEnabled = false,
                        calendarSyncEnabled = true,
                        calendarEventId = event.eventId,
                        cachedTitle = event.title,
                        cachedDateKey = event.dateKey,
                        cachedStartTime = if (event.allDay) null else event.startTime,
                        cachedNotes = event.description
                    )
                )
                refreshDeviceCalendar()
                _uiMessage.tryEmit("\"${event.title}\" diimpor ke Agenda SakuHari")
            }.onFailure { err ->
                _uiMessage.tryEmit(friendlyFirestoreErrorMessage(err))
            }
        }
    }

    fun deleteAgendaItem(taskId: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val existingMeta = prefsStore.getAgendaMeta(taskId)
            val result = repository.deleteTask(currentUserId, taskId)
            _isSaving.value = false
            result.onSuccess {
                AlarmIntegrationManager.cancelAgendaAlarm(context, taskId)
                val eventId = existingMeta?.calendarEventId
                if (eventId != null && CalendarIntegrationManager.hasWriteCalendarPermission(context)) {
                    CalendarIntegrationManager.deleteCalendarEvent(context, eventId)
                }
                prefsStore.removeAgendaMeta(taskId)
                refreshDeviceCalendar()
                _uiMessage.tryEmit("Agenda dihapus")
                onComplete()
            }.onFailure { err ->
                _uiMessage.tryEmit(friendlyFirestoreErrorMessage(err))
            }
        }
    }

    fun setShowDeviceCalendarEvents(enabled: Boolean) {
        prefsStore.setShowDeviceCalendarEvents(enabled)
        refreshDeviceCalendar()
    }

    fun setDefaultSyncToCalendar(enabled: Boolean) {
        prefsStore.setDefaultSyncToCalendar(enabled)
    }

    fun updateDailyFinanceAlarm(enabled: Boolean, hour: Int, minute: Int) {
        prefsStore.updateDailyFinanceAlarm(enabled, hour, minute)
        if (enabled) {
            val trigger = AlarmIntegrationManager.scheduleDailyFinanceReminder(context, hour, minute)
            val label = AlarmIntegrationManager.formatHourMinute(hour, minute)
            val countdown = AlarmIntegrationManager.formatCountdown(trigger)
            _uiMessage.tryEmit("Pengingat keuangan harian aktif ($label • $countdown)")
        } else {
            AlarmIntegrationManager.cancelDailyFinanceReminder(context)
            _uiMessage.tryEmit("Pengingat keuangan harian dinonaktifkan")
        }
    }

    fun emitMessage(message: String) {
        _uiMessage.tryEmit(message)
    }

    private companion object {
        const val TAG = "AgendaVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
