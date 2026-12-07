package dev.zeka.app.arvon.providers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Google Gemini generateContent API provider. API key is supplied from Android Keystore. */
class GeminiProvider(
    private val apiKeyProvider: () -> String? = { null },
    @Volatile override var modelName: String = DEFAULT_MODEL,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val client: OkHttpClient = defaultClient()
) : ProviderInterface {
    override val providerType: ProviderType = ProviderType.GEMINI

    override fun isAvailable(): Boolean = !apiKeyProvider().isNullOrBlank()

    override suspend fun generate(messages: List<Message>, options: ProviderOptions): Response =
        withContext(Dispatchers.IO) {
            val key = apiKeyProvider()?.trim().orEmpty()
            if (key.isEmpty()) throw IllegalStateException("Gemini API anahtarı ayarlanmadı (Ayarlar'dan girin).")
            val url = (baseUrl.trimEnd('/') + "/models/" +
                modelName.trim() + ":generateContent").toHttpUrl()
            val payload = buildPayload(messages, options).toRequestBody(JSON_TYPE)
            val request = Request.Builder().url(url)
                .addHeader("x-goog-api-key", key)
                .addHeader("Content-Type", "application/json")
                .post(payload)
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Gemini API hatası (${response.code}): ${extractError(body)}")
                }
                parseResponse(body, modelName)
            }
        }

    companion object {
        const val DEFAULT_MODEL = "gemini-2.5-flash"
        const val DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

        /** System instruction is kept separate; provider roles are mapped to Gemini's user/model roles. */
        fun buildPayload(messages: List<Message>, options: ProviderOptions): String {
            val systemText = messages.firstOrNull { it.role == "system" }?.content
            val contents = JSONArray()
            messages.filter { it.role != "system" }.forEach { message ->
                val role = if (message.role == "assistant" || message.role == "model") "model" else "user"
                contents.put(JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", message.content))))
            }
            val payload = JSONObject().put("contents", contents)
                .put("generationConfig", JSONObject()
                    .put("temperature", options.temperature)
                    .put("maxOutputTokens", options.maxTokens))
            if (!systemText.isNullOrBlank()) {
                payload.put("systemInstruction", JSONObject()
                    .put("parts", JSONArray().put(JSONObject().put("text", systemText))))
            }
            return payload.toString()
        }

        fun extractError(body: String): String = try {
            JSONObject(body).optJSONObject("error")?.optString("message") ?: body.take(240)
        } catch (_: JSONException) { body.take(240).ifBlank { "boş yanıt" } }

        fun parseResponse(body: String, fallbackModel: String): Response {
            val json = try { JSONObject(body) }
            catch (_: JSONException) { throw IOException("Gemini yanıtı JSON değil: ${body.take(120)}") }
            json.optJSONObject("error")?.let {
                throw IOException("Gemini hata döndürdü: ${it.optString("message", "bilinmeyen")}")
            }
            val candidates = json.optJSONArray("candidates")
                ?: throw IOException("Gemini yanıtında candidates alanı yok")
            if (candidates.length() == 0) throw IOException("Gemini boş yanıt döndürdü")
            val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                ?: throw IOException("Gemini yanıtında metin bulunamadı")
            val text = buildString {
                for (i in 0 until parts.length()) append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
            }.trim()
            if (text.isBlank()) throw IOException("Gemini boş metin döndürdü")
            val usage = json.optJSONObject("usageMetadata")?.let {
                val prompt = it.optInt("promptTokenCount", 0)
                val completion = it.optInt("candidatesTokenCount", 0)
                UsageInfo(prompt, completion, it.optInt("totalTokenCount", prompt + completion))
            }
            return Response(text, fallbackModel, ProviderType.GEMINI, usage)
        }
    }
}
