package dev.zeka.core.data

import dev.zeka.core.chat.Conversation
import dev.zeka.core.memory.MemoryRecord
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Dışa/içe aktarma için birleşik veri paketi. */
@Serializable
data class ExportBundle(
    val exportedAt: Long = System.currentTimeMillis(),
    val appVersion: String = "0.1.0",
    val memories: List<MemoryRecord> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
)

/**
 * Veri aktarım servisi. Kullanıcı verilerini tek bir JSON dizesi olarak
 * dışa aktarır ve geri yükler. Kullanıcı onayı olmadan hiçbir yere
 * göndermez; yalnızca kullanıcının seçtiği dosyaya yazar.
 */
object TransferService {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun export(memories: List<MemoryRecord>, conversations: List<Conversation>): String {
        val bundle = ExportBundle(memories = memories, conversations = conversations)
        return json.encodeToString(bundle)
    }

    fun import(raw: String): ExportBundle? {
        return try {
            json.decodeFromString<ExportBundle>(raw)
        } catch (e: Exception) {
            null
        }
    }
}
