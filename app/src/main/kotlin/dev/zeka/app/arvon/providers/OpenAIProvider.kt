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
 * OpenAI uyumlu (/chat/completions) sağlayıcı.
 *
 * API anahtarı kaynak koda yazılmaz; [apiKeyProvider] her çağrıda anahtarı
 * güvenli depodan (Android Keystore ile şifreli) okur.
 * Not: stream=true bu sınıfta uygulanmadı; istek her zaman tek parça yanıt ister.
 */
class OpenAIProvider(
    private val apiKeyProvider: () -> String? = { null },
    @Volatile var baseUrl: String = "https://api.openai.com/v1",
    @Volatile override var modelName: String = "gpt-4o-mini",
    private val client: OkHttpClient = defaultClient()
) : ProviderInterface {

    override val providerType: ProviderType = ProviderType.OPENAI

    override fun isAvailable(): Boolean = !apiKeyProvider().isNullOrBlank()

    override suspend fun generate(messages: List<Message>, options: ProviderOptions): Response =
        withContext(Dispatchers.IO) {
            val key = apiKeyProvider()?.trim().orEmpty()
            val endpoint = baseUrl.trimEnd('/')
            val model = modelName
            if (key.isEmpty()) {
                throw IllegalStateException("OpenAI API anahtarı ayarlanmadı (Ayarlar'dan girin).")
            }

            val builder = Request.Builder()
                .url(endpoint + "/chat/completions")
                .post(buildPayload(model, messages, options).toRequestBody(JSON_TYPE))
                .addHeader("Authorization", "Bearer $key")
                .addHeader("Content-Type", "application/json")
            options.extraHeaders.forEach { (k, v) -> builder.addHeader(k, v) }

            client.newCall(builder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException("OpenAI API hatası (${resp.code}): ${extractErrorMessage(body)}")
                }
                parseResponse(body, model)
            }
        }

    companion object {
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        /** JSON kaçışlarını org.json yapar (tırnak, satır sonu, Unicode doğru işlenir). */
        fun buildPayload(model: String, messages: List<Message>, options: ProviderOptions): String {
            val arr = JSONArray()
            messages.forEach { arr.put(JSONObject().put("role", it.role).put("content", it.content)) }
            return JSONObject()
                .put("model", model)
                .put("messages", arr)
                .put("temperature", options.temperature)
                .put("max_tokens", options.maxTokens)
                .put("stream", false)
                .toString()
        }

        fun extractErrorMessage(body: String): String = try {
            val err = JSONObject(body).opt("error")
            when (err) {
                is JSONObject -> err.optString("message", body)
                is String -> err
                else -> body.take(200)
            }
        } catch (e: JSONException) {
            body.take(200).ifBlank { "boş yanıt" }
        }

        /** Gerçek OpenAI yanıtını ayrıştırır: choices[0].message.content + usage. */
        fun parseResponse(body: String, fallbackModel: String): Response {
            val json = try {
                JSONObject(body)
            } catch (e: JSONException) {
                throw IOException("OpenAI yanıtı JSON değil: ${body.take(120)}")
            }
            json.optJSONObject("error")?.let {
                throw IOException("OpenAI hata döndürdü: ${it.optString("message", "bilinmeyen")}")
            }
            val choices = json.optJSONArray("choices")
            if (choices == null || choices.length() == 0) {
                throw IOException("OpenAI yanıtında 'choices' yok")
            }
            val text = choices.getJSONObject(0).optJSONObject("message")?.optString("content", "").orEmpty()
            if (text.isBlank()) throw IOException("OpenAI boş içerik döndürdü")

            val usage = json.optJSONObject("usage")?.let {
                UsageInfo(
                    promptTokens = it.optInt("prompt_tokens", 0),
                    completionTokens = it.optInt("completion_tokens", 0),
                    totalTokens = it.optInt("total_tokens", 0)
                )
            }
            return Response(
                text = text.trim(),
                model = json.optString("model", fallbackModel).ifBlank { fallbackModel },
                provider = ProviderType.OPENAI,
                usage = usage
            )
        }
    }
}
