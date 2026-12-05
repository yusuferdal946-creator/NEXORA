package dev.zeka.core.memory

import dev.zeka.core.util.Ids
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Hata hafızası kaydı: geçmişte yapılan bir hata ve ders. */
@Serializable
data class Lesson(
    val id: String,
    val whatFailed: String,
    val cause: String,
    val fix: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Hata hafızası: önceden yapılan hatalardan ders çıkarmayı sağlar.
 * Benzer hatalar tekrar ettiğinde kayıtlı dersi hatırlatır.
 */
class LessonsStore(private val file: File) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private var lessons: MutableList<Lesson> = load()

    @Synchronized
    fun all(): List<Lesson> = lessons.toList().sortedByDescending { it.createdAt }

    @Synchronized
    fun add(whatFailed: String, cause: String, fix: String): Lesson {
        val l = Lesson(Ids.new("lesson_"), whatFailed, cause, fix)
        lessons.add(l)
        persist()
        return l
    }

    @Synchronized
    fun delete(id: String) {
        lessons.removeAll { it.id == id }
        persist()
    }

    /** Yeni bir hatayla eşleşen kayıtlı dersleri döndürür. */
    fun findRelevant(error: String): List<Lesson> {
        val e = error.lowercase()
        return lessons.filter { l ->
            l.whatFailed.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).any { it.length > 3 && e.contains(it) }
        }
    }

    private fun load(): MutableList<Lesson> {
        if (!file.exists()) return mutableListOf()
        return try {
            json.decodeFromString<List<Lesson>>(file.readText()).toMutableList()
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun persist() {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(lessons.toList()))
    }
}
