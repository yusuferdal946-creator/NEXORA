package dev.zeka.core.chat

import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryTest {

    private fun messages(vararg texts: String): List<ChatMessage> =
        texts.map { ChatMessage(ChatMessage.Role.USER, it) }

    @Test
    fun summarizeEmpty() {
        assertTrue(ConversationSummarizer.summarize(emptyList()).contains("mesaj"))
    }

    @Test
    fun summarizeProducesOutput() {
        val out = ConversationSummarizer.summarize(messages("Merhaba", "Proje planı hazır"))
        assertTrue(out.isNotBlank())
    }

    @Test
    fun deriveTitleFromFirstMessage() {
        val title = ConversationSummarizer.deriveTitle(messages("Futbol simülasyonu üzerinde çalışıyoruz"))
        assertTrue(title.contains("Futbol"))
    }
}
