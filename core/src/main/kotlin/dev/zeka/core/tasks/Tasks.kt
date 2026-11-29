package dev.zeka.core.tasks

import dev.zeka.core.util.Ids
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Görev durumu. */
enum class TaskStatus { QUEUED, RUNNING, PAUSED, COMPLETED, FAILED, CANCELLED, AWAITING_APPROVAL }

/**
 * Otonom görev. `action` süspansiyonlu bir işlevdir; görev çalıştırıldığında
 * çağrılır ve sonucunu `result` alanına yazar.
 */
data class Task(
    val id: String,
    val title: String,
    val description: String = "",
    val priority: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    var status: TaskStatus = TaskStatus.QUEUED,
    var progress: Float = 0f,
    var result: String? = null,
    var error: String? = null,
    var retries: Int = 0,
    val action: (suspend (Task) -> String)? = null,
)

/**
 * Görev yöneticisi: sıraya alma, önceliklendirme, duraklatma, devam ettirme,
 * iptal ve güvenli yeniden deneme işlevlerini sağlar.
 */
class TaskManager {

    private val mutex = Mutex()
    private val tasks = mutableListOf<Task>()

    suspend fun enqueue(
        title: String,
        description: String = "",
        priority: Int = 1,
        action: suspend (Task) -> String,
    ): Task {
        val task = Task(
            id = Ids.new("task_"),
            title = title,
            description = description,
            priority = priority,
            action = action,
        )
        mutex.withLock { tasks.add(task) }
        return task
    }

    suspend fun all(): List<Task> = mutex.withLock {
        tasks.sortedWith(compareBy<Task> { it.priority }.thenBy { it.createdAt })
    }

    suspend fun get(id: String): Task? = mutex.withLock { tasks.find { it.id == id } }

    suspend fun pause(id: String) {
        mutex.withLock {
            tasks.find { it.id == id }?.let {
                if (it.status == TaskStatus.RUNNING) it.status = TaskStatus.PAUSED
            }
        }
    }

    suspend fun resume(id: String) {
        mutex.withLock {
            tasks.find { it.id == id }?.let {
                if (it.status == TaskStatus.PAUSED) it.status = TaskStatus.QUEUED
            }
        }
    }

    suspend fun cancel(id: String) {
        mutex.withLock { tasks.find { it.id == id }?.let { it.status = TaskStatus.CANCELLED } }
    }

    /** Sıradaki en yüksek öncelikli görevi çalıştırır. */
    suspend fun runNext(): Task? {
        val next = mutex.withLock {
            tasks.filter { it.status == TaskStatus.QUEUED }.minByOrNull { it.priority }
        } ?: return null

        next.status = TaskStatus.RUNNING
        try {
            val action = next.action ?: throw IllegalStateException("Eylem tanımlı değil")
            next.result = action(next)
            next.progress = 1f
            next.status = TaskStatus.COMPLETED
        } catch (e: Exception) {
            next.error = e.message
            next.status = TaskStatus.FAILED
        }
        return next
    }

    /** Başarısız görevleri güvenli biçimde yeniden dener. */
    suspend fun retryFailed(maxAttempts: Int = 3): List<Task> {
        val failed = mutex.withLock { tasks.filter { it.status == TaskStatus.FAILED && it.retries < maxAttempts } }
        val rerun = mutableListOf<Task>()
        for (t in failed) {
            t.retries += 1
            t.status = TaskStatus.QUEUED
            t.error = null
            runNext()?.let { rerun.add(it) }
        }
        return rerun
    }
}
