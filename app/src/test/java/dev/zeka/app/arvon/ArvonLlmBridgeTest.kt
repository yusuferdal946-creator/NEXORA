package dev.zeka.app.arvon

import dev.zeka.app.arvon.providers.FallbackManager
import dev.zeka.app.arvon.providers.Message
import dev.zeka.app.arvon.providers.ProviderInterface
import dev.zeka.app.arvon.providers.ProviderOptions
import dev.zeka.app.arvon.providers.ProviderType
import dev.zeka.app.arvon.providers.Response
import dev.zeka.core.chat.ChatMessage
import dev.zeka.core.llm.LlmOptions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArvonLlmBridgeTest {
    private class CaptureProvider : ProviderInterface {
        override val modelName = "capture"
        override val providerType = ProviderType.OLLAMA
        var received: List<Message> = emptyList()
        override fun isAvailable() = true
        override suspend fun generate(messages: List<Message>, options: ProviderOptions): Response {
            received = messages
            return Response("test response", modelName, providerType, null)
        }
    }

    @Test fun bridgeAddsSingleNexoraSystemPromptAndMapsChatHistory() = runBlocking {
        val provider = CaptureProvider()
        val bridge = ArvonLlmBridge(FallbackManager(provider, provider, provider))
        val result = bridge.generate(
            listOf(
                ChatMessage(ChatMessage.Role.USER, "önceki mesaj"),
                ChatMessage(ChatMessage.Role.ASSISTANT, "önceki yanıt"),
                ChatMessage(ChatMessage.Role.USER, "son istek")
            ),
            LlmOptions()
        )
        assertEquals("test response", result)
        assertEquals("system", provider.received.first().role)
        assertTrue(provider.received.first().content.contains("Sen NEXORA'sın"))
        assertEquals(listOf("user", "assistant", "user"), provider.received.drop(1).map { it.role })
    }
}
