package dev.zeka.core.llm

import dev.zeka.core.chat.ChatMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalBrainTest {

    @Test
    fun greeting() = runBlocking {
        val out = LocalBrain.generate(
            listOf(ChatMessage(ChatMessage.Role.USER, "Merhaba")),
            LlmOptions(),
        )
        assertTrue(out.contains("Merhaba"))
    }

    @Test
    fun memoryRecallInjected() = runBlocking {
        val out = LocalBrain.generate(
            listOf(ChatMessage(ChatMessage.Role.USER, "Ne hatırlıyorsun?")),
            LlmOptions(),
        )
        assertTrue(out.contains("Hafıza"))
    }

    @Test
    fun defaultResponseIsNotBlank() = runBlocking {
        val out = LocalBrain.generate(
            listOf(ChatMessage(ChatMessage.Role.USER, "bugün hava nasıl")),
            LlmOptions(),
        )
        assertTrue(out.isNotBlank())
    }

    @Test
    fun emptyMessagesFallsBack() = runBlocking {
        val out = LocalBrain.generate(emptyList(), LlmOptions())
        assertTrue(out.isNotBlank())
    }
}
