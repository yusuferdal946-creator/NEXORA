package dev.zeka.app.ui.chat

import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zeka.app.AppContainer
import dev.zeka.core.chat.ChatMessage
import dev.zeka.core.chat.Conversation
import dev.zeka.core.chat.ConversationSummarizer
import dev.zeka.core.intent.IntentRouter
import dev.zeka.core.intent.RouteContext
import dev.zeka.core.intent.RouteResult
import dev.zeka.core.llm.LlmOptions
import dev.zeka.core.llm.LlmUserException
import dev.zeka.core.security.RiskLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Kullanıcıdan yanıt bekleyen işlem. */
sealed interface Pending {
    data class Confirm(
        val prompt: String,
        val approvalId: String,
        val action: suspend () -> String,
    ) : Pending

    data class Secret(val prompt: String, val action: suspend (String) -> String) : Pending
}

class ChatViewModel(private val container: AppContainer) : ViewModel() {

    var conversations by mutableStateOf(container.conversationRepository.all())
        private set

    var currentId by mutableStateOf<String?>(null)
        private set

    var input by mutableStateOf("")
    var isTyping by mutableStateOf(false)
        private set

    /** Onay/parola bekleyen işlem (aynı sohbet ekranında gösterilir). */
    var pending by mutableStateOf<Pending?>(null)
        private set

    val awaitingSecret: Boolean get() = pending is Pending.Secret

