package dev.zeka.core.llm

import dev.zeka.core.chat.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class OpenAIAdapter(private val config: ProviderConfig) : LlmProvider {
    override val id: String = "openai"
    override val displayName: String = "OpenAI"
    override val isLocal: Boolean = false

    override suspend fun generate(messages: List<ChatMessage>, options: LlmOptions): String =
        withContext(Dispatchers.IO) {
            val endpoint = resolveEndpoint(config.baseUrl)
            val url = URL(endpoint)
            // Resmî OpenAI uç noktası için anahtar zorunlu; özel (uyumlu) sunucular anahtarsız olabilir.
            if (config.baseUrl.isBlank() && config.apiKey.isBlank()) {
                throw IllegalStateException("OpenAI API anahtarı girilmemiş. Ayarlar'dan ekleyin.")
            }
            // Anahtar asla düz HTTP üzerinden gönderilmez.
            if (config.apiKey.isNotBlank() && !url.protocol.equals("https", ignoreCase = true)) {
                throw IllegalStateException("API anahtarı HTTPS olmayan bir uç noktaya gönderilmez: $endpoint")
            }
            val body = buildString {
                append("{\"model\":\"").append(JsonUtil.escape(config.model.ifBlank { "gpt-4o-mini" })).append("\",\"messages\":[")
                messages.forEachIndexed { index, message ->
                    if (index > 0) append(",")
                    append("{\"role\":\"").append(message.role.name.lowercase()).append("\",\"content\":\"")
                    append(JsonUtil.escape(message.content))
                    append("\"}")
                }
                append("],\"max_tokens\":").append(options.maxTokens)
                append(",\"temperature\":").append(options.temperature)
                append("}")
            }
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 120_000
                connection.setRequestProperty("Content-Type", "application/json")
                if (config.apiKey.isNotBlank()) {
                    connection.setRequestProperty("Authorization", "Bearer ${config.apiKey}")
                }
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val response = if (status in 200..299) connection.inputStream.bufferedReader().use { it.readText() }
                else connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                if (status !in 200..299) throw LlmErrors.http("openai", status, response, config.apiKey)
                val content = JsonUtil.extractContent(response)
                content.ifEmpty { response }
            } finally {
                connection.disconnect()
            }
        }

    internal companion object {
        fun resolveEndpoint(baseUrl: String): String {
            val b = baseUrl.trim()
            return when {
                b.isEmpty() -> "https://api.openai.com/v1/chat/completions"
                b.endsWith("/chat/completions") -> b
                b.trimEnd('/').endsWith("/v1") -> b.trimEnd('/') + "/chat/completions"
                else -> b.trimEnd('/') + "/v1/chat/completions"
            }
        }
    }
}
