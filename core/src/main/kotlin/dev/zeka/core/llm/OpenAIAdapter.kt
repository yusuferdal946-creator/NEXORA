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
            val url = URL(config.baseUrl.ifBlank { "https://api.openai.com/v1/chat/completions" })
            val body = buildString {
                append("{\"model\":\"").append(config.model.ifBlank { "gpt-4o-mini" }).append("\",\"messages\":[")
                messages.forEachIndexed { index, message ->
                    if (index > 0) append(",")
                    append("{\"role\":\"").append(message.role.name.lowercase()).append("\",\"content\":\"")
                    append(message.content.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n"))
                    append("\"}")
                }
                append("],\"max_tokens\":").append(options.maxTokens)
            }
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Authorization", "Bearer ${config.apiKey}")
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toByteArray()) }
            val status = connection.responseCode
            val response = if (status in 200..299) connection.inputStream.bufferedReader().readText()
            else connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            if (status !in 200..299) throw IllegalStateException("OpenAI error $status: $response")
            val content = Regex("\"content\":\"((?:\\\\.|[^\"])*)\"").find(response)?.groupValues?.get(1)
            if (content == null) response else JsonUtil.unescape(content)
        }
}
