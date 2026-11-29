package dev.zeka.core.chat

/**
 * Sohbet özetleyici. Çıkarımcı (extractive) bir yaklaşımla en önemli
 * mesajları seçer ve kısa bir Türkçe özet üretir. Model gerektirmez,
 * çevrimdışı çalışır.
 */
object ConversationSummarizer {

    /** Sohbeti özetler; [maxSentences] özet uzunluğunu sınırlar. */
    fun summarize(messages: List<ChatMessage>, maxSentences: Int = 3): String {
        if (messages.isEmpty()) return "Henüz mesaj yok."
        if (messages.size == 1) return messages.first().content.take(200)

        // Kullanıcı mesajları önceliklidir; en uzun ve bilgi yoğun olanları seç.
        val userMessages = messages.filter { it.role == ChatMessage.Role.USER }
        val assistantMessages = messages.filter { it.role == ChatMessage.Role.ASSISTANT }

        val selected = mutableListOf<String>()
        if (userMessages.isNotEmpty()) {
            selected.add(userMessages.maxByOrNull { it.content.length }?.content ?: "")
        }
        if (assistantMessages.isNotEmpty()) {
            selected.add(assistantMessages.last().content.take(200))
        }

        val summary = selected.filter { it.isNotBlank() }.take(maxSentences)
        return "Özet: " + summary.joinToString(" | ")
    }

    /** İlk kullanıcı mesajından kısa bir başlık türetir. */
    fun deriveTitle(messages: List<ChatMessage>): String {
        val first = messages.firstOrNull { it.role == ChatMessage.Role.USER }?.content ?: return "Yeni sohbet"
        val cleaned = first.replace(Regex("\\s+"), " ").trim()
        return if (cleaned.length > 40) cleaned.take(40) + "…" else cleaned
    }
}
