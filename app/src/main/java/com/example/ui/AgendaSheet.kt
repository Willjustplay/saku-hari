package com.example.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AgendaItem
import com.example.data.AppCategories
import com.example.data.Formatters
import com.example.data.TaskPriority
import com.example.integration.AgendaLocalMeta
import com.example.integration.AlarmIntegrationManager
import com.example.integration.CalendarIntegrationManager
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AgendaEditorSheet(
    existingItem: AgendaItem?,
    existingMeta: AgendaLocalMeta?,
    defaultDateKey: String,
    defaultSyncToCalendar: Boolean,
    hasCalendarWritePermission: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onFeedbackMessage: (String) -> Unit,
    onSave: (
        title: String,
        notes: String,
        dateKey: String,
        startTime: String?,
        endTime: String?,
        priority: TaskPriority,
        category: String,
        alarmEnabled: Boolean,
        alarmOffsetMinutes: Int,
        customAlarmTime: String?,
        loudAlarm: Boolean,
        syncToCalendar: Boolean
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(existingItem) { mutableStateOf(existingItem?.title.orEmpty()) }
    var notes by remember(existingItem) { mutableStateOf(existingItem?.notes.orEmpty()) }
    var dateKey by remember(existingItem, defaultDateKey) {
        mutableStateOf(existingItem?.dateKey ?: defaultDateKey)
    }
    var hasTime by remember(existingItem) { mutableStateOf(existingItem?.hasScheduleTime ?: false) }
    var startTime by remember(existingItem) { mutableStateOf(existingItem?.startTime ?: "09:00") }
    var endTime by remember(existingItem) { mutableStateOf(existingItem?.endTime ?: "10:00") }
    var priority by remember(existingItem) {
        mutableStateOf(existingItem?.taskPriority ?: TaskPriority.MEDIUM)
    }
    var category by remember(existingItem) {
        mutableStateOf(existingItem?.category ?: AppCategories.taskCategories.first())
    }

    // Alarm & Calendar integration states
    var alarmEnabled by remember(existingItem, existingMeta) {
        mutableStateOf(existingMeta?.alarmEnabled ?: false)
    }
    var alarmOffsetMinutes by remember(existingItem, existingMeta) {
        mutableIntStateOf(existingMeta?.alarmOffsetMinutes ?: 0)
    }
    var customAlarmTime by remember(existingItem, existingMeta) {
        mutableStateOf(existingMeta?.customAlarmTime ?: "08:00")
    }
    var loudAlarm by remember(existingItem, existingMeta) {
        mutableStateOf(existingMeta?.loudAlarm ?: true)
    }
    var syncToCalendar by remember(existingItem, existingMeta, defaultSyncToCalendar) {
        mutableStateOf(
            existingMeta?.calendarSyncEnabled
                ?: (existingItem == null && defaultSyncToCalendar && hasCalendarWritePermission)
        )
    }

    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingItem == null) "Tambah Tugas / Jadwal" else "Edit Agenda",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (existingItem != null && onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        enabled = !isSaving,
                        modifier = Modifier.testTag("delete_agenda_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it.take(120)
                    validationError = null
                },
                label = { Text("Judul Tugas atau Jadwal") },
                placeholder = { Text("Contoh: Bayar tagihan internet / Rapat klien") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agenda_title_input")
            )

            // Date selector
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        val cal = Formatters.parseDateKey(dateKey) ?: Calendar.getInstance()
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                dateKey = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    }
                    .testTag("agenda_date_picker")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = Formatters.formatFullDateHeader(dateKey),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Toggle Schedule Time Marker
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Penanda Waktu Jadwal",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Aktifkan untuk menjadikannya jadwal berwaktu",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = hasTime,
                            onCheckedChange = { hasTime = it },
                            modifier = Modifier.testTag("agenda_time_switch")
                        )
                    }

                    AnimatedVisibility(visible = hasTime) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TimePickerTile(
                                label = "Mulai",
                                value = startTime,
                                onClick = {
                                    val parts = startTime.split(":")
                                    TimePickerDialog(
                                        context,
                                        { _, h, m ->
                                            startTime = String.format(Locale.US, "%02d:%02d", h, m)
                                        },
                                        parts.getOrNull(0)?.toIntOrNull() ?: 9,
                                        parts.getOrNull(1)?.toIntOrNull() ?: 0,
                                        true
                                    ).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("agenda_start_time_picker")
                            )
                            TimePickerTile(
                                label = "Selesai",
                                value = endTime,
                                onClick = {
                                    val parts = endTime.split(":")
                                    TimePickerDialog(
                                        context,
                                        { _, h, m ->
                                            endTime = String.format(Locale.US, "%02d:%02d", h, m)
                                        },
                                        parts.getOrNull(0)?.toIntOrNull() ?: 10,
                                        parts.getOrNull(1)?.toIntOrNull() ?: 0,
                                        true
                                    ).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("agenda_end_time_picker")
                            )
                        }
                    }
                }
            }

            // Alarm & Reminder Integration Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (alarmEnabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(
                    1.dp,
                    if (alarmEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Alarm & Pengingat",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (alarmEnabled) {
                                        val (h, m) = AlarmIntegrationManager.extractAlarmHourMinute(
                                            startTime = if (hasTime) startTime else null,
                                            customAlarmTime = customAlarmTime,
                                            offsetMinutes = alarmOffsetMinutes
                                        )
                                        "Berdering pukul ${AlarmIntegrationManager.formatHourMinute(h, m)}"
                                    } else {
                                        "Setel pengingat otomatis di perangkat"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = alarmEnabled,
                            onCheckedChange = { checked ->
                                alarmEnabled = checked
                                if (checked && !AlarmIntegrationManager.hasNotificationPermission(context)) {
                                    onRequestNotificationPermission()
                                }
                            },
                            modifier = Modifier.testTag("agenda_alarm_switch")
                        )
                    }

                    AnimatedVisibility(visible = alarmEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (hasTime) {
                                Text(
                                    text = "Waktu Pengingat",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(AlarmIntegrationManager.leadTimeOptions) { (minutes, label) ->
                                        FilterChip(
                                            selected = alarmOffsetMinutes == minutes,
                                            onClick = { alarmOffsetMinutes = minutes },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("alarm_offset_$minutes")
                                        )
                                    }
                                }
                            } else {
                                TimePickerTile(
                                    label = "Jam Alarm Pengingat",
                                    value = customAlarmTime,
                                    onClick = {
                                        val parts = customAlarmTime.split(":")
                                        TimePickerDialog(
                                            context,
                                            { _, h, m ->
                                                customAlarmTime = String.format(Locale.US, "%02d:%02d", h, m)
                                            },
                                            parts.getOrNull(0)?.toIntOrNull() ?: 8,
                                            parts.getOrNull(1)?.toIntOrNull() ?: 0,
                                            true
                                        ).show()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("agenda_custom_alarm_time_picker")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (loudAlarm) "Mode Alarm Berdering & Getar" else "Mode Notifikasi Lembut",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Switch(
                                    checked = loudAlarm,
                                    onCheckedChange = { loudAlarm = it },
                                    modifier = Modifier.testTag("agenda_loud_alarm_switch")
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val (h, m) = AlarmIntegrationManager.extractAlarmHourMinute(
                                        startTime = if (hasTime) startTime else null,
                                        customAlarmTime = customAlarmTime,
                                        offsetMinutes = alarmOffsetMinutes
                                    )
                                    val opened = AlarmIntegrationManager.openSystemClockAlarm(
                                        context = context,
                                        hour = h,
                                        minute = m,
                                        message = title.trim().ifBlank { "Agenda SakuHari" }
                                    )
                                    if (!opened) {
                                        onFeedbackMessage("Aplikasi Jam Alarm perangkat tidak ditemukan.")
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("agenda_open_system_clock_button")
                            ) {
                                Icon(Icons.Rounded.AlarmAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Setel juga di Jam Alarm HP")
                            }
                        }
                    }
                }
            }

            // Device Calendar Sync Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (syncToCalendar) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Sinkronkan ke Kalender HP",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (hasCalendarWritePermission) {
                                        "Simpan otomatis ke Google / Kalender perangkat"
                                    } else {
                                        "Aktifkan izin kalender atau buka langsung di aplikasi Kalender"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = syncToCalendar,
                            onCheckedChange = { checked ->
                                syncToCalendar = checked
                                if (checked && !hasCalendarWritePermission) {
                                    onRequestCalendarPermission()
                                }
                            },
                            modifier = Modifier.testTag("agenda_calendar_sync_switch")
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val opened = CalendarIntegrationManager.launchInsertEvent(
                                context = context,
                                title = title.trim().ifBlank { "Agenda SakuHari" },
                                notes = notes,
                                dateKey = dateKey,
                                startTime = if (hasTime) startTime else null,
                                endTime = if (hasTime) endTime else null,
                                category = category
                            )
                            if (!opened) {
                                onFeedbackMessage("Aplikasi Kalender perangkat tidak ditemukan.")
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("agenda_open_calendar_intent_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buka / Tambah di Aplikasi Kalender")
                    }
                }
            }

            // Priority selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Prioritas", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = when (p) {
                                    TaskPriority.HIGH -> MaterialTheme.colorScheme.errorContainer
                                    TaskPriority.MEDIUM -> MaterialTheme.colorScheme.tertiaryContainer
                                    TaskPriority.LOW -> MaterialTheme.colorScheme.primaryContainer
                                },
                                selectedLabelColor = when (p) {
                                    TaskPriority.HIGH -> MaterialTheme.colorScheme.onErrorContainer
                                    TaskPriority.MEDIUM -> MaterialTheme.colorScheme.onTertiaryContainer
                                    TaskPriority.LOW -> MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            ),
                            modifier = Modifier.testTag("agenda_pick_priority_${p.name.lowercase()}")
                        )
                    }
                }
            }

            // Category selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kategori", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppCategories.taskCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(400) },
                label = { Text("Catatan tambahan (opsional)") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agenda_notes_input")
            )

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) {
                        validationError = "Judul tugas atau jadwal wajib diisi."
                    } else {
                        onSave(
                            cleanTitle,
                            notes,
                            dateKey,
                            if (hasTime) startTime else null,
                            if (hasTime) endTime else null,
                            priority,
                            category,
                            alarmEnabled,
                            alarmOffsetMinutes,
                            if (!hasTime && alarmEnabled) customAlarmTime else null,
                            loudAlarm,
                            syncToCalendar
                        )
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("agenda_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = if (existingItem == null) "Simpan Agenda" else "Perbarui Agenda",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun TimePickerTile(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
