package dev.zeka.core.llm

import dev.zeka.core.chat.ChatMessage
import dev.zeka.core.llm.ProviderConfig

object LocalBrain : LlmProvider {
    override val id: String = "local"
    override val displayName: String = "Yerel Beyin"
    override val isLocal: Boolean = true

    override suspend fun generate(messages: List<ChatMessage>, options: LlmOptions): String {
        return try {
            OllamaAdapter(ProviderConfig()).generate(messages, options)
        } catch (e: Exception) {
            val last = messages.lastOrNull { it.role == ChatMessage.Role.USER }
            val q = last?.content?.trim() ?: "Merhaba"
            when {
                q.contains("hatırla", ignoreCase = true) || q.contains("hatırl", ignoreCase = true) ->
                    "Hafıza: $q hakkında kayıt"
                else -> "Yerel cevap: $q"
            }
        }
    }
}
