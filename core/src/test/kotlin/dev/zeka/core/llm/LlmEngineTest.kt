package dev.zeka.core.llm

import dev.zeka.core.agents.AgentRegistry
import dev.zeka.core.automation.AutomationManager
import dev.zeka.core.chat.ChatMessage
import dev.zeka.core.memory.InMemoryMemoryStore
import dev.zeka.core.memory.MemoryService
import dev.zeka.core.projects.ProjectManager
import dev.zeka.core.security.SecurityManager
import dev.zeka.core.settings.AppSettings
import dev.zeka.core.tasks.TaskManager
import dev.zeka.core.workspace.Workspace
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LlmEngineTest {

    private class FakeProvider(
        override val id: String,
        override val isLocal: Boolean,
        private val answer: String,
    ) : LlmProvider {
        override val displayName: String = id
        var calls: Int = 0

        override suspend fun generate(
            messages: List<ChatMessage>,
            options: LlmOptions,
        ): String {
            calls++
            return answer
        }
    }

    private fun createEngine(
        settings: AppSettings,
        ollama: LlmProvider,
        openAI: LlmProvider,
    ): LlmEngine {
        val dir = Files.createTempDirectory("nexora_llm_test").toFile()
        return LlmEngine(
            ollamaAdapter = ollama,
            openAIAdapter = openAI,
            settings = settings,
            agentRegistry = AgentRegistry(),
            taskManager = TaskManager(),
            security = SecurityManager(),
            memoryService = MemoryService(InMemoryMemoryStore()),
            projectManager = ProjectManager(File(dir, "projects.json")),
            automationManager = AutomationManager(File(dir, "automations.json")),
            workspace = Workspace(File(dir, "workspace")),
        )
    }

    private fun userMessage() = listOf(
        ChatMessage(ChatMessage.Role.USER, "Merhaba"),
    )

    @Test
    fun usesOllamaWhenApiKeyIsMissing() = runBlocking {
        val ollama = FakeProvider("ollama", true, "ollama response")
        val openAI = FakeProvider("openai", false, "openai response")
        val engine = createEngine(AppSettings(), ollama, openAI)

        assertEquals("ollama response", engine.generate(userMessage(), LlmOptions()))
        assertEquals(1, ollama.calls)
        assertEquals(0, openAI.calls)
    }

    @Test
    fun usesOpenAIWhenApiKeyExists() = runBlocking {
        val ollama = FakeProvider("ollama", true, "ollama response")
        val openAI = FakeProvider("openai", false, "openai response")
        val settings = AppSettings(openAiApiKey = "test-key")
        val engine = createEngine(settings, ollama, openAI)

        assertEquals("openai response", engine.generate(userMessage(), LlmOptions()))
        assertEquals(0, ollama.calls)
        assertEquals(1, openAI.calls)
    }

    @Test
    fun classifyIntentRoutesTasksAndChat() {
        val engine = createEngine(
            AppSettings(),
            FakeProvider("ollama", true, "ok"),
            FakeProvider("openai", false, "ok"),
        )

        assertEquals("task", engine.classifyIntent("görev ekle: x"))
        assertEquals("chat", engine.classifyIntent("nasılsın"))
    }

    @Test
    fun endpointResolution() {
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            OpenAIAdapter.resolveEndpoint(""),
        )
        assertEquals(
            "https://x.io/v1/chat/completions",
            OpenAIAdapter.resolveEndpoint("https://x.io/v1"),
        )
        assertEquals(
            "https://x.io/v1/chat/completions",
            OpenAIAdapter.resolveEndpoint("https://x.io"),
        )
    }
}
