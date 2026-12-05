package dev.zeka.core.llm

import dev.zeka.core.chat.ChatMessage

/**
 * Cihaz üstü modeller ham metin alır; sohbet geçmişi ve sistem istemi modelin
 * eğitildiği şablonla tek bir istem metnine çevrilmelidir.
 */
enum class ChatTemplate {
    /** Qwen ve çoğu modern model. */
    CHATML,

    /** Gemma ailesi. */
    GEMMA;

    /**
     * [messages] içindeki SYSTEM mesajları birleştirilir; en yeni mesajlardan geriye doğru
     * [maxChars] sınırına sığanlar korunur (en son kullanıcı mesajı her zaman korunur).
     */
    fun format(messages: List<ChatMessage>, maxChars: Int): String {
        val system = messages.filter { it.role == ChatMessage.Role.SYSTEM }
            .joinToString("\n") { it.content.trim() }.trim()
        val turns = messages.filter { it.role != ChatMessage.Role.SYSTEM && it.content.isNotBlank() }

        val budget = (maxChars - system.length).coerceAtLeast(500)
        val kept = ArrayDeque<ChatMessage>()
        var used = 0
        for (m in turns.asReversed()) {
            val cost = m.content.length + 20
            if (kept.isNotEmpty() && used + cost > budget) break
            kept.addFirst(m)
            used += cost
        }
        // Konuşma asistan mesajıyla başlıyorsa kullanıcı turuyla başlat.
        while (kept.size > 1 && kept.first().role == ChatMessage.Role.ASSISTANT) kept.removeFirst()

        return when (this) {
            CHATML -> buildString {
                if (system.isNotEmpty()) append("<|im_start|>system\n").append(system).append("<|im_end|>\n")
                kept.forEach { m ->
                    val role = if (m.role == ChatMessage.Role.USER) "user" else "assistant"
                    append("<|im_start|>").append(role).append("\n").append(m.content.trim()).append("<|im_end|>\n")
                }
                append("<|im_start|>assistant\n")
            }

            GEMMA -> buildString {
                var systemPending = system
                kept.forEach { m ->
                    if (m.role == ChatMessage.Role.USER) {
                        append("<start_of_turn>user\n")
                        if (systemPending.isNotEmpty()) {
                            append(systemPending).append("\n\n")
                            systemPending = ""
                        }
                        append(m.content.trim()).append("<end_of_turn>\n")
                    } else {
                        append("<start_of_turn>model\n").append(m.content.trim()).append("<end_of_turn>\n")
                    }
                }
                append("<start_of_turn>model\n")
            }
        }
    }

    companion object {
        /** Dosya adından şablonu tahmin eder; bilinmiyorsa CHATML. */
        fun forFileName(name: String): ChatTemplate =
            if (name.lowercase().contains("gemma")) GEMMA else CHATML

        private val STOP_MARKERS = listOf("<|im_end|>", "<|endoftext|>", "<end_of_turn>")

        /** Modelin sızdırdığı özel jetonları temizler. */
        fun cleanOutput(raw: String): String {
            var out = raw
            val cut = STOP_MARKERS.map { out.indexOf(it) }.filter { it >= 0 }.minOrNull()
            if (cut != null) out = out.substring(0, cut)
            return out.replace("<|im_start|>", "").trim()
        }
    }
}
