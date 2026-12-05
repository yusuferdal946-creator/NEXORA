package dev.zeka.core.automation

import dev.zeka.core.util.Ids
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Otomasyon tetikleyici türü. */
enum class TriggerType { SCHEDULED, ON_APP_OPEN, ON_MESSAGE }

/** Kullanıcı tarafından yönetilen otomasyon. */
@Serializable
data class Automation(
    val id: String,
    val name: String,
    val trigger: TriggerType,
    val action: String,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Otomasyon yöneticisi. Kullanıcı kendi otomasyonlarını tanımlar; sistem
 * yalnızca kullanıcının açıkça tanımladığı otomasyonları çalıştırır.
 */
class AutomationManager(private val file: File) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private var automations: MutableList<Automation> = load()

    @Synchronized
    fun all(): List<Automation> = automations.toList()

    @Synchronized
    fun create(name: String, trigger: TriggerType, action: String): Automation {
        val a = Automation(Ids.new("auto_"), name, trigger, action)
        automations.add(a)
        persist()
        return a
    }

    @Synchronized
    fun setEnabled(id: String, enabled: Boolean) {
        automations = automations.map {
            if (it.id == id) it.copy(enabled = enabled) else it
        }.toMutableList()
        persist()
    }

    @Synchronized
    fun delete(id: String) {
        automations.removeAll { it.id == id }
        persist()
    }

    /** Belirli bir tetikleyiciyle eşleşen etkin otomasyonları döndürür. */
    fun matching(trigger: TriggerType): List<Automation> =
        automations.filter { it.enabled && it.trigger == trigger }

    private fun load(): MutableList<Automation> {
        if (!file.exists()) return mutableListOf()
        return try {
            json.decodeFromString<List<Automation>>(file.readText()).toMutableList()
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun persist() {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(automations.toList()))
    }
}
