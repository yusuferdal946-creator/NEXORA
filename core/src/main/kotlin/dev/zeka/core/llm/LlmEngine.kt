package dev.zeka.core.llm

import dev.zeka.core.chat.ChatMessage
import dev.zeka.core.settings.AppSettings
import dev.zeka.core.agents.AgentRegistry
import dev.zeka.core.tasks.TaskManager
import dev.zeka.core.security.SecurityManager
import dev.zeka.core.memory.MemoryService
import dev.zeka.core.projects.ProjectManager
import dev.zeka.core.automation.AutomationManager
import dev.zeka.core.workspace.Workspace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LlmEngine(
    private val ollamaAdapter: LlmProvider,
    private val openAIAdapter: LlmProvider,
    private val settings: AppSettings,
    private val agentRegistry: AgentRegistry,
    private val taskManager: TaskManager,
    private val security: SecurityManager,
    private val memoryService: MemoryService,
    private val projectManager: ProjectManager,
    private val automationManager: AutomationManager,
    private val workspace: Workspace,
) : LlmProvider {
    override val id: String = "primary"
    override val displayName: String = "NEXORA Primary"
    override val isLocal: Boolean = false

    override suspend fun generate(messages: List<ChatMessage>, options: LlmOptions): String {
        return withContext(Dispatchers.IO) {
            // Her iki giriş de ARVON köprüsüne bağlanır. Köprü OpenAI -> Ollama ->
            // çevrimdışı komut motoru sırasıyla dener ve hataları raporlar.
            val provider = if (settings.openAiApiKey.isNotBlank()) openAIAdapter else ollamaAdapter
            provider.generate(messages, options)
        }.let { response ->
            if (response.isBlank()) fallbackResponse(messages, options) else response
        }
    }

    /** Sohbet isteğinin amacını arka plan yönlendirmesi için sınıflandırır. */
    fun classifyIntent(text: String): String {
        val value = text.lowercase(java.util.Locale("tr", "TR"))
        return when {
            listOf("güvenlik", "zafiyet", "açık analizi", "cve", "owasp").any { value.contains(it) } -> "security"
            listOf("araştır", "kaynak bul", "kaynakları karşılaştır", "güncel bilgi").any { value.contains(it) } -> "research"
            listOf("satın al", "fiyat karşılaştır", "ürün karşılaştır", "hangi telefonu", "hangi laptop").any { value.contains(it) } -> "shopping"
            listOf("öğrenmek", "öğret", "açıkla", "nasıl çalışır", "ders").any { value.contains(it) } -> "learning"
            listOf("plan yap", "program hazırla", "takvim", "adım adım plan").any { value.contains(it) } -> "planning"
            listOf("fikir üret", "tasarla", "yaratıcı", "senaryo oluştur").any { value.contains(it) } -> "production"
            listOf("görev", "task").any { value.contains(it) } -> "task"
            listOf("proje", "project").any { value.contains(it) } -> "project"
            listOf("hafıza", "hatırla", "kaydet", "unut").any { value.contains(it) } -> "memory"
            listOf("yedek", "backup").any { value.contains(it) } -> "backup"
            listOf("otomatik", "otomasyon", "automation").any { value.contains(it) } -> "automation"
            listOf("cihaz", "telefon ayarı", "device").any { value.contains(it) } -> "device"
            listOf("test", "birim test").any { value.contains(it) } -> "test"
            listOf("kod", "code", "programlama", "derleme").any { value.contains(it) } -> "programming"
            else -> "chat"
        }
    }

    private fun fallbackResponse(messages: List<ChatMessage>, options: LlmOptions): String {
        return "Üzgünüm, şu an bağlantı kuramadım. Lütfen tekrar dene."
    }
}
