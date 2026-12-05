package dev.zeka.core.projects

import dev.zeka.core.util.Ids
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Proje durumu. */
enum class ProjectStatus { IDEA, ACTIVE, PAUSED, COMPLETED, ARCHIVED }

/** Uzun süreli takip edilen proje. */
@Serializable
data class Project(
    val id: String,
    val name: String,
    val description: String = "",
    val status: ProjectStatus = ProjectStatus.IDEA,
    val progress: Float = 0f,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val notes: List<String> = emptyList(),
)

/**
 * Proje yöneticisi: projeleri oluşturur, durumunu günceller ve "kaldığı
 * yerden devam etme" için son durumu saklar.
 */
class ProjectManager(private val file: File) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private var projects: MutableList<Project> = load()

    @Synchronized
    fun all(): List<Project> = projects.toList().sortedByDescending { it.updatedAt }

    @Synchronized
    fun get(id: String): Project? = projects.find { it.id == id }

    @Synchronized
    fun create(name: String, description: String = ""): Project {
        val p = Project(Ids.new("proj_"), name, description)
        projects.add(p)
        persist()
        return p
    }

    @Synchronized
    fun update(id: String, name: String? = null, description: String? = null, status: ProjectStatus? = null, progress: Float? = null) {
        projects = projects.map {
            if (it.id == id) it.copy(
                name = name ?: it.name,
                description = description ?: it.description,
                status = status ?: it.status,
                progress = progress?.coerceIn(0f, 1f) ?: it.progress,
                updatedAt = System.currentTimeMillis(),
            ) else it
        }.toMutableList()
        persist()
    }

    @Synchronized
    fun addNote(id: String, note: String) {
        projects = projects.map {
            if (it.id == id) it.copy(
                notes = it.notes + note,
                updatedAt = System.currentTimeMillis(),
            ) else it
        }.toMutableList()
        persist()
    }

    @Synchronized
    fun delete(id: String) {
        projects.removeAll { it.id == id }
        persist()
    }

    /** Aktif projeler için kısa bir durum raporu üretir. */
    fun statusReport(): String {
        val active = projects.filter { it.status == ProjectStatus.ACTIVE }
        if (active.isEmpty()) return "Şu an aktif proje yok."
        val sb = StringBuilder("Aktif projeler:\n")
        active.forEach { p ->
            sb.append("• ").append(p.name).append(" (%").append((p.progress * 100).toInt()).append(")\n")
        }
        return sb.toString()
    }

    private fun load(): MutableList<Project> {
        if (!file.exists()) return mutableListOf()
        return try {
            json.decodeFromString<List<Project>>(file.readText()).toMutableList()
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun persist() {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(projects.toList()))
    }
}
