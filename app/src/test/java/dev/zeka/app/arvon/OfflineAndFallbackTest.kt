package dev.zeka.app.arvon

import dev.zeka.app.arvon.providers.FallbackManager
import dev.zeka.app.arvon.providers.Message
import dev.zeka.app.arvon.providers.OfflineProvider
import dev.zeka.app.arvon.providers.ProviderInterface
import dev.zeka.app.arvon.providers.ProviderOptions
import dev.zeka.app.arvon.providers.ProviderType
import dev.zeka.app.arvon.providers.Response
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class OfflineAndFallbackTest {

    private class FakeProvider(
        override val providerType: ProviderType,
        private val available: Boolean = true,
        private val fail: Boolean = false
    ) : ProviderInterface {
        var calls = 0
        override val modelName = "fake-${providerType.key}"
        override fun isAvailable() = available
        override suspend fun generate(messages: List<Message>, options: ProviderOptions): Response {
            calls++
            if (fail) throw RuntimeException("boom-${providerType.key}")
            return Response("ok-${providerType.key}", modelName, providerType, null)
        }
    }

    private val msgs = listOf(Message("user", "merhaba"))

    @Test fun offlineGreeting() = runBlocking {
        val r = OfflineProvider().generate(msgs, ProviderOptions())
        assertTrue(r.text.contains("Merhaba"))
        assertEquals(ProviderType.OFFLINE, r.provider)
    }

    @Test fun offlineDateAndTime() {
        val cal = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 6, 14, 5, 0) }
        val offline = OfflineProvider()
        assertTrue(offline.respond("saat kaç?", cal.time).contains("14:05"))
        assertTrue(offline.respond("bugün hangi gün", cal.time).contains("2026"))
    }

    @Test fun offlineUnknownDoesNotPretendToBeAi() {
        val text = OfflineProvider().respond("kuantum fiziği anlat")
        assertTrue(text.contains("çevrimdışı", ignoreCase = true))
    }

    @Test fun usesPrimaryWhenHealthy() = runBlocking {
        val p = FakeProvider(ProviderType.OPENAI); val s = FakeProvider(ProviderType.OLLAMA)
        val r = FallbackManager(p, s, FakeProvider(ProviderType.OFFLINE)).generateResponse(msgs)
        assertEquals("ok-openai", r.text)
        assertEquals(0, s.calls)
    }

    @Test fun skipsUnavailableAndFallsThroughFailures() = runBlocking {
        val p = FakeProvider(ProviderType.OPENAI, available = false)
        val s = FakeProvider(ProviderType.OLLAMA, fail = true)
        val fm = FallbackManager(p, s, FakeProvider(ProviderType.OFFLINE))
        val r = fm.generateResponse(msgs)
        assertEquals("ok-offline", r.text)
        assertEquals(0, p.calls)
        assertEquals(2, fm.lastFailures.size)
    }

    @Test fun externalProviderGetsOnlyLatestUserMessageByDefault() = runBlocking {
        val captured = mutableListOf<Message>()
        val openAi = object : ProviderInterface {
            override val providerType = ProviderType.OPENAI
            override val modelName = "capture"
            override fun isAvailable() = true
            override suspend fun generate(messages: List<Message>, options: ProviderOptions): Response {
                captured.addAll(messages)
                return Response("ok", modelName, providerType, null)
            }
        }
        val ollama = FakeProvider(ProviderType.OLLAMA)
        val conversation = listOf(
            Message("system", "system"),
            Message("user", "önceki özel mesaj"),
            Message("assistant", "önceki yanıt"),
            Message("user", "şimdiki istek")
        )
        FallbackManager(openAi, ollama).generateResponse(conversation)
        assertEquals(listOf("system", "şimdiki istek"), captured.map { it.content })
    }


    @Test fun geminiReceivesOnlyLatestUserMessageByDefault() = runBlocking {
        val captured = mutableListOf<Message>()
        val gemini = object : ProviderInterface {
            override val providerType = ProviderType.GEMINI
            override val modelName = "gemini-capture"
            override fun isAvailable() = true
            override suspend fun generate(messages: List<Message>, options: ProviderOptions): Response {
                captured.addAll(messages)
                return Response("ok", modelName, providerType, null)
            }
        }
        val conversation = listOf(
            Message("system", "system"),
            Message("user", "önceki özel mesaj"),
            Message("assistant", "önceki yanıt"),
            Message("user", "şimdiki istek")
        )
        FallbackManager(gemini, FakeProvider(ProviderType.OLLAMA)).generateResponse(conversation)
        assertEquals(listOf("system", "şimdiki istek"), captured.map { it.content })
    }

    @Test fun externalConversationCanBeSharedOnlyWhenExplicitlyAllowed() = runBlocking {
        val captured = mutableListOf<Message>()
        val openAi = object : ProviderInterface {
            override val providerType = ProviderType.OPENAI
            override val modelName = "capture"
            override fun isAvailable() = true
            override suspend fun generate(messages: List<Message>, options: ProviderOptions): Response {
                captured.addAll(messages)
                return Response("ok", modelName, providerType, null)
            }
        }
        val conversation = listOf(Message("system", "system"), Message("user", "eski mesaj"), Message("user", "yeni mesaj"))
        FallbackManager(openAi, FakeProvider(ProviderType.OLLAMA)).generateResponse(
            conversation,
            allowExternalConversationContext = true
        )
        assertEquals(conversation, captured)
    }

    @Test fun throwsWhenEverythingFails() = runBlocking {
        val fm = FallbackManager(
            FakeProvider(ProviderType.OPENAI, fail = true),
            FakeProvider(ProviderType.OLLAMA, fail = true),
            FakeProvider(ProviderType.OFFLINE, fail = true)
        )
        try {
            fm.generateResponse(msgs)
            org.junit.Assert.fail("istisna bekleniyordu")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("boom-openai"))
        }
    }
}
