package dev.zeka.core.chat

import dev.zeka.core.util.Ids
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Sohbet klasörü. */
@Serializable
data class Folder(
    val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Klasör yöneticisi: oluşturma, yeniden adlandırma ve silme. */
class FolderManager(private val file: File) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private var folders: MutableList<Folder> = load()

    @Synchronized
    fun all(): List<Folder> = folders.toList()

    @Synchronized
    fun create(name: String): Folder {
        val f = Folder(Ids.new("folder_"), name)
        folders.add(f)
        persist()
        return f
    }

    @Synchronized
    fun rename(id: String, newName: String) {
        folders = folders.map {
            if (it.id == id) it.copy(name = newName) else it
        }.toMutableList()
        persist()
    }

    @Synchronized
    fun delete(id: String) {
        folders.removeAll { it.id == id }
        persist()
    }

    private fun load(): MutableList<Folder> {
        if (!file.exists()) return mutableListOf()
        return try {
            json.decodeFromString<List<Folder>>(file.readText()).toMutableList()
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun persist() {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(folders.toList()))
    }
}
