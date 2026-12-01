package com.example.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class LocalDatabaseSnapshot(
    val wallets: List<Wallet> = emptyList(),
    val transactions: List<FinanceTransaction> = emptyList(),
    val budgets: List<MonthlyBudget> = emptyList(),
    val tasks: List<AgendaItem> = emptyList()
)

/**
 * Offline-first local JSON storage for SakuHari.
 * Persists wallets, transactions, budgets, and agenda tasks atomically in app internal storage.
 */
class LocalDataStore private constructor(
    private val storageFile: File
) {
    private val mutex = Mutex()

    private val _snapshot = MutableStateFlow(loadFromDisk())
    val snapshot: StateFlow<LocalDatabaseSnapshot> = _snapshot.asStateFlow()

    val currentSnapshot: LocalDatabaseSnapshot
        get() = _snapshot.value

    suspend fun update(transform: (LocalDatabaseSnapshot) -> LocalDatabaseSnapshot): LocalDatabaseSnapshot {
        return mutex.withLock {
            val next = transform(_snapshot.value)
            withContext(Dispatchers.IO) {
                writeToDiskAtomic(next)
            }
            _snapshot.value = next
            next
        }
    }

    private fun loadFromDisk(): LocalDatabaseSnapshot {
        if (!storageFile.exists()) return LocalDatabaseSnapshot()
        return runCatching {
            val text = storageFile.readText(Charsets.UTF_8)
            if (text.isBlank()) return LocalDatabaseSnapshot()
            decodeSnapshot(JSONObject(text))
        }.onFailure { err ->
            Log.e(TAG, "Failed to read local database file, starting fresh", err)
        }.getOrDefault(LocalDatabaseSnapshot())
    }

    private fun writeToDiskAtomic(data: LocalDatabaseSnapshot) {
        storageFile.parentFile?.mkdirs()
        val tempFile = File(storageFile.parentFile, "${storageFile.name}.tmp")
        val json = encodeSnapshot(data).toString(2)
        tempFile.writeText(json, Charsets.UTF_8)
        if (!tempFile.renameTo(storageFile)) {
            storageFile.writeText(json, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    companion object {
        private const val TAG = "LocalDataStore"
        private const val FILE_NAME = "sakuhari_local_data.json"

        @Volatile
        private var INSTANCE: LocalDataStore? = null

        fun getInstance(context: Context): LocalDataStore =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalDataStore(
                    File(context.applicationContext.filesDir, FILE_NAME)
                ).also { INSTANCE = it }
            }

        internal fun createForTest(file: File): LocalDataStore = LocalDataStore(file)

        fun encodeSnapshot(data: LocalDatabaseSnapshot): JSONObject = JSONObject().apply {
            put("wallets", JSONArray().apply {
                data.wallets.forEach { w ->
                    put(JSONObject().apply {
                        put("id", w.id)
                        put("name", w.name)
                        put("type", w.type)
                        put("balance", w.balance)
                        put("colorHex", w.colorHex)
                        put("createdAtMillis", w.createdAtMillis)
                        put("updatedAtMillis", w.updatedAtMillis)
                    })
                }
            })
            put("transactions", JSONArray().apply {
                data.transactions.forEach { tx ->
                    put(JSONObject().apply {
                        put("id", tx.id)
                        put("type", tx.type)
                        put("amount", tx.amount)
                        put("category", tx.category)
                        put("walletId", tx.walletId)
                        put("walletName", tx.walletName)
                        put("note", tx.note)
                        put("dateKey", tx.dateKey)
                        put("monthKey", tx.monthKey)
                        put("timeLabel", tx.timeLabel)
                        put("createdAtMillis", tx.createdAtMillis)
                        put("updatedAtMillis", tx.updatedAtMillis)
                    })
                }
            })
            put("budgets", JSONArray().apply {
                data.budgets.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("monthKey", b.monthKey)
                        put("category", b.category)
                        put("limitAmount", b.limitAmount)
                        put("createdAtMillis", b.createdAtMillis)
                        put("updatedAtMillis", b.updatedAtMillis)
                    })
                }
            })
            put("tasks", JSONArray().apply {
                data.tasks.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("notes", t.notes)
                        put("dateKey", t.dateKey)
                        if (!t.startTime.isNullOrBlank()) put("startTime", t.startTime)
                        if (!t.endTime.isNullOrBlank()) put("endTime", t.endTime)
                        put("priority", t.priority)
                        put("category", t.category)
                        put("completed", t.completed)
                        put("createdAtMillis", t.createdAtMillis)
                        put("updatedAtMillis", t.updatedAtMillis)
                    })
                }
            })
        }

        fun decodeSnapshot(root: JSONObject): LocalDatabaseSnapshot {
            val wallets = mutableListOf<Wallet>()
            val walletsArr = root.optJSONArray("wallets")
            if (walletsArr != null) {
                for (i in 0 until walletsArr.length()) {
                    val obj = walletsArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val name = obj.optString("name", "").trim()
                    if (id.isBlank() || name.isBlank()) continue
                    wallets.add(
                        Wallet(
                            id = id,
                            name = name.take(40),
                            type = WalletType.fromRaw(obj.optString("type")).name,
                            balance = obj.optLong("balance", 0L),
                            colorHex = obj.optString("colorHex", "#0F6A53")
                                .takeIf { Regex("^#[0-9A-Fa-f]{6,8}$").matches(it) } ?: "#0F6A53",
                            createdAtMillis = obj.optLong("createdAtMillis", 0L),
                            updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                        )
                    )
                }
            }

            val transactions = mutableListOf<FinanceTransaction>()
            val txArr = root.optJSONArray("transactions")
            if (txArr != null) {
                for (i in 0 until txArr.length()) {
                    val obj = txArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val amount = obj.optLong("amount", 0L)
                    if (id.isBlank() || amount <= 0L) continue
                    val dateKey = obj.optString("dateKey", Formatters.todayDateKey())
                    transactions.add(
                        FinanceTransaction(
                            id = id,
                            type = TransactionType.fromRaw(obj.optString("type")).name,
                            amount = amount,
                            category = obj.optString("category", "Lainnya").trim().ifBlank { "Lainnya" }.take(40),
                            walletId = obj.optString("walletId", "").trim(),
                            walletName = obj.optString("walletName", "Dompet").trim().ifBlank { "Dompet" }.take(40),
                            note = obj.optString("note", "").trim().take(200),
                            dateKey = dateKey,
                            monthKey = obj.optString("monthKey", "").ifBlank { Formatters.monthKeyFromDateKey(dateKey) },
                            timeLabel = obj.optString("timeLabel", "00:00").ifBlank { "00:00" },
                            createdAtMillis = obj.optLong("createdAtMillis", 0L),
                            updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                        )
                    )
                }
            }

            val budgets = mutableListOf<MonthlyBudget>()
            val budgetsArr = root.optJSONArray("budgets")
            if (budgetsArr != null) {
                for (i in 0 until budgetsArr.length()) {
                    val obj = budgetsArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val category = obj.optString("category", "").trim()
                    val limit = obj.optLong("limitAmount", 0L)
                    if (id.isBlank() || category.isBlank() || limit <= 0L) continue
                    budgets.add(
                        MonthlyBudget(
                            id = id,
                            monthKey = obj.optString("monthKey", Formatters.currentMonthKey()),
                            category = category.take(40),
                            limitAmount = limit,
                            createdAtMillis = obj.optLong("createdAtMillis", 0L),
                            updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                        )
                    )
                }
            }

            val tasks = mutableListOf<AgendaItem>()
            val tasksArr = root.optJSONArray("tasks")
            if (tasksArr != null) {
                for (i in 0 until tasksArr.length()) {
                    val obj = tasksArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val title = obj.optString("title", "").trim()
                    if (id.isBlank() || title.isBlank()) continue
                    val rawStart = obj.optString("startTime", "").trim().takeIf { Regex("^[0-9]{2}:[0-9]{2}$").matches(it) }
                    val rawEnd = obj.optString("endTime", "").trim().takeIf { Regex("^[0-9]{2}:[0-9]{2}$").matches(it) }
                    tasks.add(
                        AgendaItem(
                            id = id,
                            title = title.take(120),
                            notes = obj.optString("notes", "").trim().take(400),
                            dateKey = obj.optString("dateKey", Formatters.todayDateKey()),
                            startTime = rawStart,
                            endTime = rawEnd,
                            priority = TaskPriority.fromRaw(obj.optString("priority")).name,
                            category = obj.optString("category", "Pribadi").trim().ifBlank { "Pribadi" }.take(30),
                            completed = obj.optBoolean("completed", false),
                            createdAtMillis = obj.optLong("createdAtMillis", 0L),
                            updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                        )
                    )
                }
            }

            return LocalDatabaseSnapshot(
                wallets = wallets,
                transactions = transactions,
                budgets = budgets,
                tasks = tasks
            )
        }
    }
}
