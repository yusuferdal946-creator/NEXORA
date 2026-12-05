package dev.zeka.core.llm

import dev.zeka.core.chat.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatTemplateTest {

    private fun msg(role: ChatMessage.Role, text: String) = ChatMessage(role, text)

    @Test
    fun chatMlIncludesSystemAndHistory() {
        val out = ChatTemplate.CHATML.format(
            listOf(msg(ChatMessage.Role.SYSTEM, "SYS"), msg(ChatMessage.Role.USER, "merhaba")),
            4000,
        )
        assertEquals(
            "<|im_start|>system\nSYS<|im_end|>\n<|im_start|>user\nmerhaba<|im_end|>\n<|im_start|>assistant\n",
            out,
        )
    }

    @Test
    fun gemmaPutsSystemInFirstUserTurn() {
        val out = ChatTemplate.GEMMA.format(
            listOf(msg(ChatMessage.Role.SYSTEM, "SYS"), msg(ChatMessage.Role.USER, "selam")),
            4000,
        )
        assertEquals("<start_of_turn>user\nSYS\n\nselam<end_of_turn>\n<start_of_turn>model\n", out)
    }

    @Test
    fun oldMessagesAreTrimmedButLastUserKept() {
        val list = mutableListOf<ChatMessage>()
        list += msg(ChatMessage.Role.USER, "ESKI_MESAJ " + "a".repeat(400))
        repeat(4) {
            list += msg(ChatMessage.Role.ASSISTANT, "b".repeat(400))
            list += msg(ChatMessage.Role.USER, "c".repeat(400))
        }
        list += msg(ChatMessage.Role.USER, "SON_MESAJ")
        val out = ChatTemplate.CHATML.format(list, 1500)
        assertFalse(out.contains("ESKI_MESAJ"))
        assertTrue(out.contains("SON_MESAJ"))
        assertTrue(out.endsWith("<|im_start|>assistant\n"))
    }

    @Test
    fun templateIsGuessedFromFileName() {
        assertEquals(ChatTemplate.GEMMA, ChatTemplate.forFileName("gemma3-1b-it.task"))
        assertEquals(ChatTemplate.CHATML, ChatTemplate.forFileName("Qwen2.5-1.5B-Instruct_q8.task"))
    }

    @Test
    fun cleanOutputRemovesLeakedTokens() {
        assertEquals("Merhaba", ChatTemplate.cleanOutput("Merhaba<|im_end|>fazlalık"))
        assertEquals("a", ChatTemplate.cleanOutput("  a  "))
    }
}
