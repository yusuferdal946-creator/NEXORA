package dev.zeka.app.ui.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zeka.app.AppContainer
import dev.zeka.core.chat.ChatMessage
import dev.zeka.core.chat.Conversation
import dev.zeka.core.chat.ConversationSummarizer
import dev.zeka.core.llm.LlmOptions
import kotlinx.coroutines.launch

class ChatViewModel(private val container: AppContainer) : ViewModel() {

    var conversations by mutableStateOf(container.conversationRepository.all())
        private set

    var currentId by mutableStateOf<String?>(null)
        private set

    var input by mutableStateOf("")
    var isTyping by mutableStateOf(false)
        private set

    val current: Conversation?
        get() = currentId?.let { id -> container.conversationRepository.get(id) }

    init {
        if (conversations.isEmpty()) {
            newConversation()
        } else {
            currentId = conversations.first().id
        }
    }

    fun newConversation() {
        val c = container.conversationRepository.create()
        currentId = c.id
        refresh()
    }

    fun select(id: String) {
        currentId = id
    }

    fun togglePin() {
        current?.let { c ->
            container.conversationRepository.upsert(c.copy(pinned = !c.pinned))
            refresh()
        }
    }

    fun toggleArchive() {
        current?.let { c ->
            container.conversationRepository.upsert(c.copy(archived = !c.archived))
            refresh()
        }
    }

    fun deleteCurrent() {
        currentId?.let { id ->
            container.conversationRepository.delete(id)
            currentId = container.conversationRepository.all().firstOrNull()?.id
            refresh()
        }
    }

    /** Sohbeti özetler ve sonuca bir asistan mesajı olarak ekler. */
    fun summarizeCurrent() {
        val conv = current ?: return
        if (conv.messages.isEmpty()) return
        val summary = ConversationSummarizer.summarize(conv.messages)
        val updated = conv.copy(
            messages = conv.messages + ChatMessage(ChatMessage.Role.ASSISTANT, summary),
            updatedAt = System.currentTimeMillis(),
        )
        container.conversationRepository.upsert(updated)
        refresh()
    }

    /** Sohbeti bir klasöre atar (null = klasörsüz). */
    fun assignFolder(folderId: String?) {
        current?.let { c ->
            container.conversationRepository.upsert(c.copy(folderId = folderId))
            refresh()
        }
    }

    /** Sohbet başlığını ilk mesajdan türetir. */
    fun retitleFromFirstMessage() {
        current?.let { c ->
            val title = ConversationSummarizer.deriveTitle(c.messages)
            if (title != "Yeni sohbet") {
                container.conversationRepository.upsert(c.copy(title = title))
                refresh()
            }
        }
    }

    fun send() {
        val text = input.trim()
        val conv = current ?: return
        if (text.isEmpty()) return

        val updated = conv.copy(
            messages = conv.messages + ChatMessage(ChatMessage.Role.USER, text),
            updatedAt = System.currentTimeMillis(),
        )
        container.conversationRepository.upsert(updated)
        input = ""
        isTyping = true

        viewModelScope.launch {
            val reply = runCatching {
                // Yerel sağlayıcılar bağlamı kullanabilir. Harici OpenAI sağlayıcısında
                // sohbet geçmişini paylaşma izni varsayılan olarak kapalıdır (FallbackManager).
                val contextMessages = updated.messages.takeLast(20)
                container.llmEngine.generate(
                    contextMessages,
                    LlmOptions(maxTokens = 1024),
                )
            }.getOrElse { "Bir hata oluştu: ${it.message}" }

            val latest = container.conversationRepository.get(updated.id) ?: updated
            val finalConv = latest.copy(
                messages = latest.messages + ChatMessage(ChatMessage.Role.ASSISTANT, reply),
                updatedAt = System.currentTimeMillis(),
            )
            container.conversationRepository.upsert(finalConv)
            maybeStoreMemory(text)
            isTyping = false
            refresh()
        }
    }

    private fun maybeStoreMemory(text: String) {
        val t = text.lowercase()
        if (t.contains("hatırla") || t.contains("kaydet") || t.contains("öğren")) {
            val content = text.replace(Regex("(?i)(hatırla|kaydet|öğren|unutma)\\s*"), "").trim()
            if (content.length > 3) {
                container.memoryService.add(content, "preference", source = currentId)
            }
        }
    }

    fun addFileFromUri(uri: android.net.Uri) {
        try {
            val inputStream = container.appContext.contentResolver.openInputStream(uri) ?: return
            val content = inputStream.bufferedReader().use { reader ->
                val buffer = CharArray(4096)
                val result = StringBuilder()
                while (result.length < 10000) {
                    val count = reader.read(buffer, 0, minOf(buffer.size, 10000 - result.length))
                    if (count <= 0) break
                    result.append(buffer, 0, count)
                }
                result.toString()
            }
            val fileText = "Dosya eklendi: ${uri.lastPathSegment ?: "seçilen dosya"}\n$content"
            input = fileText
            send()
        } catch (e: Exception) {
            // Dosya okuma hatası sessiz geçilir
        }
    }

    private fun refresh() {
        conversations = container.conversationRepository.all()
    }
}
