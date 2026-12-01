package com.example.data

import android.content.Context
import android.net.Uri
import com.example.integration.AgendaLocalMeta
import com.example.integration.AlarmIntegrationManager
import com.example.integration.AppAppearanceSettings
import com.example.integration.AppThemeMode
import com.example.integration.IntegrationPrefsStore
import com.example.integration.IntegrationSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

enum class BackupImportMode {
    REPLACE,
    MERGE
}

data class BackupPayload(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val profileName: String?,
    val snapshot: LocalDatabaseSnapshot,
    val appearance: AppAppearanceSettings?,
    val integrationSettings: IntegrationSettings?,
    val agendaMeta: Map<String, AgendaLocalMeta>
)

data class BackupImportSummary(
    val walletsCount: Int,
    val transactionsCount: Int,
    val budgetsCount: Int,
    val tasksCount: Int
)

/**
 * Handles JSON full backup export/import and CSV transaction export via Android Storage Access Framework (SAF).
 */
object DataBackupManager {
    private const val CURRENT_SCHEMA_VERSION = 1
    private const val APP_IDENTIFIER = "SakuHari"
    private const val UTF8_BOM = "\uFEFF"

    fun suggestedBackupFileName(): String =
        "SakuHari_Backup_${Formatters.todayDateKey()}.json"

    fun suggestedTransactionsCsvFileName(): String =
        "SakuHari_Transaksi_${Formatters.todayDateKey()}.csv"

