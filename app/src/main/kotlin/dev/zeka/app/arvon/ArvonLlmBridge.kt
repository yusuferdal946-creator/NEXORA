package dev.zeka.app.arvon

import dev.zeka.app.arvon.providers.FallbackManager
import dev.zeka.app.arvon.providers.Message
import dev.zeka.app.arvon.providers.ProviderOptions
import dev.zeka.core.chat.ChatMessage
import dev.zeka.core.llm.LlmOptions
import dev.zeka.core.llm.LlmProvider

/** ARVON sağlayıcı/fallback zincirini NEXORA'nın mevcut LlmProvider arayüzüne bağlar. */
class ArvonLlmBridge(
    private val fallbackManager: FallbackManager,
    private val allowExternalConversationContext: () -> Boolean = { false }
) : LlmProvider {
    override val id: String = "nexora-fallback"
    override val displayName: String = "NEXORA sağlayıcı zinciri"
    override val isLocal: Boolean = false

    override suspend fun generate(messages: List<ChatMessage>, options: LlmOptions): String {
        val withSystem = if (messages.any { it.role == ChatMessage.Role.SYSTEM }) messages
        else listOf(ChatMessage(ChatMessage.Role.SYSTEM, NexoraPersona.SYSTEM_PROMPT)) + messages
        val mapped = withSystem.map { message ->
            Message(
                role = when (message.role) {
                    ChatMessage.Role.SYSTEM -> "system"
                    ChatMessage.Role.USER -> "user"
                    ChatMessage.Role.ASSISTANT -> "assistant"
                },
                content = message.content
            )
        }
        return fallbackManager.generateResponse(
            messages = mapped,
            options = ProviderOptions(
                temperature = options.temperature.toDouble(),
                maxTokens = options.maxTokens
            ),
            allowExternalConversationContext = allowExternalConversationContext()
        ).text
    }
}
