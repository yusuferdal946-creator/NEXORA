package dev.zeka.app

import android.content.Context
import dev.zeka.app.data.ConversationRepository
import dev.zeka.app.data.SettingsStore
import dev.zeka.app.arvon.ArvonLlmBridge
import dev.zeka.app.arvon.providers.FallbackManager
import dev.zeka.app.arvon.providers.GeminiProvider
import dev.zeka.app.arvon.providers.OfflineProvider
import dev.zeka.app.arvon.providers.OllamaProvider
import dev.zeka.app.arvon.providers.OpenAIProvider
import dev.zeka.app.arvon.security.SecureKeyStore
import dev.zeka.core.agents.AgentRegistry
import dev.zeka.core.agents.Orchestrator
import dev.zeka.core.automation.AutomationManager
import dev.zeka.core.chat.FolderManager
import dev.zeka.core.llm.LlmEngine
import dev.zeka.core.memory.FileMemoryStore
import dev.zeka.core.memory.LessonsStore
import dev.zeka.core.memory.MemoryService
import dev.zeka.core.projects.ProjectManager
import dev.zeka.core.security.BackupService
import dev.zeka.core.security.SecurityManager
import dev.zeka.core.tasks.Scheduler
import dev.zeka.core.tasks.TaskManager
import dev.zeka.core.workspace.CommandPolicy
import dev.zeka.core.workspace.ProcessCommandRunner
import dev.zeka.core.workspace.Workspace
import java.io.File

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val secureKeyStore = SecureKeyStore(appContext)
    val settingsStore = SettingsStore(appContext, secureKeyStore)
    private val initialSettings = settingsStore.load()
    val conversationRepository = ConversationRepository(File(appContext.filesDir, "conversations.json"))
    val folderManager = FolderManager(File(appContext.filesDir, "folders.json"))
    val memoryService = MemoryService(FileMemoryStore(File(appContext.filesDir, "memory.json")))
    val lessonsStore = LessonsStore(File(appContext.filesDir, "lessons.json"))
    val projectManager = ProjectManager(File(appContext.filesDir, "projects.json"))
    val scheduler = Scheduler(File(appContext.filesDir, "scheduler.json"))
    val automationManager = AutomationManager(File(appContext.filesDir, "automations.json"))
    val security = SecurityManager()
    val backupService = BackupService(security)
    val workspace = Workspace(File(appContext.filesDir, "workspace"))
    val commandRunner = ProcessCommandRunner(CommandPolicy(allowedWorkDirs = setOf(workspace.rootPath())))
    val taskManager = TaskManager()
    val agentRegistry = AgentRegistry()

    private val arvonOpenAI = OpenAIProvider(
        apiKeyProvider = { secureKeyStore.get(SecureKeyStore.OPENAI_KEY) },
        baseUrl = initialSettings.openAiBaseUrl.ifBlank { "https://api.openai.com/v1" },
        modelName = initialSettings.openAiModel.ifBlank { "gpt-4o-mini" }
    )
    private val arvonOllama = OllamaProvider(
        baseUrl = initialSettings.ollamaBaseUrl.ifBlank { OllamaProvider.DEFAULT_URL },
        modelName = initialSettings.ollamaModel.ifBlank { OllamaProvider.DEFAULT_MODEL }
    )
    private val arvonGemini = GeminiProvider(
        apiKeyProvider = { secureKeyStore.get(SecureKeyStore.GEMINI_KEY) },
        modelName = initialSettings.geminiModel.ifBlank { GeminiProvider.DEFAULT_MODEL }
    )
    private val arvonFallback = FallbackManager(
        primary = arvonOllama,
        secondary = arvonOpenAI,
        lastResort = OfflineProvider(),
        additionalProviders = listOf(arvonGemini)
    )
    private val arvonBridge = ArvonLlmBridge(arvonFallback)

    init {
        updateProviderSettings(initialSettings)
    }

    /** Ayarlar ekranındaki sağlayıcı değişikliklerini açık uygulamada da uygular. */
    fun updateProviderSettings(settings: dev.zeka.core.settings.AppSettings) {
        arvonOpenAI.baseUrl = settings.openAiBaseUrl.ifBlank { "https://api.openai.com/v1" }
        arvonOpenAI.modelName = settings.openAiModel.ifBlank { "gpt-4o-mini" }
        arvonOllama.baseUrl = settings.ollamaBaseUrl.ifBlank { OllamaProvider.DEFAULT_URL }
        arvonOllama.modelName = settings.ollamaModel.ifBlank { OllamaProvider.DEFAULT_MODEL }
        arvonGemini.modelName = settings.geminiModel.ifBlank { GeminiProvider.DEFAULT_MODEL }
        when (settings.selectedProvider) {
            "openai" -> {
                arvonFallback.primary = arvonOpenAI
                arvonFallback.secondary = arvonGemini
                arvonFallback.additionalProviders = listOf(arvonOllama)
            }
            "gemini" -> {
                arvonFallback.primary = arvonGemini
                arvonFallback.secondary = arvonOpenAI
                arvonFallback.additionalProviders = listOf(arvonOllama)
            }
            else -> {
                arvonFallback.primary = arvonOllama
                arvonFallback.secondary = arvonOpenAI
                arvonFallback.additionalProviders = listOf(arvonGemini)
            }
        }
    }

    val llmEngine = LlmEngine(
        ollamaAdapter = arvonBridge,
        openAIAdapter = arvonBridge,
        settings = initialSettings,
        agentRegistry = agentRegistry,
        taskManager = taskManager,
        security = security,
        memoryService = memoryService,
        projectManager = projectManager,
        automationManager = automationManager,
        workspace = workspace,
    )

    val orchestrator = Orchestrator(llmEngine, agentRegistry, workspace, commandRunner)
}