    fun buildBackupJson(
        snapshot: LocalDatabaseSnapshot,
        prefsStore: IntegrationPrefsStore
    ): String {
        val appearance = prefsStore.appearance.value
        val settings = prefsStore.settings.value
        val metaMap = prefsStore.getAllAgendaMeta()

        val root = JSONObject().apply {
            put("app", APP_IDENTIFIER)
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("exportedAtMillis", System.currentTimeMillis())
            put("profileName", prefsStore.profileName.value)
            put("data", LocalDataStore.encodeSnapshot(snapshot))
            put("appearance", JSONObject().apply {
                put("themeMode", appearance.themeMode.name)
                put("useDynamicColor", appearance.useDynamicColor)
                put("hideBalance", appearance.hideBalance)
            })
            put("integrationSettings", JSONObject().apply {
                put("showDeviceCalendarEvents", settings.showDeviceCalendarEvents)
                put("defaultSyncToCalendar", settings.defaultSyncToCalendar)
                put("dailyFinanceAlarmEnabled", settings.dailyFinanceAlarmEnabled)
                put("dailyFinanceAlarmHour", settings.dailyFinanceAlarmHour)
                put("dailyFinanceAlarmMinute", settings.dailyFinanceAlarmMinute)
            })
            put("agendaMeta", JSONObject().apply {
                metaMap.forEach { (taskId, meta) ->
                    put(taskId, JSONObject().apply {
                        put("alarmEnabled", meta.alarmEnabled)
                        put("alarmOffsetMinutes", meta.alarmOffsetMinutes)
                        put("customAlarmTime", meta.customAlarmTime ?: "")
                        put("loudAlarm", meta.loudAlarm)
                        put("calendarSyncEnabled", meta.calendarSyncEnabled)
                        // Note: calendarEventId is device-specific so we intentionally don't carry stale IDs across devices
                        put("cachedTitle", meta.cachedTitle)
                        put("cachedDateKey", meta.cachedDateKey)
                        put("cachedStartTime", meta.cachedStartTime ?: "")
                        put("cachedNotes", meta.cachedNotes)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): Result<BackupPayload> {
        return runCatching {
            val trimmed = rawJson.trim().removePrefix(UTF8_BOM)
            require(trimmed.isNotEmpty()) { "File backup kosong." }
            val root = JSONObject(trimmed)

            val appTag = root.optString("app", "")
            val hasDataObj = root.has("data") && root.optJSONObject("data") != null
            val hasDirectArrays = root.has("wallets") || root.has("transactions") || root.has("tasks") || root.has("budgets")
            require(hasDataObj || hasDirectArrays) {
                "Format file tidak dikenali sebagai backup SakuHari (.json)."
            }
            if (appTag.isNotBlank() && !appTag.equals(APP_IDENTIFIER, ignoreCase = true)) {
                throw IllegalArgumentException("File ini bukan backup dari aplikasi SakuHari.")
            }

            val dataObj = if (hasDataObj) root.getJSONObject("data") else root
            val snapshot = LocalDataStore.decodeSnapshot(dataObj)

            val appearance = root.optJSONObject("appearance")?.let { obj ->
                AppAppearanceSettings(
                    themeMode = AppThemeMode.fromRaw(obj.optString("themeMode")),
                    useDynamicColor = obj.optBoolean("useDynamicColor", false),
                    hideBalance = obj.optBoolean("hideBalance", false)
                )
            }

            val settings = root.optJSONObject("integrationSettings")?.let { obj ->
                IntegrationSettings(
                    showDeviceCalendarEvents = obj.optBoolean("showDeviceCalendarEvents", true),
                    defaultSyncToCalendar = obj.optBoolean("defaultSyncToCalendar", false),
                    dailyFinanceAlarmEnabled = obj.optBoolean("dailyFinanceAlarmEnabled", false),
                    dailyFinanceAlarmHour = obj.optInt("dailyFinanceAlarmHour", 20).coerceIn(0, 23),
                    dailyFinanceAlarmMinute = obj.optInt("dailyFinanceAlarmMinute", 0).coerceIn(0, 59)
                )
            }

            val metaMap = linkedMapOf<String, AgendaLocalMeta>()
            val metaObj = root.optJSONObject("agendaMeta")
            if (metaObj != null) {
                val keys = metaObj.keys()
                while (keys.hasNext()) {
                    val taskId = keys.next()
                    val obj = metaObj.optJSONObject(taskId) ?: continue
                    metaMap[taskId] = AgendaLocalMeta(
                        taskId = taskId,
                        alarmEnabled = obj.optBoolean("alarmEnabled", false),
                        alarmOffsetMinutes = obj.optInt("alarmOffsetMinutes", 0),
                        customAlarmTime = obj.optString("customAlarmTime", "").takeIf { it.isNotBlank() },
                        loudAlarm = obj.optBoolean("loudAlarm", true),
                        calendarSyncEnabled = obj.optBoolean("calendarSyncEnabled", false),
                        calendarEventId = null,
                        cachedTitle = obj.optString("cachedTitle", ""),
                        cachedDateKey = obj.optString("cachedDateKey", ""),
                        cachedStartTime = obj.optString("cachedStartTime", "").takeIf { it.isNotBlank() },
                        cachedNotes = obj.optString("cachedNotes", "")
                    )
                }
            }

            BackupPayload(
                schemaVersion = root.optInt("schemaVersion", 1),
                exportedAtMillis = root.optLong("exportedAtMillis", 0L),
                profileName = root.optString("profileName", "").trim().takeIf { it.isNotBlank() },
                snapshot = snapshot,
                appearance = appearance,
                integrationSettings = settings,
                agendaMeta = metaMap
            )
        }
    }

    suspend fun applyBackup(
        context: Context,
        payload: BackupPayload,
        mode: BackupImportMode,
        localStore: LocalDataStore,
        prefsStore: IntegrationPrefsStore
    ): BackupImportSummary {
        // Cancel existing alarms before replacing so no orphan alarms remain
        if (mode == BackupImportMode.REPLACE) {
            prefsStore.getAllAgendaMeta().keys.forEach { taskId ->
                AlarmIntegrationManager.cancelAgendaAlarm(context, taskId)
            }
            AlarmIntegrationManager.cancelDailyFinanceReminder(context)
        }

        val finalSnapshot = localStore.update { current ->
            when (mode) {
                BackupImportMode.REPLACE -> {
                    val ensuredWallets = payload.snapshot.wallets.ifEmpty { current.wallets }
                    payload.snapshot.copy(wallets = ensuredWallets)
                }
                BackupImportMode.MERGE -> {
                    LocalDatabaseSnapshot(
                        wallets = mergeById(current.wallets, payload.snapshot.wallets) { it.id },
                        transactions = mergeById(current.transactions, payload.snapshot.transactions) { it.id },
                        budgets = mergeById(current.budgets, payload.snapshot.budgets) { it.id },
                        tasks = mergeById(current.tasks, payload.snapshot.tasks) { it.id }
                    )
                }
            }
        }

        if (mode == BackupImportMode.REPLACE) {
            payload.profileName?.let { prefsStore.setProfileName(it) }
            payload.appearance?.let { app ->
                prefsStore.setThemeMode(app.themeMode)
                prefsStore.setUseDynamicColor(app.useDynamicColor)
                prefsStore.setHideBalance(app.hideBalance)
            }
            payload.integrationSettings?.let { s ->
                prefsStore.setShowDeviceCalendarEvents(s.showDeviceCalendarEvents)
                prefsStore.setDefaultSyncToCalendar(s.defaultSyncToCalendar)
                prefsStore.updateDailyFinanceAlarm(
                    s.dailyFinanceAlarmEnabled,
                    s.dailyFinanceAlarmHour,
                    s.dailyFinanceAlarmMinute
                )
            }
            prefsStore.replaceAgendaMetaMap(payload.agendaMeta)
        } else {
            prefsStore.mergeAgendaMetaMap(payload.agendaMeta)
        }

        AlarmIntegrationManager.rescheduleAllStoredAlarms(context)

        return BackupImportSummary(
            walletsCount = finalSnapshot.wallets.size,
            transactionsCount = finalSnapshot.transactions.size,
            budgetsCount = finalSnapshot.budgets.size,
            tasksCount = finalSnapshot.tasks.size
        )
    }

    fun buildTransactionsCsv(transactions: List<FinanceTransaction>): String {
        val sorted = transactions.sortedWith(
            compareByDescending<FinanceTransaction> { it.dateKey }
                .thenByDescending { it.timeLabel }
                .thenByDescending { it.createdAtMillis }
        )
        return buildString {
            append(UTF8_BOM)
            append("Tanggal,Waktu,Jenis,Kategori,Nominal,Dompet,Catatan\n")
            sorted.forEach { tx ->
                append(csvCell(tx.dateKey)).append(',')
                append(csvCell(tx.timeLabel)).append(',')
                append(csvCell(tx.transactionType.label)).append(',')
                append(csvCell(tx.category)).append(',')
                val signedAmount = if (tx.transactionType == TransactionType.INCOME) tx.amount else -tx.amount
                append(signedAmount).append(',')
                append(csvCell(tx.walletName)).append(',')
                append(csvCell(tx.note)).append('\n')
            }
        }
    }

    private fun csvCell(raw: String): String {
        val needsQuote = raw.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (!needsQuote) {
            raw
        } else {
            "\"${raw.replace("\"", "\"\"")}\""
        }
    }

    private fun <T> mergeById(existing: List<T>, incoming: List<T>, idSelector: (T) -> String): List<T> {
        val map = linkedMapOf<String, T>()
        existing.forEach { map[idSelector(it)] = it }
        incoming.forEach { map[idSelector(it)] = it }
        return map.values.toList()
    }

    suspend fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val out = context.contentResolver.openOutputStream(uri, "wt")
                    ?: context.contentResolver.openOutputStream(uri)
                    ?: throw IOException("Tidak dapat membuka lokasi penyimpanan file.")
                out.use { stream ->
                    stream.write(content.toByteArray(Charsets.UTF_8))
                    stream.flush()
                }
            }
        }

    suspend fun readTextFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IOException("Tidak dapat membaca file yang dipilih.")
                input.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                }
            }
        }
}
