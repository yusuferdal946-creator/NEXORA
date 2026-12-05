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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LlmEngineTest {

    /** Test amaçlı sahte yerel sağlayıcı (üretim kodunda hazır cevap yoktur). */
    private class FakeLocal : LlmProvider {
        override val id = "fake"
        override val displayName = "Fake"
        override val isLocal = true
        var calls = 0
        var last: List<ChatMessage> = emptyList()
        override suspend fun generate(messages: List<ChatMessage>, options: LlmOptions): String {
            calls++
            last = messages
            return "ok"
        }
    }

    private val memory = MemoryService(InMemoryMemoryStore())

    private fun engine(settings: AppSettings, local: LlmProvider?): LlmEngine {
        val dir = Files.createTempDirectory("nexora_llm").toFile()
        return LlmEngine(
            settingsProvider = { settings },
            localProvider = local,
            agentRegistry = AgentRegistry(),
            taskManager = TaskManager(),
            security = SecurityManager(),
            memoryService = memory,
            projectManager = ProjectManager(File(dir, "p.json")),
            automationManager = AutomationManager(File(dir, "a.json")),
            workspace = Workspace(File(dir, "ws")),
        )
    }

    private fun user(t: String) = listOf(ChatMessage(ChatMessage.Role.USER, t))

    private fun failureMessage(e: LlmEngine, messages: List<ChatMessage>): String = runBlocking {
        try {
            e.generate(messages, LlmOptions())
            fail("Hata bekleniyordu")
            ""
        } catch (ex: LlmUserException) {
            ex.message ?: ""
        }
    }

    @Test
    fun localProviderGetsSystemPromptAndHistory() = runBlocking {
        val fake = FakeLocal()
        val out = engine(AppSettings(), fake).generate(user("merhaba"), LlmOptions())
        assertEquals("ok", out)
        assertEquals(ChatMessage.Role.SYSTEM, fake.last.first().role)
        assertTrue(fake.last.first().content.contains("Türkçe"))
        assertEquals("merhaba", fake.last.last().content)
    }

    @Test
    fun memoryIsUsedLocallyWhenEnabled() = runBlocking {
        memory.add("Kullanıcının adı Ahmet")
        val fake = FakeLocal()
        engine(AppSettings(), fake).generate(user("Benim adım Ahmet mi"), LlmOptions())
        assertTrue(fake.last.first().content.contains("Kullanıcının adı Ahmet"))
    }

    @Test
    fun memoryNotUsedWhenDisabled() = runBlocking {
        memory.add("Kullanıcının adı Ahmet")
        val fake = FakeLocal()
        engine(AppSettings(memoryEnabled = false), fake).generate(user("Benim adım Ahmet mi"), LlmOptions())
        assertFalse(fake.last.first().content.contains("Ahmet"))
    }

    @Test
    fun memoryNotSentToRemoteWithoutConsent() {
        memory.add("Kullanıcının adı Ahmet")
        val e = engine(AppSettings(), null)
        assertFalse(e.buildSystemPrompt(AppSettings(), "openai", "Ahmet kim").contains("Ahmet"))
        assertTrue(
            e.buildSystemPrompt(AppSettings(shareMemoryWithRemote = true), "openai", "Ahmet kim").contains("Ahmet"),
        )
    }

    @Test
    fun missingLocalModelGivesClearError() {
        val msg = failureMessage(engine(AppSettings(), null), user("merhaba"))
        assertTrue(msg.contains("Yerel model"))
    }

    @Test
    fun ollamaLoopbackIsExplained() {
        val s = AppSettings(selectedProvider = "ollama", ollamaBaseUrl = "http://localhost:11434", ollamaModel = "x")
        assertTrue(failureMessage(engine(s, null), user("a")).contains("telefonun kendisidir"))
        val blank = AppSettings(selectedProvider = "ollama")
        assertTrue(failureMessage(engine(blank, null), user("a")).contains("adresi"))
    }

    @Test
    fun openAiNeedsKeyAndNeverSendsItOverHttp() {
        val fake = FakeLocal()
        val noKey = AppSettings(selectedProvider = "openai")
        assertTrue(failureMessage(engine(noKey, fake), user("a")).contains("API anahtarı"))
        assertEquals(0, fake.calls)

        val key = "sk-test-123456"
        val http = AppSettings(selectedProvider = "openai", openAiBaseUrl = "http://example.com/v1", openAiApiKey = key)
        val msg = failureMessage(engine(http, fake), user("a"))
        assertTrue(msg.contains("HTTPS"))
        assertFalse(msg.contains(key))
    }

    @Test
    fun classifyIntentUsesRouter() {
        val e = engine(AppSettings(), null)
        assertEquals("task", e.classifyIntent("görev ekle: x"))
        assertEquals("chat", e.classifyIntent("nasılsın"))
    }

    @Test
    fun endpointResolution() {
        assertEquals("https://api.openai.com/v1/chat/completions", OpenAIAdapter.resolveEndpoint(""))
        assertEquals("https://x.io/v1/chat/completions", OpenAIAdapter.resolveEndpoint("https://x.io/v1"))
        assertEquals("https://x.io/v1/chat/completions", OpenAIAdapter.resolveEndpoint("https://x.io"))
    }
}
