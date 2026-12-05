package dev.zeka.core.memory

import dev.zeka.core.util.Ids
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class MemoryRecord(
    val id: String = Ids.new("mem_"),
    val content: String = "",
    val category: String = "general",
    val source: String? = null,
    val importance: Float = 0.5f,
    val tags: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
)

interface MemoryStore {
    fun all(): List<MemoryRecord>
    fun add(record: MemoryRecord)
    fun delete(id: String)
    fun clear()
}

class InMemoryMemoryStore : MemoryStore {
    private val records = mutableListOf<MemoryRecord>()
    override fun all(): List<MemoryRecord> = records.toList()
    override fun add(record: MemoryRecord) { records.add(record) }
    override fun delete(id: String) { records.removeAll { it.id == id } }
    override fun clear() { records.clear() }
}

class FileMemoryStore(private val file: File) : MemoryStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(MemoryRecord.serializer())
    private var records: List<MemoryRecord> = emptyList()
    init { load() }
    override fun all(): List<MemoryRecord> = records
    override fun add(record: MemoryRecord) { records = (records + record).distinctBy { it.id }; save() }
    override fun delete(id: String) { records = records.filterNot { it.id == id }; save() }
    override fun clear() { records = emptyList(); save() }
    private fun load() { records = runCatching { json.decodeFromString(serializer, file.readText()) }.getOrDefault(emptyList()) }
    private fun save() { file.writeText(json.encodeToString(serializer, records)) }
}

class MemoryService(private val store: MemoryStore) {
    fun add(content: String, category: String = "general", source: String? = null, importance: Float = 0.5f, tags: List<String> = emptyList()): MemoryRecord {
        val record = MemoryRecord(content = content, category = category, source = source, importance = importance, tags = tags)
        store.add(record)
        return record
    }
    fun get(id: String): MemoryRecord? = store.all().firstOrNull { it.id == id }
    fun update(id: String, content: String): MemoryRecord? {
        val updated = store.all().firstOrNull { it.id == id }?.copy(content = content) ?: return null
        store.delete(id)
        store.add(updated)
        return updated
    }
    fun merge(ids: List<String>): MemoryRecord? {
        val all = store.all()
        val found = ids.mapNotNull { id -> all.firstOrNull { it.id == id } }
        val first = found.firstOrNull() ?: return null
        val merged = first.copy(content = found.joinToString(" / ") { it.content })
        found.forEach { store.delete(it.id) }
        store.add(merged)
        return merged
    }
    fun detectContradictions(newContent: String): List<String> {
        val contradictions = mutableListOf<String>()
        store.all().forEach { memory ->
            val old = memory.content.lowercase()
            val now = newContent.lowercase()
            val positive = old.contains("sever") || old.contains("istem")
            val negative = now.contains("sevmez") || now.contains("istemez")
            if (positive && negative) contradictions.add("${memory.content} <-> ${newContent}")
        }
        return contradictions
    }
    fun search(query: String): List<MemoryRecord> {
        val q = query.lowercase()
        return store.all().filter { it.content.lowercase().contains(q) || it.category.lowercase().contains(q) || it.tags.any { t -> t.lowercase().contains(q) } }
    }
    /**
     * Sorguyla ilgili kayıtlar: sözcük örtüşmesi + önem puanı. Eşleşmeyen kayıt döndürülmez.
     * Türkçe ekler nedeniyle 4+ harfli sözcüklerde ilk 5 harf (kök) karşılaştırılır.
     */
    fun relevant(query: String, limit: Int = 5): List<MemoryRecord> {
        val qWords = words(query)
        if (qWords.isEmpty()) return emptyList()
        return store.all().mapNotNull { r ->
            val rWords = words(r.content + " " + r.tags.joinToString(" "))
            val hits = qWords.count { q -> rWords.any { w -> stemMatch(q, w) } }
            if (hits == 0) null else r to (hits + r.importance)
        }.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    private fun words(text: String): List<String> =
        text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 3 }

    private fun stemMatch(a: String, b: String): Boolean {
        if (a == b) return true
        if (a.length < 4 || b.length < 4) return false
        val n = minOf(5, a.length, b.length)
        return a.take(n) == b.take(n)
    }

    /** Unut isteği için silinecek adayları (silmeden) döndürür. */
    fun findToForget(query: String): List<MemoryRecord> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return store.all().filter { it.content.lowercase().contains(q) }.ifEmpty { relevant(query, 3) }
    }

    /** Sorguyla eşleşen kayıtları siler; silinenleri döndürür. */
    fun forget(query: String): List<MemoryRecord> =
        findToForget(query).also { hits -> hits.forEach { store.delete(it.id) } }

    fun clearAll() = store.clear()
    fun all(): List<MemoryRecord> = store.all()
    fun delete(id: String) = store.delete(id)
}
