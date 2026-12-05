package dev.zeka.core.llm

import dev.zeka.core.agents.AgentRegistry
import dev.zeka.core.automation.AutomationManager
import dev.zeka.core.chat.ChatMessage
import dev.zeka.core.memory.MemoryService
import dev.zeka.core.projects.ProjectManager
import dev.zeka.core.security.SecurityManager
import dev.zeka.core.settings.AppSettings
import dev.zeka.core.settings.ResponseStyle
import dev.zeka.core.tasks.TaskManager
import dev.zeka.core.workspace.Workspace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Birleşik LLM motoru. Üç sağlayıcı birbirinden AÇIKÇA ayrıdır:
 *  - "local":  cihaz üstü model ([localProvider], internet gerekmez)
 *  - "openai": OpenAI uyumlu bulut/ağ API'si (yalnızca openAi* ayarları)
 *  - "ollama": ağdaki Ollama sunucusu (yalnızca ollama* ayarları)
 * Her çağrıda GÜNCEL ayarlar okunur ([settingsProvider]). Hazır/uydurma yanıt ÜRETMEZ;
 * hata durumunda anlaşılır bir [LlmUserException] fırlatır.
 */
class LlmEngine(
    private val settingsProvider: () -> AppSettings,
    private val localProvider: LlmProvider?,
    private val agentRegistry: AgentRegistry,
    private val taskManager: TaskManager,
    private val security: SecurityManager,
    private val memoryService: MemoryService,
    private val projectManager: ProjectManager,
    private val automationManager: AutomationManager,
    private val workspace: Workspace,
) : LlmProvider {
    override val id: String = "primary"
    override val displayName: String = "NEXORA"
    override val isLocal: Boolean = false

    /** Seçili sağlayıcının kimliği ("local" | "openai" | "ollama"). */
    fun activeProviderId(): String = normalizeProvider(settingsProvider().selectedProvider)

    override suspend fun generate(messages: List<ChatMessage>, options: LlmOptions): String =
        generate(messages, options, extraSystemHint = null)

    suspend fun generate(messages: List<ChatMessage>, options: LlmOptions, extraSystemHint: String?): String {
        val settings = settingsProvider()
        val provider = normalizeProvider(settings.selectedProvider)
        val prepared = withSystemPrompt(messages, settings, provider, extraSystemHint)
        val secret = if (provider == "openai") settings.openAiApiKey else ""
        val response = try {
            withContext(Dispatchers.IO) {
                when (provider) {
                    "openai" -> OpenAIAdapter(
                        ProviderConfig(settings.openAiBaseUrl, settings.openAiApiKey, settings.openAiModel),
                    ).generate(prepared, options)

                    "ollama" -> OllamaAdapter(
                        ProviderConfig(settings.ollamaBaseUrl, "", settings.ollamaModel),
                    ).generate(prepared, options)

                    else -> (localProvider
                        ?: throw LocalModelException("Yerel model bileşeni bu sürümde kullanılamıyor."))
                        .generate(prepared, options)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (e is OutOfMemoryError) {
                throw LocalModelException("Bellek yetersiz: model çalıştırılamadı. Diğer uygulamaları kapatıp tekrar dene.", e)
            }
            throw LlmErrors.describe(provider, e, secret)
        }
        if (response.isBlank()) {
            throw LlmUserException("Model boş yanıt döndürdü. Tekrar dene.")
        }
        return response
    }

    /** Ayarlardaki tarz/modlar + (izin varsa) ilgili hafıza kayıtları. */
    internal fun buildSystemPrompt(
        settings: AppSettings,
        provider: String,
        lastUserText: String?,
        extraHint: String? = null,
    ): String {
        val parts = mutableListOf<String>()
        parts += "Türkçe konuş."
        parts += when (settings.responseStyle) {
            ResponseStyle.PRECISE -> "Kısa, net ve kesin yanıtlar ver."
            ResponseStyle.CREATIVE -> "Yaratıcı ve zengin anlatımlı yanıtlar ver."
            ResponseStyle.BALANCED -> "Dengeli uzunlukta, anlaşılır yanıtlar ver."
        }
        if (settings.technicalMode) parts += "Teknik ayrıntıları açıkla."
        if (settings.tutorialMode) parts += "Adım adım, öğretici bir dille anlat."
        if (settings.creativeMode) parts += "Alışılmadık fikirler ve alternatifler öner."
        if (settings.criticalMode) parts += "Varsayımları ve olası hataları eleştirel biçimde değerlendir."
        if (extraHint != null) parts += extraHint

        val memoryAllowed = settings.memoryEnabled && (provider == "local" || settings.shareMemoryWithRemote)
        if (memoryAllowed && !lastUserText.isNullOrBlank()) {
            val records = memoryService.relevant(lastUserText, 5)
            if (records.isNotEmpty()) {
                parts += "Kullanıcının kaydettiği ilgili bilgiler (gerekirse kullan, uydurma):\n" +
                    records.joinToString("\n") { "- ${it.content}" }
            }
        }
        return parts.joinToString(" ")
    }

    private fun withSystemPrompt(
        messages: List<ChatMessage>,
        settings: AppSettings,
        provider: String,
        extraHint: String?,
    ): List<ChatMessage> {
        val lastUser = messages.lastOrNull { it.role == ChatMessage.Role.USER }?.content
        val system = buildSystemPrompt(settings, provider, lastUser, extraHint)
        val rest = messages.filter { it.role != ChatMessage.Role.SYSTEM }
        val existing = messages.filter { it.role == ChatMessage.Role.SYSTEM }.joinToString(" ") { it.content }
        val merged = if (existing.isBlank()) system else "$existing $system"
        return listOf(ChatMessage(ChatMessage.Role.SYSTEM, merged)) + rest
    }

    /** Eski API uyumluluğu: kaba sınıflandırma, artık [dev.zeka.core.intent.IntentRouter] kullanır. */
    fun classifyIntent(text: String): String =
        dev.zeka.core.intent.IntentRouter.parse(text).label

    private fun normalizeProvider(raw: String): String = when (raw) {
        "openai", "ollama" -> raw
        else -> "local"
    }
}
