package com.example.ui

import android.app.TimePickerDialog
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Formatters
import com.example.integration.AlarmIntegrationManager
import com.example.integration.AppAppearanceSettings
import com.example.integration.AppThemeMode
import com.example.integration.IntegrationSettings
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.MonoTimeStyle
import com.example.viewmodel.UpcomingAlarmInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegrationCenterSheet(
    appearance: AppAppearanceSettings,
    integrationSettings: IntegrationSettings,
    hasCalendarPermission: Boolean,
    hasNotificationPermission: Boolean,
    canScheduleExactAlarm: Boolean,
    deviceCalendarEventCount: Int,
    upcomingAlarms: List<UpcomingAlarmInfo>,
    localDataSummaryText: String,
    onDismiss: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleHideBalance: (Boolean) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onToggleShowDeviceCalendar: (Boolean) -> Unit,
    onToggleDefaultSyncCalendar: (Boolean) -> Unit,
    onOpenCalendarApp: () -> Unit,
    onUpdateDailyFinanceAlarm: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onOpenSystemClockForDailyFinance: () -> Unit,
    onCancelTaskAlarm: (taskId: String) -> Unit,
    onSendTaskToSystemClock: (UpcomingAlarmInfo) -> Unit,
    onTestAlarmNotification: () -> Unit,
    onExportBackupJson: () -> Unit,
    onImportBackupJson: () -> Unit,
    onExportTransactionsCsv: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Sheet Title
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Kalender, Alarm & Data",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Kelola ekspor/impor file backup, koneksi kalender perangkat, pengingat alarm, dan tema dinamis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 0. File Backup Import & Export Section
            IntegrationSectionCard(
                icon = Icons.Rounded.FolderZip,
                title = "Impor & Ekspor File",
                statusLabel = "Offline",
                statusPositive = true
            ) {
                Text(
                    text = localDataSummaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onExportBackupJson,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_backup_json_button")
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ekspor JSON", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onImportBackupJson,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_backup_json_button")
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Impor JSON", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onExportTransactionsCsv,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_transactions_csv_button")
                ) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ekspor Riwayat Transaksi ke Excel / CSV")
                }
            }

            // 1. Dynamic Appearance Section
            IntegrationSectionCard(
                icon = Icons.Rounded.Palette,
                title = "Tampilan Dinamis",
                statusLabel = appearance.themeMode.label,
                statusPositive = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val modes = listOf(
                        Triple(AppThemeMode.SYSTEM, "Otomatis", Icons.Rounded.BrightnessAuto),
                        Triple(AppThemeMode.LIGHT, "Terang", Icons.Rounded.LightMode),
                        Triple(AppThemeMode.DARK, "Gelap", Icons.Rounded.DarkMode)
                    )
                    modes.forEach { (mode, label, modeIcon) ->
                        val active = appearance.themeMode == mode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectThemeMode(mode) }
                                .testTag("theme_mode_${mode.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = modeIcon,
                                    contentDescription = null,
                                    tint = if (active) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ToggleSettingRow(
                        title = "Warna Dinamis (Material You)",
                        subtitle = "Sesuaikan palet warna aplikasi dengan wallpaper Android Anda",
                        checked = appearance.useDynamicColor,
                        onCheckedChange = onToggleDynamicColor,
                        testTag = "toggle_dynamic_color"
                    )
                }

                ToggleSettingRow(
                    title = "Mode Privasi Saldo",
                    subtitle = "Sembunyikan angka saldo utama di Beranda",
                    checked = appearance.hideBalance,
                    onCheckedChange = onToggleHideBalance,
                    testTag = "toggle_hide_balance"
                )
            }

            // 2. Device Calendar Integration Section
            IntegrationSectionCard(
                icon = Icons.Rounded.CalendarMonth,
                title = "Koneksi Kalender Perangkat",
                statusLabel = if (hasCalendarPermission) "Tersambung" else "Perlu Izin",
                statusPositive = hasCalendarPermission
            ) {
                if (!hasCalendarPermission) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Hubungkan dengan Google Calendar / Kalender HP agar jadwal SakuHari tersinkronisasi dua arah.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            OutlinedButton(
                                onClick = onRequestCalendarPermission,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grant_calendar_permission_button")
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Izinkan Akses Kalender")
                            }
                        }
                    }
                } else {
                    Text(
                        text = "$deviceCalendarEventCount acara kalender perangkat terdeteksi pada bulan ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ToggleSettingRow(
                        title = "Tampilkan Acara Kalender HP",
                        subtitle = "Munculkan jadwal Google/Kalender perangkat di tab Agenda",
                        checked = integrationSettings.showDeviceCalendarEvents,
                        onCheckedChange = onToggleShowDeviceCalendar,
                        testTag = "toggle_show_device_calendar"
                    )
                    ToggleSettingRow(
                        title = "Sinkronisasi Otomatis Agenda Baru",
                        subtitle = "Otomatis aktifkan sinkronisasi ke Kalender saat buat agenda",
                        checked = integrationSettings.defaultSyncToCalendar,
                        onCheckedChange = onToggleDefaultSyncCalendar,
                        testTag = "toggle_default_sync_calendar"
                    )
                }

                OutlinedButton(
                    onClick = onOpenCalendarApp,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_calendar_app_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buka Aplikasi Kalender HP")
                }
            }

            // 3. Alarm & Reminders Integration Section
            val alarmReady = hasNotificationPermission && canScheduleExactAlarm
            IntegrationSectionCard(
                icon = Icons.Rounded.Alarm,
                title = "Koneksi Alarm & Pengingat",
                statusLabel = if (alarmReady) "Siap" else "Lengkapi Izin",
                statusPositive = alarmReady
            ) {
                if (!hasNotificationPermission) {
                    PermissionWarningRow(
                        text = "Izin notifikasi diperlukan agar alarm agenda dapat berdering.",
                        actionLabel = "Izinkan",
                        onAction = onRequestNotificationPermission
                    )
                }
                if (!canScheduleExactAlarm) {
                    PermissionWarningRow(
                        text = "Aktifkan izin Alarm Tepat Waktu agar pengingat berbunyi tepat di menitnya.",
                        actionLabel = "Buka Pengaturan",
                        onAction = onOpenExactAlarmSettings
                    )
                }

                // Daily Finance Reminder Alarm
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pengingat Catat Keuangan Harian",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Alarm rutin setiap hari pukul ${
                                        AlarmIntegrationManager.formatHourMinute(
                                            integrationSettings.dailyFinanceAlarmHour,
                                            integrationSettings.dailyFinanceAlarmMinute
                                        )
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = integrationSettings.dailyFinanceAlarmEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateDailyFinanceAlarm(
                                        enabled,
                                        integrationSettings.dailyFinanceAlarmHour,
                                        integrationSettings.dailyFinanceAlarmMinute
                                    )
                                },
                                modifier = Modifier.testTag("toggle_daily_finance_alarm")
                            )
                        }

                        AnimatedVisibility(visible = integrationSettings.dailyFinanceAlarmEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        TimePickerDialog(
                                            context,
                                            { _, h, m ->
                                                onUpdateDailyFinanceAlarm(true, h, m)
                                            },
                                            integrationSettings.dailyFinanceAlarmHour,
                                            integrationSettings.dailyFinanceAlarmMinute,
                                            true
                                        ).show()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        AlarmIntegrationManager.formatHourMinute(
                                            integrationSettings.dailyFinanceAlarmHour,
                                            integrationSettings.dailyFinanceAlarmMinute
                                        )
                                    )
                                }
                                OutlinedButton(
                                    onClick = onOpenSystemClockForDailyFinance,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1.3f)
                                ) {
                                    Icon(Icons.Rounded.AlarmAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Jam Alarm HP", maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Active Agenda Alarms list
                if (upcomingAlarms.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Alarm Agenda Aktif (${upcomingAlarms.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    upcomingAlarms.take(5).forEach { alarm ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AlarmOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = alarm.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${Formatters.formatFullDateHeader(alarm.dateKey)} • ${alarm.timeLabel} (${AlarmIntegrationManager.formatCountdown(alarm.triggerMillis)})",
                                        style = MonoTimeStyle,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onSendTaskToSystemClock(alarm) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AlarmAdd,
                                        contentDescription = "Setel di Jam Alarm HP",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onCancelTaskAlarm(alarm.taskId) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AlarmOff,
                                        contentDescription = "Matikan alarm",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Test Alarm button
                OutlinedButton(
                    onClick = onTestAlarmNotification,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_alarm_notification_button")
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Uji Notifikasi Alarm Sekarang")
                }
            }
        }
    }
}

@Composable
private fun IntegrationSectionCard(
    icon: ImageVector,
    title: String,
    statusLabel: String,
    statusPositive: Boolean,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (statusPositive) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (statusPositive) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (statusPositive) MaterialTheme.colorScheme.primary else AmberTertiary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (statusPositive) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PermissionWarningRow(
    text: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
