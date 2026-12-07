package dev.zeka.app.arvon

import dev.zeka.app.arvon.providers.Message
import dev.zeka.app.arvon.providers.OllamaProvider
import dev.zeka.app.arvon.providers.ProviderOptions
import dev.zeka.app.arvon.providers.ProviderType
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class OllamaProviderTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() { server = MockWebServer().apply { start() } }
    @After fun tearDown() { server.shutdown() }

    private fun provider() = OllamaProvider(baseUrl = server.url("/").toString().trimEnd('/'), modelName = "llama3.2")

    @Test fun parsesSingleJsonResponse() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"model":"llama3.2","message":{"role":"assistant","content":"Merhaba!"},"done":true,"prompt_eval_count":9,"eval_count":4}"""
            )
        )
        val r = provider().generate(listOf(Message("user", "selam \"x\"")), ProviderOptions())
        assertEquals("Merhaba!", r.text)
        assertEquals(ProviderType.OLLAMA, r.provider)
        assertEquals(13, r.usage?.totalTokens)
        val sent = JSONObject(server.takeRequest().body.readUtf8())
        assertEquals(false, sent.getBoolean("stream"))
    }

    @Test fun parsesNdjsonStreamByConcatenating() {
        val body = """{"model":"m","message":{"role":"assistant","content":"Mer"},"done":false}
{"model":"m","message":{"role":"assistant","content":"haba"},"done":true,"prompt_eval_count":2,"eval_count":3}"""
        val r = OllamaProvider.parseResponse(body, "m")
        assertEquals("Merhaba", r.text)
        assertEquals(5, r.usage?.totalTokens)
    }

    @Test fun errorBodyBecomesException() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":"model 'x' not found"}"""))
        try {
            provider().generate(listOf(Message("user", "x")), ProviderOptions())
            fail("istisna bekleniyordu")
        } catch (e: Exception) {
            assertTrue(e.message!!.contains("not found"))
        }
    }

    @Test fun unreachableServerThrows() = runBlocking {
        val p = OllamaProvider(baseUrl = "http://127.0.0.1:1")
        try {
            p.generate(listOf(Message("user", "x")), ProviderOptions())
            fail("istisna bekleniyordu")
        } catch (e: Exception) {
            // bağlantı reddedildi: fallback zinciri bu istisnaya güvenir
        }
    }
}
