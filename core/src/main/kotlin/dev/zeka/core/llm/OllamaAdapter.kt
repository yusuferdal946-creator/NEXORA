package dev.zeka.core.llm

import dev.zeka.core.chat.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class OllamaAdapter(private val config: ProviderConfig) : LlmProvider {
    override val id: String = "ollama"
    override val displayName: String = "Ollama"
    override val isLocal: Boolean = true

    override suspend fun generate(messages: List<ChatMessage>, options: LlmOptions): String =
        withContext(Dispatchers.IO) {
            val url = URL(config.baseUrl.ifBlank { "http://localhost:11434/api/generate" })
            val body = buildString {
                append("{\"model\":\"").append(config.model.ifBlank { "llama3.2" }).append("\",\"stream\":false,")
                append("\"prompt\":\"")
                append(messages.joinToString("\n") { message ->
                    "${message.role}: ${message.content.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")}"
                })
                append("\"}")
            }
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toByteArray()) }
            val status = connection.responseCode
            val response = if (status in 200..299) connection.inputStream.bufferedReader().readText()
            else connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            if (status !in 200..299) throw IllegalStateException("Ollama error $status: $response")
            Regex("\"response\":\"((?:\\\\.|[^\"])*)\"").find(response)?.groupValues?.get(1)?.let { JsonUtil.unescape(it) } ?: response
        }
}
