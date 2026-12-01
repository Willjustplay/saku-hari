package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class AgendaRepository(
    private val store: LocalDataStore
) {
    constructor(context: Context) : this(LocalDataStore.getInstance(context))

    fun observeTasks(): Flow<List<AgendaItem>> =
        store.snapshot.map { it.tasks }

    suspend fun addTask(
        title: String,
        notes: String,
        dateKey: String,
        startTime: String?,
        endTime: String?,
        priority: TaskPriority,
        category: String
    ): Result<String> {
        return try {
            val cleanTitle = title.trim()
            require(cleanTitle.length in 1..120) { "Judul tugas/jadwal harus 1–120 karakter." }
            val cleanNotes = notes.trim().take(400)
            val cleanCategory = category.trim().ifBlank { "Pribadi" }.take(30)
            val validStart = startTime?.trim()?.takeIf { Regex("^[0-9]{2}:[0-9]{2}$").matches(it) }
            val validEnd = endTime?.trim()?.takeIf { Regex("^[0-9]{2}:[0-9]{2}$").matches(it) }
            val now = System.currentTimeMillis()
            val taskId = "task_${UUID.randomUUID().toString().replace("-", "").take(12)}"

            val item = AgendaItem(
                id = taskId,
                title = cleanTitle,
                notes = cleanNotes,
                dateKey = dateKey,
                startTime = validStart,
                endTime = validEnd,
                priority = priority.name,
                category = cleanCategory,
                completed = false,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            store.update { it.copy(tasks = it.tasks + item) }
            Result.success(taskId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        taskId: String,
        title: String,
        notes: String,
        dateKey: String,
        startTime: String?,
        endTime: String?,
        priority: TaskPriority,
        category: String,
        completed: Boolean
    ): Result<Unit> {
        return try {
            require(taskId.isNotBlank()) { "ID tugas tidak valid." }
            val cleanTitle = title.trim()
            require(cleanTitle.length in 1..120) { "Judul tugas/jadwal harus 1–120 karakter." }
            val cleanNotes = notes.trim().take(400)
            val cleanCategory = category.trim().ifBlank { "Pribadi" }.take(30)
            val validStart = startTime?.trim()?.takeIf { Regex("^[0-9]{2}:[0-9]{2}$").matches(it) }
            val validEnd = endTime?.trim()?.takeIf { Regex("^[0-9]{2}:[0-9]{2}$").matches(it) }
            val now = System.currentTimeMillis()

            store.update { current ->
                val updated = current.tasks.map { t ->
                    if (t.id == taskId) {
                        t.copy(
                            title = cleanTitle,
                            notes = cleanNotes,
                            dateKey = dateKey,
                            startTime = validStart,
                            endTime = validEnd,
                            priority = priority.name,
                            category = cleanCategory,
                            completed = completed,
                            updatedAtMillis = now
                        )
                    } else t
                }
                current.copy(tasks = updated)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleCompleted(taskId: String, completed: Boolean): Result<Unit> {
        return try {
            require(taskId.isNotBlank()) { "ID tugas tidak valid." }
            val now = System.currentTimeMillis()
            store.update { current ->
                val updated = current.tasks.map { t ->
                    if (t.id == taskId) t.copy(completed = completed, updatedAtMillis = now) else t
                }
                current.copy(tasks = updated)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        return try {
            require(taskId.isNotBlank()) { "ID tugas tidak valid." }
            store.update { current ->
                current.copy(tasks = current.tasks.filterNot { it.id == taskId })
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
