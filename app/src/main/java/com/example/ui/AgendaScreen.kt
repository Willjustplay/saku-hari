package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AgendaItem
import com.example.data.Formatters
import com.example.data.TaskPriority
import com.example.data.UiState
import com.example.integration.AgendaLocalMeta
import com.example.integration.AlarmIntegrationManager
import com.example.integration.CalendarIntegrationManager
import com.example.integration.DeviceCalendarEvent
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.MonoTimeStyle
import com.example.viewmodel.DayAgendaView
import com.example.viewmodel.TaskStatusFilter

@Composable
fun AgendaScreen(
    tasksState: UiState<List<AgendaItem>>,
    dayView: DayAgendaView,
    statusFilter: TaskStatusFilter,
    priorityFilter: TaskPriority?,
    hasCalendarPermission: Boolean,
    showDeviceCalendarEvents: Boolean,
    isCalendarLoading: Boolean,
    onSelectDate: (String) -> Unit,
    onShiftCalendarMonth: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onStatusFilterChange: (TaskStatusFilter) -> Unit,
    onPriorityFilterToggle: (TaskPriority) -> Unit,
    onAddAgenda: () -> Unit,
    onToggleCompleted: (AgendaItem) -> Unit,
    onEditAgenda: (AgendaItem) -> Unit,
    onQuickToggleAlarm: (AgendaItem) -> Unit,
    onOpenSystemClockForItem: (AgendaItem, AgendaLocalMeta?) -> Unit,
    onOpenCalendarApp: (String) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onImportDeviceEvent: (DeviceCalendarEvent) -> Unit,
    onOpenIntegrationCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayKey = remember { Formatters.todayDateKey() }
    val dateStrip = remember {
        (-3..10).map { offset -> Formatters.dateKeyOffsetFromToday(offset) }
    }
    var showMonthCalendar by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Calendar / Alarm Controls
        item(key = "agenda_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tugas & Jadwal",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = Formatters.formatFullDateHeader(dayView.selectedDateKey),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dayView.selectedDateKey != todayKey) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onJumpToday)
                                .testTag("agenda_jump_today_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Today,
                                    contentDescription = "Hari Ini",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Hari Ini",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showMonthCalendar = !showMonthCalendar }
                            .testTag("toggle_calendar_mode_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (showMonthCalendar) Icons.Rounded.ViewWeek else Icons.Rounded.CalendarMonth,
                                contentDescription = stringResource(R.string.cd_toggle_calendar_view),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenIntegrationCenter)
                            .testTag("agenda_open_integrations_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.cd_open_integrations),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Switchable Full Interactive Month Calendar <-> 14-day Date Strip
        item(key = "calendar_container") {
            AnimatedContent(
                targetState = showMonthCalendar,
                transitionSpec = {
                    (fadeIn(tween(240)) + expandVertically(tween(260))) togetherWith
                        (fadeOut(tween(180)) + shrinkVertically(tween(220)))
                },
                label = "calendar_view_switch"
            ) { expanded ->
                if (expanded) {
                    MonthlyCalendarCard(
                        visibleMonthKey = dayView.visibleMonthKey,
                        selectedDateKey = dayView.selectedDateKey,
                        todayKey = todayKey,
                        datesWithAgenda = dayView.datesWithItems,
                        datesWithDeviceEvents = dayView.datesWithDeviceEvents,
                        onSelectDate = onSelectDate,
                        onPreviousMonth = { onShiftCalendarMonth(-1) },
                        onNextMonth = { onShiftCalendarMonth(1) },
                        onJumpToday = onJumpToday
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(dateStrip, key = { it }) { dateKey ->
                            val isSelected = dateKey == dayView.selectedDateKey
                            val isToday = dateKey == todayKey
                            val hasItems = dateKey in dayView.datesWithItems
                            val hasDevice = dateKey in dayView.datesWithDeviceEvents
                            val cardBg by animateColorAsState(
                                targetValue = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isToday -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surface
                                },
                                animationSpec = tween(200),
                                label = "strip_bg"
                            )
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cardBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .width(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectDate(dateKey) }
                                    .testTag("date_strip_$dateKey")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = Formatters.formatShortDayName(dateKey),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                            isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Text(
                                        text = Formatters.formatDayNumber(dateKey),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.height(5.dp)
                                    ) {
                                        if (hasItems) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                        else MaterialTheme.colorScheme.primary
                                                    )
                                            )
                                        }
                                        if (hasDevice) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSelected) Color(0xFFFFE5B8)
                                                        else AmberTertiary
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Calendar & Alarm Connection Bar
        item(key = "calendar_alarm_strip") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (hasCalendarPermission) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (hasCalendarPermission) {
                                onOpenCalendarApp(dayView.selectedDateKey)
                            } else {
                                onRequestCalendarPermission()
                            }
                        }
                        .testTag("agenda_calendar_action_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (hasCalendarPermission) Icons.AutoMirrored.Rounded.OpenInNew else Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasCalendarPermission) "Buka Kalender HP" else "Hubungkan Kalender",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenIntegrationCenter)
                        .testTag("agenda_alarm_action_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = AmberTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pengaturan Alarm",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Day Progress Banner with smooth animated progress
        if (dayView.totalDayItems > 0) {
            item(key = "day_progress_banner") {
                val ratio = dayView.completedDayItems.toFloat() / dayView.totalDayItems.toFloat()
                val allDone = dayView.completedDayItems == dayView.totalDayItems
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (allDone) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (allDone) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (allDone) "Semua Agenda Hari Ini Selesai!" else "Progres Harian",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${dayView.completedDayItems}/${dayView.totalDayItems} selesai (${(ratio * 100).toInt()}%)",
                                style = MonoTimeStyle,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        AnimatedLinearProgressBar(
                            progress = ratio,
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            height = 7.dp
                        )
                    }
                }
            }
        }

        // Status & Priority Filters
        item(key = "agenda_filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TaskStatusFilter.entries) { filter ->
                    FilterChip(
                        selected = statusFilter == filter,
                        onClick = { onStatusFilterChange(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("agenda_status_${filter.name.lowercase()}")
                    )
                }
                items(TaskPriority.entries) { priority ->
                    FilterChip(
                        selected = priorityFilter == priority,
                        onClick = { onPriorityFilterToggle(priority) },
                        label = { Text("Prioritas ${priority.label}") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = when (priority) {
                                TaskPriority.HIGH -> MaterialTheme.colorScheme.errorContainer
                                TaskPriority.MEDIUM -> MaterialTheme.colorScheme.tertiaryContainer
                                TaskPriority.LOW -> MaterialTheme.colorScheme.primaryContainer
                            },
                            selectedLabelColor = when (priority) {
                                TaskPriority.HIGH -> MaterialTheme.colorScheme.onErrorContainer
                                TaskPriority.MEDIUM -> MaterialTheme.colorScheme.onTertiaryContainer
                                TaskPriority.LOW -> MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        ),
                        modifier = Modifier.testTag("agenda_priority_${priority.name.lowercase()}")
                    )
                }
            }
        }

        // Synced Device Calendar Events Section
        if (hasCalendarPermission && showDeviceCalendarEvents && (dayView.deviceEvents.isNotEmpty() || isCalendarLoading)) {
            item(key = "device_calendar_section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = AmberTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Kalender Perangkat (${dayView.deviceEvents.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (isCalendarLoading) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    }
                }
            }
            items(
                items = dayView.deviceEvents,
                key = { "cal_${it.eventId}_${it.startMillis}" }
            ) { calEvent ->
                DeviceCalendarEventCard(
                    event = calEvent,
                    onImport = { onImportDeviceEvent(calEvent) },
                    onOpenCalendar = { onOpenCalendarApp(calEvent.dateKey) },
                    modifier = Modifier.animateItem()
                )
            }
        }

        // SakuHari Agenda Content State
        when (tasksState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(strokeWidth = 2.dp)
                    }
                }
            }
            is UiState.Error -> {
                item { ErrorBanner(tasksState.message) }
            }
            is UiState.Success -> {
                if (dayView.schedules.isEmpty() && dayView.tasks.isEmpty()) {
                    item(key = "agenda_empty_card") {
                        EmptyStateCard(
                            icon = Icons.Rounded.EventNote,
                            title = "Jadwal & tugas masih kosong",
                            subtitle = "Atur jadwal berwaktu lengkap dengan alarm pengingat & sinkronisasi kalender perangkat.",
                            actionLabel = "Tambah Agenda",
                            onAction = onAddAgenda,
                            testTag = "agenda_empty_state"
                        )
                    }
                } else {
                    // Timed Schedule Section
                    if (dayView.schedules.isNotEmpty()) {
                        item(key = "schedules_header") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Jadwal Berwaktu (${dayView.schedules.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                        items(dayView.schedules, key = { "sched_${it.id}" }) { item ->
                            val meta = dayView.metaMap[item.id]
                            ScheduleTimelineCard(
                                item = item,
                                meta = meta,
                                onToggle = { onToggleCompleted(item) },
                                onQuickToggleAlarm = { onQuickToggleAlarm(item) },
                                onOpenSystemClock = { onOpenSystemClockForItem(item, meta) },
                                onClick = { onEditAgenda(item) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }

                    // Untimed Tasks Section
                    if (dayView.tasks.isNotEmpty()) {
                        item(key = "tasks_header") {
                            Text(
                                text = "Daftar Tugas (${dayView.tasks.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(top = if (dayView.schedules.isNotEmpty()) 6.dp else 0.dp)
                            )
                        }
                        items(dayView.tasks, key = { "task_${it.id}" }) { item ->
                            val meta = dayView.metaMap[item.id]
                            TaskItemCard(
                                item = item,
                                meta = meta,
                                onToggle = { onToggleCompleted(item) },
                                onQuickToggleAlarm = { onQuickToggleAlarm(item) },
                                onClick = { onEditAgenda(item) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceCalendarEventCard(
    event: DeviceCalendarEvent,
    onImport: () -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = remember(event.displayColor) {
        if (event.displayColor != 0) Color(event.displayColor) else AmberTertiary
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenCalendar)
            .testTag("device_calendar_event_${event.eventId}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = CalendarIntegrationManager.formatEventTimeRange(event),
                        style = MonoTimeStyle,
                        color = accent
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = event.calendarName,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onImport,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text("Impor", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun ScheduleTimelineCard(
    item: AgendaItem,
    meta: AgendaLocalMeta?,
    onToggle: () -> Unit,
    onQuickToggleAlarm: () -> Unit,
    onOpenSystemClock: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val contentAlpha by animateFloatAsState(
        targetValue = if (item.completed) 0.65f else 1f,
        animationSpec = tween(220),
        label = "sched_alpha"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (item.completed) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "check_scale"
    )
    val alarmActive = meta?.alarmEnabled == true && !item.completed

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = contentAlpha },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Left Time Column
        Column(
            modifier = Modifier
                .width(58.dp)
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = item.startTime.orEmpty(),
                style = MonoTimeStyle.copy(fontWeight = FontWeight.Bold),
                color = if (item.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
            )
            if (!item.endTime.isNullOrBlank()) {
                Text(
                    text = item.endTime,
                    style = MonoTimeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Timeline Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                1.dp,
                when {
                    item.completed -> MaterialTheme.colorScheme.outlineVariant
                    alarmActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                }
            ),
            modifier = Modifier
                .weight(1f)
                .pressBounce(interactionSource)
                .clip(RoundedCornerShape(18.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
                .testTag("schedule_item_${item.id}")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (item.completed) MaterialTheme.colorScheme.outline
                                else priorityTint(item.taskPriority)
                            )
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (item.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.notes.isNotBlank()) {
                            Text(
                                text = item.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = onToggle)
                            .testTag("toggle_schedule_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (item.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = stringResource(R.string.cd_toggle_task),
                            tint = if (item.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    scaleX = checkScale
                                    scaleY = checkScale
                                }
                        )
                    }
                }

                // Bottom Metadata & Quick Alarm / Calendar Badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PriorityMiniBadge(priority = item.taskPriority)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (meta?.calendarSyncEnabled == true) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EventAvailable,
                                        contentDescription = "Tersinkron Kalender",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "Kalender",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    if (!item.completed) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (alarmActive) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onQuickToggleAlarm)
                                    .testTag("quick_alarm_schedule_${item.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (alarmActive) Icons.Rounded.AlarmOn else Icons.Rounded.Alarm,
                                        contentDescription = "Toggle alarm",
                                        tint = if (alarmActive) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    if (alarmActive) {
                                        val (h, m) = AlarmIntegrationManager.extractAlarmHourMinute(
                                            startTime = item.startTime,
                                            customAlarmTime = meta.customAlarmTime,
                                            offsetMinutes = meta.alarmOffsetMinutes
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = AlarmIntegrationManager.formatHourMinute(h, m),
                                            style = MonoTimeStyle,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = onOpenSystemClock,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AlarmAdd,
                                    contentDescription = stringResource(R.string.cd_set_clock_alarm),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskItemCard(
    item: AgendaItem,
    meta: AgendaLocalMeta?,
    onToggle: () -> Unit,
    onQuickToggleAlarm: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val contentAlpha by animateFloatAsState(
        targetValue = if (item.completed) 0.65f else 1f,
        animationSpec = tween(220),
        label = "task_alpha"
    )
    val alarmActive = meta?.alarmEnabled == true && !item.completed

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (alarmActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = contentAlpha }
            .pressBounce(interactionSource)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("task_item_${item.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onToggle)
                    .testTag("toggle_task_${item.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = stringResource(R.string.cd_toggle_task),
                    tint = if (item.completed) MaterialTheme.colorScheme.primary else priorityTint(item.taskPriority),
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (item.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.notes.isNotBlank()) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PriorityMiniBadge(priority = item.taskPriority)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (alarmActive) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = meta.customAlarmTime ?: "08:00",
                                    style = MonoTimeStyle,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    if (meta?.calendarSyncEnabled == true) {
                        Icon(
                            imageVector = Icons.Rounded.EventAvailable,
                            contentDescription = "Tersinkron Kalender",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            if (!item.completed) {
                IconButton(
                    onClick = onQuickToggleAlarm,
                    modifier = Modifier.testTag("quick_alarm_task_${item.id}")
                ) {
                    Icon(
                        imageVector = if (alarmActive) Icons.Rounded.AlarmOn else Icons.Rounded.Alarm,
                        contentDescription = "Toggle alarm",
                        tint = if (alarmActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
