package dev.zeka.app

import android.content.Context
import dev.zeka.app.data.ConversationRepository
import dev.zeka.app.data.SettingsStore
import dev.zeka.core.agents.AgentRegistry
import dev.zeka.core.agents.Orchestrator
import dev.zeka.core.automation.AutomationManager
import dev.zeka.core.chat.FolderManager
import dev.zeka.core.llm.LlmEngine
import dev.zeka.core.llm.OllamaAdapter
import dev.zeka.core.llm.OpenAIAdapter
import dev.zeka.core.llm.ProviderConfig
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

    val llmEngine = LlmEngine(
        ollamaAdapter = OllamaAdapter(ProviderConfig()),
        openAIAdapter = OpenAIAdapter(ProviderConfig()),
        settings = settingsStore.load(),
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
