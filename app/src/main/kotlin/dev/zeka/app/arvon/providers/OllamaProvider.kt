package dev.zeka.app.arvon.providers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Ollama (/api/chat) sağlayıcısı. [baseUrl] ve [modelName] çalışma anında
 * Ayarlar ekranından değiştirilebilir.
 *
 * Android'de "localhost" cihazın kendisidir. Ollama başka bir bilgisayardaysa
 * LAN IP'si (ör. http://192.168.1.20:11434) girilmelidir.
 */
class OllamaProvider(
    @Volatile var baseUrl: String = DEFAULT_URL,
    @Volatile override var modelName: String = DEFAULT_MODEL,
    private val client: OkHttpClient = defaultClient()
) : ProviderInterface {

    override val providerType: ProviderType = ProviderType.OLLAMA

    /** Ağ çağrısı yapmaz; yalnızca adres tanımlı mı bakar. Gerçek doğrulama generate() içinde olur. */
    override fun isAvailable(): Boolean = baseUrl.isNotBlank()

    override suspend fun generate(messages: List<Message>, options: ProviderOptions): Response =
        withContext(Dispatchers.IO) {
            val model = modelName
            try {
                val builder = Request.Builder()
                    .url(baseUrl.trim().trimEnd('/') + "/api/chat")
                    .post(buildPayload(model, messages, options).toRequestBody(JSON_TYPE))
                options.extraHeaders.forEach { (k, v) -> builder.addHeader(k, v) }

                client.newCall(builder.build()).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IOException("Ollama API hatası (${resp.code}): ${extractError(body)}")
                    }
                    parseResponse(body, model)
                }
            } catch (e: IllegalArgumentException) {
                // OkHttp geçersiz URL için fırlatır
                throw IOException("Geçersiz Ollama adresi: $baseUrl")
            }
        }

    companion object {
        const val DEFAULT_URL = "http://localhost:11434"
        const val DEFAULT_MODEL = "llama3.2"
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS) // yerel modeller ilk yanıtta yavaş olabilir
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        fun buildPayload(model: String, messages: List<Message>, options: ProviderOptions): String {
            val arr = JSONArray()
            messages.forEach { arr.put(JSONObject().put("role", it.role).put("content", it.content)) }
            return JSONObject()
                .put("model", model)
                .put("messages", arr)
                .put("stream", false)
                .put(
                    "options", JSONObject()
                        .put("temperature", options.temperature)
                        .put("num_predict", options.maxTokens)
                )
                .toString()
        }

        private fun extractError(body: String): String = try {
            JSONObject(body).optString("error", body.take(200))
        } catch (e: JSONException) {
            body.take(200).ifBlank { "boş yanıt" }
        }

        /**
         * Ollama yanıtını ayrıştırır. stream=false tek JSON döner; yine de sunucu/proxy
         * satır satır (NDJSON) gönderirse içerikler birleştirilir.
         */
        fun parseResponse(body: String, fallbackModel: String): Response {
            val lines = body.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            if (lines.isEmpty()) throw IOException("Ollama boş yanıt döndürdü")

            val text = StringBuilder()
            var model = fallbackModel
            var promptTokens = 0
            var completionTokens = 0
            for (line in lines) {
                val obj = try {
                    JSONObject(line)
                } catch (e: JSONException) {
                    throw IOException("Ollama yanıtı JSON değil: ${line.take(120)}")
                }
                if (obj.has("error")) throw IOException("Ollama hata döndürdü: ${obj.optString("error")}")
                obj.optJSONObject("message")?.let { text.append(it.optString("content", "")) }
                model = obj.optString("model", model).ifBlank { model }
                if (obj.has("prompt_eval_count")) promptTokens = obj.optInt("prompt_eval_count", promptTokens)
                if (obj.has("eval_count")) completionTokens = obj.optInt("eval_count", completionTokens)
            }
            if (text.isBlank()) throw IOException("Ollama boş içerik döndürdü")

            return Response(
                text = text.toString().trim(),
                model = model,
                provider = ProviderType.OLLAMA,
                usage = UsageInfo(promptTokens, completionTokens, promptTokens + completionTokens)
            )
        }
    }
}
