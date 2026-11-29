package dev.zeka.core.llm

import dev.zeka.core.chat.ChatMessage

/** Üretim seçenekleri. */
data class LlmOptions(
    val maxTokens: Int = 512,
    val temperature: Float = 0.7f,
    val systemPrompt: String? = null,
)

/**
 * LLM sağlayıcı arayüzü. Yerel beyin, OpenAI-uyumlu API ve Ollama bu
 * arayüzü uygular; böylece uygulama tek bir modele bağımlı olmaz.
 */
interface LlmProvider {
    val id: String
    val displayName: String
    val isLocal: Boolean

    suspend fun generate(messages: List<ChatMessage>, options: LlmOptions): String
}

/** Bir sağlayıcı için yapılandırma (uç nokta, anahtar, model). */
data class ProviderConfig(
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
)
