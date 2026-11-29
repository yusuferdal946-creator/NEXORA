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
import dev.zeka.core.llm.LocalBrain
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
            when {
                settings.localBrainEnabled && settings.localBrainModel.isNotBlank() -> LocalBrain.generate(messages, options)
                settings.openAiApiKey.isNotBlank() -> openAIAdapter.generate(messages, options)
                else -> ollamaAdapter.generate(messages, options)
            }
        }.let { response ->
            if (response.isBlank()) fallbackResponse(messages, options) else response
        }
    }

    fun classifyIntent(text: String): String = when {
        text.contains("görev", ignoreCase = true) || text.contains("task", ignoreCase = true) -> "task"
        text.contains("proje", ignoreCase = true) || text.contains("project", ignoreCase = true) -> "project"
        text.contains("hafıza", ignoreCase = true) || text.contains("hatırla", ignoreCase = true) -> "memory"
        text.contains("güvenlik", ignoreCase = true) || text.contains("security", ignoreCase = true) -> "security"
        text.contains("yedek", ignoreCase = true) || text.contains("backup", ignoreCase = true) -> "backup"
        text.contains("otomatik", ignoreCase = true) || text.contains("automation", ignoreCase = true) -> "automation"
        text.contains("cihaz", ignoreCase = true) || text.contains("device", ignoreCase = true) -> "device"
        text.contains("test", ignoreCase = true) -> "test"
        text.contains("kod", ignoreCase = true) || text.contains("code", ignoreCase = true) -> "code"
        else -> "chat"
    }

    private fun fallbackResponse(messages: List<ChatMessage>, options: LlmOptions): String {
        return "Üzgünüm, şu an bağlantı kuramadım. Lütfen tekrar dene."
    }
}
