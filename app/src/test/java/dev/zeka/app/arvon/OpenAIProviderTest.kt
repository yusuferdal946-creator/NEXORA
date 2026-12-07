package dev.zeka.app.arvon

import dev.zeka.app.arvon.providers.Message
import dev.zeka.app.arvon.providers.OpenAIProvider
import dev.zeka.app.arvon.providers.ProviderOptions
import dev.zeka.app.arvon.providers.ProviderType
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/** Gerçek HTTP akışı yerel MockWebServer'a karşı denenir (OpenAI'ye gerçek istek atılmaz). */
class OpenAIProviderTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() { server = MockWebServer().apply { start() } }
    @After fun tearDown() { server.shutdown() }

    private fun provider(key: String? = "test-key") =
        OpenAIProvider(apiKeyProvider = { key }, baseUrl = server.url("/v1").toString().trimEnd('/'))

    @Test fun parsesRealChatCompletionShape() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"model":"gpt-4o-mini-2024","choices":[{"message":{"role":"assistant","content":"Selam \"dünya\"\nikinci satır"}}],
                   "usage":{"prompt_tokens":11,"completion_tokens":7,"total_tokens":18}}"""
            )
        )
        val r = provider().generate(listOf(Message("user", "Merhaba \"tırnak\"\nsatır")), ProviderOptions())
        assertEquals("Selam \"dünya\"\nikinci satır", r.text)
        assertEquals(ProviderType.OPENAI, r.provider)
        assertEquals(18, r.usage?.totalTokens)

        val req = server.takeRequest()
        assertEquals("Bearer test-key", req.getHeader("Authorization"))
        assertEquals("/v1/chat/completions", req.path)
        // İstek gövdesi geçerli JSON olmalı ve tırnak/satır sonu doğru kaçışlanmalı
        val sent = JSONObject(req.body.readUtf8())
        assertEquals("Merhaba \"tırnak\"\nsatır", sent.getJSONArray("messages").getJSONObject(0).getString("content"))
    }

    @Test fun httpErrorSurfacesApiMessage() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"message":"Incorrect API key"}}"""))
        try {
            provider().generate(listOf(Message("user", "x")), ProviderOptions())
            fail("istisna bekleniyordu")
        } catch (e: Exception) {
            assertTrue(e.message!!.contains("401"))
            assertTrue(e.message!!.contains("Incorrect API key"))
        }
    }

    @Test fun missingKeyThrowsAndIsUnavailable() = runBlocking {
        val p = provider(key = null)
        assertFalse(p.isAvailable())
        try {
            p.generate(listOf(Message("user", "x")), ProviderOptions())
            fail("istisna bekleniyordu")
        } catch (e: IllegalStateException) {
            assertEquals(0, server.requestCount)
        }
    }
}