    /** Geçerli sohbet. `conversations` Compose durumundan okunur; böylece arayüz güncellenir. */
    val current: Conversation?
        get() = conversations.firstOrNull { it.id == currentId }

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
        refresh()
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
            if (currentId == null) newConversation()
        }
    }

    /** Sohbeti kural tabanlı olarak özetler; sonuç bir UYGULAMA mesajı olarak eklenir (model değil). */
    fun summarizeCurrent() {
        val conv = current ?: return
        if (conv.messages.isEmpty()) return
        append(conv.id, appMessage(ConversationSummarizer.summarize(conv.messages)))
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
            if (!title.equals("Yeni sohbet", ignoreCase = true)) {
                container.conversationRepository.upsert(c.copy(title = title))
                refresh()
            }
        }
    }

    // ------------------------------------------------------------------
    // Mesaj gönderme: önce niyet yönlendirme, tanınmazsa normal model sohbeti
    // ------------------------------------------------------------------

    fun send() {
        val text = input.trim()
        val convId = currentId ?: return
        if (text.isEmpty() || isTyping) return
        input = ""

        when (val p = pending) {
            is Pending.Secret -> {
                pending = null
                if (IntentRouter.isNo(text)) {
                    append(convId, appMessage("İptal edildi."))
                } else {
                    runSecret(convId, p, text) // parola sohbete kaydedilmez, modele gönderilmez
                }
                return
            }

            is Pending.Confirm -> {
                if (IntentRouter.isYes(text)) {
                    append(convId, ChatMessage(ChatMessage.Role.USER, text))
                    resolveConfirm(convId, p, true)
                    return
                }
                if (IntentRouter.isNo(text)) {
                    append(convId, ChatMessage(ChatMessage.Role.USER, text))
                    resolveConfirm(convId, p, false)
                    return
                }
                // Başka bir şey yazıldı: bekleyen işlem onaylanmadığı için iptal edilir.
                container.security.deny(p.approvalId)
                pending = null
                append(convId, appMessage("Bekleyen işlem onaylanmadığı için iptal edildi."))
            }

            null -> Unit
        }

        append(convId, ChatMessage(ChatMessage.Role.USER, text))
        isTyping = true
        viewModelScope.launch {
            try {
                val lastModelReply = container.conversationRepository.get(convId)?.messages
                    ?.lastOrNull { it.role == ChatMessage.Role.ASSISTANT && !it.fromApp }?.content
                when (val r = container.dispatcher.route(text, RouteContext(lastModelReply))) {
                    is RouteResult.Chat -> chat(convId, r.systemHint)
                    is RouteResult.Reply -> append(convId, appMessage(r.text))
                    is RouteResult.Confirm -> {
                        pending = Pending.Confirm(r.prompt, r.approvalId, r.action)
                        append(convId, appMessage(r.prompt))
                    }
                    is RouteResult.NeedSecret -> {
                        pending = Pending.Secret(r.prompt, r.action)
                        append(convId, appMessage(r.prompt))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                append(convId, appMessage("İşlem başarısız: ${e.message ?: e.javaClass.simpleName}"))
            } finally {
                isTyping = false
            }
        }
    }

    /** Onay düğmeleri ve "Evet/Hayır" yazısı aynı yolu kullanır. */
    fun answerConfirmation(approved: Boolean) {
        val p = pending as? Pending.Confirm ?: return
        val convId = currentId ?: return
        if (isTyping) return
        append(convId, ChatMessage(ChatMessage.Role.USER, if (approved) "Evet" else "Hayır"))
        resolveConfirm(convId, p, approved)
    }

    private fun resolveConfirm(convId: String, p: Pending.Confirm, approved: Boolean) {
        pending = null
        if (!approved) {
            container.security.deny(p.approvalId)
            append(convId, appMessage("İptal edildi; hiçbir işlem yapılmadı."))
            return
        }
        container.security.grant(p.approvalId)
        container.security.audit("approved", p.prompt.lineSequence().first(), RiskLevel.MEDIUM)
        isTyping = true
        viewModelScope.launch {
            try {
                append(convId, appMessage(p.action()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                append(convId, appMessage("İşlem başarısız: ${e.message ?: e.javaClass.simpleName}"))
            } finally {
                isTyping = false
            }
        }
    }

    private fun runSecret(convId: String, p: Pending.Secret, secret: String) {
        isTyping = true
        viewModelScope.launch {
            try {
                append(convId, appMessage(p.action(secret)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                append(convId, appMessage("İşlem başarısız: ${e.message ?: e.javaClass.simpleName}"))
            } finally {
                isTyping = false
            }
        }
    }

    /** Gerçek model çağrısı. Hazır cevap YOKTUR: hata olursa uygulama mesajı olarak gösterilir. */
    private suspend fun chat(convId: String, hint: String?) {
        val conv = container.conversationRepository.get(convId) ?: return
        // Modele yalnızca gerçek konuşma gider; uygulama mesajları ve onlara yol açan komutlar gitmez.
        val msgs = conv.messages
        val history = msgs.filterIndexed { i, m ->
            !m.fromApp && !(m.role == ChatMessage.Role.USER && msgs.getOrNull(i + 1)?.fromApp == true)
        }.takeLast(20)
        val provider = container.llmEngine.activeProviderId()
        try {
            val reply = container.llmEngine.generate(history, LlmOptions(maxTokens = 512), hint)
            append(convId, ChatMessage(ChatMessage.Role.ASSISTANT, reply, fromApp = false, provider = provider))
        } catch (e: CancellationException) {
            throw e
        } catch (e: LlmUserException) {
            append(convId, appMessage("⚠ ${e.message}"))
        } catch (e: Exception) {
            append(convId, appMessage("⚠ Beklenmeyen hata: ${e.message ?: e.javaClass.simpleName}"))
        }
    }

    // ------------------------------------------------------------------
    // Dosya ekleme: yalnızca küçük metin dosyaları; sonuç GÖNDERİLMEDEN girişe konur
    // ------------------------------------------------------------------

    fun addFileFromUri(uri: Uri) {
        val convId = currentId ?: return
        val resolver = container.appContext.contentResolver
        var name = uri.lastPathSegment ?: "dosya"
        var size = -1L
        resolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val si = c.getColumnIndex(OpenableColumns.SIZE)
                if (ni >= 0) c.getString(ni)?.let { name = it }
                if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
            }
        }
        val mime = resolver.getType(uri).orEmpty()
        val ext = name.substringAfterLast('.', "").lowercase()

        if (mime.startsWith("image/")) {
            append(convId, appMessage("Görsel dosyalar desteklenmiyor: bu sürümdeki modeller yalnızca metin okur, görsel anlama yok. ($name)"))
            return
        }
        val textual = mime.startsWith("text/") || ext in TEXT_EXTENSIONS || mime in TEXT_MIMES
        if (!textual) {
            append(convId, appMessage("Desteklenmeyen dosya türü: $name. Yalnızca düz metin/kod dosyaları (txt, md, json, csv, kod…) eklenebilir; PDF/Word okunamaz."))
            return
        }
        if (size > MAX_FILE_BYTES) {
            append(convId, appMessage("Dosya çok büyük (${size / 1024} KB). En fazla ${MAX_FILE_BYTES / 1024} KB'lık metin dosyası eklenebilir."))
            return
        }
        try {
            val read = resolver.openInputStream(uri)?.use { stream ->
                val reader = stream.bufferedReader(Charsets.UTF_8)
                val buffer = CharArray(MAX_FILE_CHARS + 1)
                val n = reader.read(buffer)
                if (n <= 0) "" else String(buffer, 0, n)
            } ?: run {
                append(convId, appMessage("Dosya açılamadı: $name"))
                return
            }
            if (read.contains('\u0000')) {
                append(convId, appMessage("Bu dosya metin değil (ikili içerik): $name"))
                return
            }
            val truncated = read.length > MAX_FILE_CHARS
            val body = if (truncated) read.take(MAX_FILE_CHARS) else read
            val note = if (truncated) "\n[Yalnızca ilk $MAX_FILE_CHARS karakter eklendi]" else ""
            input = "Dosya: $name\n```\n$body\n```$note\n"
        } catch (e: Exception) {
            append(convId, appMessage("Dosya okunamadı: ${e.message ?: e.javaClass.simpleName}"))
        }
    }

    // ------------------------------------------------------------------

    private fun appMessage(text: String) = ChatMessage(ChatMessage.Role.ASSISTANT, text, fromApp = true)

    /** Sohbete mesaj ekler; ilk kullanıcı mesajından başlığı türetir; arayüzü yeniler. */
    private fun append(convId: String, vararg msgs: ChatMessage) {
        val latest = container.conversationRepository.get(convId) ?: return
        val firstUser = msgs.firstOrNull { it.role == ChatMessage.Role.USER }
        val title = if (firstUser != null &&
            latest.messages.none { it.role == ChatMessage.Role.USER } &&
            latest.title.equals("Yeni sohbet", ignoreCase = true)
        ) ConversationSummarizer.deriveTitle(listOf(firstUser)) else latest.title
        container.conversationRepository.upsert(
            latest.copy(
                title = title,
                messages = latest.messages + msgs,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        refresh()
    }

    private fun refresh() {
        conversations = container.conversationRepository.all()
    }

    private companion object {
        const val MAX_FILE_CHARS = 10_000
        const val MAX_FILE_BYTES = 512L * 1024
        val TEXT_EXTENSIONS = setOf(
            "txt", "md", "json", "csv", "xml", "html", "htm", "kt", "kts", "java", "py", "js", "ts",
            "c", "cpp", "h", "cs", "go", "rs", "sh", "yml", "yaml", "log", "gradle", "toml", "ini",
            "sql", "css", "properties",
        )
        val TEXT_MIMES = setOf("application/json", "application/xml", "application/javascript", "application/x-sh")
    }
}
