package dev.zeka.core.tasks

import dev.zeka.core.util.Ids
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Zamanlanmış görev. */
@Serializable
data class ScheduledTask(
    val id: String,
    val title: String,
    val runAtMillis: Long,
    val createdAt: Long = System.currentTimeMillis(),
    var executed: Boolean = false,
    var result: String? = null,
)

/**
 * Basit zamanlayıcı: zamanı gelen görevleri tespit eder ve işaretler.
 * Gerçek arka plan yürütme için AlarmManager/WorkManager entegrasyonu
 * ileride eklenebilir.
 */
class Scheduler(private val file: File) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private var tasks: MutableList<ScheduledTask> = load()

    @Synchronized
    fun all(): List<ScheduledTask> = tasks.toList().sortedBy { it.runAtMillis }

    @Synchronized
    fun schedule(title: String, runAtMillis: Long): ScheduledTask {
        val t = ScheduledTask(Ids.new("sched_"), title, runAtMillis)
        tasks.add(t)
        persist()
        return t
    }

    /** Vadesi geçmiş ve henüz çalıştırılmamış görevleri döndürür. */
    @Synchronized
    fun dueTasks(now: Long = System.currentTimeMillis()): List<ScheduledTask> =
        tasks.filter { !it.executed && it.runAtMillis <= now }

    @Synchronized
    fun markExecuted(id: String, result: String) {
        tasks = tasks.map {
            if (it.id == id) it.copy(executed = true, result = result) else it
        }.toMutableList()
        persist()
    }

    @Synchronized
    fun cancel(id: String) {
        tasks.removeAll { it.id == id }
        persist()
    }

    private fun load(): MutableList<ScheduledTask> {
        if (!file.exists()) return mutableListOf()
        return try {
            json.decodeFromString<List<ScheduledTask>>(file.readText()).toMutableList()
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun persist() {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(tasks.toList()))
    }
}
