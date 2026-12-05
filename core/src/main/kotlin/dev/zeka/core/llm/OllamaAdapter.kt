package dev.zeka.core.llm

import dev.zeka.core.chat.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Ağdaki (genellikle bilgisayardaki) bir Ollama sunucusuna bağlanır; telefonun İÇİNDE çalışmaz.
 * Sohbet geçmişi ve sistem istemi /api/chat ile rol bilgisiyle gönderilir.
 */
class OllamaAdapter(private val config: ProviderConfig) : LlmProvider {
    override val id: String = "ollama"
    override val displayName: String = "Ollama (ağdaki sunucu)"
    override val isLocal: Boolean = false

    override suspend fun generate(messages: List<ChatMessage>, options: LlmOptions): String =
        withContext(Dispatchers.IO) {
            val url = URL(resolveEndpoint(config.baseUrl))
            if (config.model.isBlank()) {
                throw LlmUserException("Ollama model adı girilmemiş (örn. llama3.2). Ayarlar'dan ekle.")
            }
            val body = buildString {
                append("{\"model\":\"").append(JsonUtil.escape(config.model.trim())).append("\",\"stream\":false,\"messages\":[")
                messages.forEachIndexed { index, m ->
                    if (index > 0) append(",")
                    append("{\"role\":\"").append(m.role.name.lowercase()).append("\",\"content\":\"")
                    append(JsonUtil.escape(m.content)).append("\"}")
                }
                append("],\"options\":{\"num_predict\":").append(options.maxTokens)
                append(",\"temperature\":").append(options.temperature).append("}}")
            }
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 8_000
                connection.readTimeout = 180_000
                connection.setRequestProperty("Content-Type", "application/json")
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val response = if (status in 200..299) connection.inputStream.bufferedReader().use { it.readText() }
                else connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                if (status !in 200..299) throw LlmErrors.http("ollama", status, response)
                val content = JsonUtil.extractContent(response)
                if (content.isEmpty()) throw LlmUserException("Ollama beklenmeyen bir yanıt döndürdü.")
                content
            } finally {
                connection.disconnect()
            }
        }

    internal companion object {
        private val LOOPBACK = setOf("localhost", "127.0.0.1", "::1", "[::1]", "0.0.0.0")

        /**
         * Telefonda "localhost", telefonun kendisidir; orada Ollama çalışmaz. Bu yüzden
         * boş/loopback adresler açık bir hata verir. Çıktı: şema://sunucu:port/api/chat.
         */
        fun resolveEndpoint(baseUrl: String): String {
            val b = baseUrl.trim()
            if (b.isEmpty()) {
                throw LlmUserException(
                    "Ollama sunucu adresi girilmemiş. Ollama telefonda değil, ağdaki bir bilgisayarda " +
                        "çalışır; örn. http://192.168.1.20:11434 yaz.",
                )
            }
            val url = try {
                URL(if (b.contains("://")) b else "http://$b")
            } catch (e: Exception) {
                throw LlmUserException("Ollama adresi geçersiz: $b")
            }
            if (url.host.lowercase() in LOOPBACK) {
                throw LlmUserException(
                    "\"${url.host}\" telefonun kendisidir ve telefonda Ollama çalışmıyor. " +
                        "Ağdaki bilgisayarın IP adresini yaz (örn. http://192.168.1.20:11434) " +
                        "veya Yerel Model sağlayıcısını seç.",
                )
            }
            val port = if (url.port == -1) 11434 else url.port
            return "${url.protocol}://${url.host}:$port/api/chat"
        }
    }
}
