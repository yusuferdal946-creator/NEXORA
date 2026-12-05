package dev.zeka.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.zeka.app.data.ConversationRepository
import dev.zeka.app.data.SettingsStore
import dev.zeka.app.model.LocalModelManager
import dev.zeka.app.model.LocalModelProvider
import dev.zeka.core.agents.AgentRegistry
import dev.zeka.core.agents.Orchestrator
import dev.zeka.core.automation.AutomationManager
import dev.zeka.core.chat.ChatMessage
import dev.zeka.core.chat.FolderManager
import dev.zeka.core.data.TransferService
import dev.zeka.core.intent.ActionDispatcher
import dev.zeka.core.llm.LlmEngine
import dev.zeka.core.llm.LlmOptions
import dev.zeka.core.memory.FileMemoryStore
import dev.zeka.core.memory.LessonsStore
import dev.zeka.core.memory.MemoryService
import dev.zeka.core.projects.ProjectManager
import dev.zeka.core.security.BackupService
import dev.zeka.core.security.SecurityManager
import dev.zeka.core.settings.ThemeMode
import dev.zeka.core.tasks.Scheduler
import dev.zeka.core.tasks.TaskManager
import dev.zeka.core.workspace.CommandPolicy
import dev.zeka.core.workspace.ProcessCommandRunner
import dev.zeka.core.workspace.Workspace
import java.io.File

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val settingsStore = SettingsStore(appContext)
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

    /** Uygulama teması; Ayarlar ekranı değiştirir, MainActivity okur. */
    var themeMode: ThemeMode by mutableStateOf(settingsStore.load().theme)

    /** Cihaz üstü model (MediaPipe LLM Inference, CPU). */
    val localModel = LocalModelManager(appContext) { settingsStore.load() }

    // Ayarlar her çağrıda güncel okunur: sağlayıcı/anahtar değişiklikleri hemen etkili olur.
    val llmEngine = LlmEngine(
        settingsProvider = { settingsStore.load() },
        localProvider = LocalModelProvider(localModel),
        agentRegistry = agentRegistry,
        taskManager = taskManager,
        security = security,
        memoryService = memoryService,
        projectManager = projectManager,
        automationManager = automationManager,
        workspace = workspace,
    )

    /** Tek sohbet ekranındaki doğal dil komutlarını mevcut sistemlere bağlar. */
    val dispatcher = ActionDispatcher(
        tasks = taskManager,
        projects = projectManager,
        memory = memoryService,
        automations = automationManager,
        security = security,
        workspace = workspace,
        commandRunner = commandRunner,
        backup = backupService,
        settingsProvider = { settingsStore.load() },
        runInstruction = { text ->
            llmEngine.generate(listOf(ChatMessage(ChatMessage.Role.USER, text)), LlmOptions(maxTokens = 512))
        },
        exportData = { TransferService.export(memoryService.all(), conversationRepository.all()) },
        importData = { raw -> importBundle(raw) },
        model = localModel,
    )

    /** Dışa aktarım JSON'unu içe alır (mevcut veriyi silmez); eklenen öğe sayısı, geçersizse null. */
    fun importBundle(raw: String): Int? {
        val bundle = TransferService.import(raw) ?: return null
        val existing = memoryService.all().map { it.content }.toSet()
        var added = 0
        bundle.memories.filter { it.content !in existing }.forEach { m ->
            memoryService.add(m.content, m.category, m.source, m.importance, m.tags)
            added++
        }
        bundle.conversations.forEach { c ->
            if (c.id.isNotBlank()) {
                conversationRepository.upsert(c)
                added++
            }
        }
        return added
    }

    val orchestrator = Orchestrator(llmEngine, agentRegistry, workspace, commandRunner)
}
