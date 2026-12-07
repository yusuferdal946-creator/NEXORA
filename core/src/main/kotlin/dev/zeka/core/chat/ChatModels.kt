package dev.zeka.core.chat

import kotlinx.serialization.Serializable

@Serializable
data class ChatMessage(
    val role: ChatMessage.Role = ChatMessage.Role.USER,
    val content: String = "",
) {
    enum class Role { SYSTEM, USER, ASSISTANT }
}

@Serializable
data class Conversation(
    val id: String = "",
    val title: String = "Yeni Sohbet",
    val messages: List<ChatMessage> = emptyList(),
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val folderId: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)
