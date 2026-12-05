package dev.zeka.app.data

import dev.zeka.core.chat.Conversation
import dev.zeka.core.util.Ids
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Sohbetleri dosyada JSON olarak kalıcılaştırır. */
class ConversationRepository(private val file: File) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val conversations: MutableList<Conversation> = load()

    @Synchronized
    fun all(): List<Conversation> = conversations.toList().sortedByDescending { it.updatedAt }

    @Synchronized
    fun get(id: String): Conversation? = conversations.find { it.id == id }

    @Synchronized
    fun create(title: String = "Yeni sohbet"): Conversation {
        val now = System.currentTimeMillis()
        val c = Conversation(Ids.new("conv_"), title, createdAt = now, updatedAt = now)
        conversations.add(c)
        persist()
        return c
    }

    @Synchronized
    fun delete(id: String) {
        conversations.removeAll { it.id == id }
        persist()
    }

    @Synchronized
    fun upsert(c: Conversation) {
        val idx = conversations.indexOfFirst { it.id == c.id }
        if (idx >= 0) conversations[idx] = c else conversations.add(c)
        persist()
    }

    private fun load(): MutableList<Conversation> {
        if (!file.exists()) return mutableListOf()
        return try {
            json.decodeFromString<List<Conversation>>(file.readText()).toMutableList()
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun persist() {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(conversations.toList()))
    }
}
