package dev.zeka.app.arvon.providers

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GeminiProviderTest {
    private lateinit var server: MockWebServer
    @Before fun setUp() { server = MockWebServer().apply { start() } }
    @After fun tearDown() { server.shutdown() }


    @Test fun buildsGeminiContentsAndSystemInstruction() {
        val payload = JSONObject(GeminiProvider.buildPayload(
            listOf(Message("system", "sistem"), Message("user", "soru"), Message("assistant", "yanıt")),
            ProviderOptions(maxTokens = 321)
        ))
        assertEquals("sistem", payload.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text"))
        val contents = payload.getJSONArray("contents")
        assertEquals("user", contents.getJSONObject(0).getString("role"))
        assertEquals("model", contents.getJSONObject(1).getString("role"))
        assertEquals(321, payload.getJSONObject("generationConfig").getInt("maxOutputTokens"))
    }

    @Test fun parsesGeminiResponseAndUsage() {
        val response = GeminiProvider.parseResponse(
            """{"candidates":[{"content":{"parts":[{"text":"Merhaba "},{"text":"dünya"}]}}],"usageMetadata":{"promptTokenCount":4,"candidatesTokenCount":3,"totalTokenCount":7}}""",
            "gemini-test"
        )
        assertEquals("Merhaba dünya", response.text)
        assertEquals(ProviderType.GEMINI, response.provider)
        assertEquals(7, response.usage?.totalTokens)
    }

    @Test fun sendsRequestAndParsesResponse() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"candidates":[{"content":{"parts":[{"text":"Gemini yanıtı"}]}}]}"""))
        val p = GeminiProvider(
            apiKeyProvider = { "test-key" },
            modelName = "gemini-test",
            baseUrl = server.url("/v1beta").toString().trimEnd('/'),
            client = okhttp3.OkHttpClient()
        )
        val result = p.generate(listOf(Message("user", "Merhaba")), ProviderOptions())
        assertEquals("Gemini yanıtı", result.text)
        val request = server.takeRequest()
        assertEquals("test-key", request.getHeader("x-goog-api-key"))
        assertTrue(request.path!!.contains("/v1beta/models/gemini-test:generateContent"))
    }

    @Test fun missingKeyIsUnavailable() {
        val missing = GeminiProvider(apiKeyProvider = { null })
        assertFalse(missing.isAvailable())
    }
}
