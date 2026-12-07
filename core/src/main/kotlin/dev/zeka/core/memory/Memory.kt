package dev.zeka.core.memory

import dev.zeka.core.util.Ids
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale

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
    override fun add(record: MemoryRecord) {
        records = (records + record).distinctBy { it.id }
        save()
    }
    override fun delete(id: String) {
        records = records.filterNot { it.id == id }
        save()
    }
    override fun clear() {
        records = emptyList()
        save()
    }
    private fun load() {
        records = runCatching {
            json.decodeFromString(serializer, file.readText())
        }.getOrDefault(emptyList())
    }
    private fun save() {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(serializer, records))
    }
}

class MemoryService(private val store: MemoryStore) {
    fun add(
        content: String,
        category: String = "general",
        source: String? = null,
        importance: Float = 0.5f,
        tags: List<String> = emptyList(),
    ): MemoryRecord {
        val record = MemoryRecord(
            content = content,
            category = category,
            source = source,
            importance = importance,
            tags = tags,
        )
        store.add(record)
        return record
    }

    fun get(id: String): MemoryRecord? =
        store.all().firstOrNull { it.id == id }

    fun update(id: String, content: String): MemoryRecord? {
        val updated = get(id)?.copy(content = content) ?: return null
        store.delete(id)
        store.add(updated)
        return updated
    }

    fun merge(ids: List<String>): MemoryRecord? {
        val found = ids.distinct().mapNotNull(::get)
        if (found.isEmpty()) return null

        val merged = found.first().copy(
            content = found.joinToString(" / ") { it.content },
        )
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
            if (positive && negative) {
                contradictions.add("${memory.content} <-> $newContent")
            }
        }
        return contradictions
    }

    fun search(query: String): List<MemoryRecord> {
        val q = query.lowercase()
        return store.all().filter {
            it.content.lowercase().contains(q) ||
                it.category.lowercase().contains(q) ||
                it.tags.any { tag -> tag.lowercase().contains(q) }
        }
    }

    private fun stem(word: String): String {
        val suffixes = listOf(
            "lerinizden", "larınızdan", "lerimizden", "larımızdan",
            "lerinden", "larından", "leriniz", "larınız",
            "lerimiz", "larımız", "lerden", "lardan",
            "siniz", "sınız", "sunuz", "sünüz",
            "leri", "ları", "den", "dan", "nin", "nın",
            "nun", "nün", "yla", "yle", "yi", "yı", "yu", "yü",
            "ler", "lar", "im", "ım", "um", "üm",
            "sin", "sın", "sun", "sün", "dir", "dır",
            "dur", "dür", "tir", "tır", "tur", "tür",
            "in", "ın", "un", "ün", "i", "ı", "u", "ü",
        )
        val suffix = suffixes.firstOrNull {
            word.length - it.length >= 3 && word.endsWith(it)
        }
        return if (suffix == null) word else word.removeSuffix(suffix)
    }

    private fun tokens(text: String): Set<String> {
        val locale = Locale.forLanguageTag("tr-TR")
        return Regex("[\\p{L}\\p{N}]+")
            .findAll(text.lowercase(locale))
            .map { stem(it.value) }
            .filter { it.length > 1 }
            .toSet()
    }

    fun relevant(query: String): List<MemoryRecord> {
        val queryTokens = tokens(query)
        if (queryTokens.isEmpty()) return emptyList()

        return store.all()
            .map { record ->
                val recordTokens = tokens(
                    "${record.content} ${record.category} ${record.tags.joinToString(" ")}",
                )
                record to queryTokens.intersect(recordTokens).size
            }
            .filter { it.second > 0 }
            .sortedWith(
                compareByDescending<Pair<MemoryRecord, Int>> { it.second }
                    .thenByDescending { it.first.importance }
                    .thenByDescending { it.first.createdAt },
            )
            .map { it.first }
    }

    fun forget(query: String): List<MemoryRecord> {
        val matches = relevant(query)
        matches.forEach { store.delete(it.id) }
        return matches
    }

    fun findToForget(query: String): List<MemoryRecord> = relevant(query)

    fun all(): List<MemoryRecord> = store.all()
    fun delete(id: String) = store.delete(id)
    fun clearAll() = store.clear()
}
