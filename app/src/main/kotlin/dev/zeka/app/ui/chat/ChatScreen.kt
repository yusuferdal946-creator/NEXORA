package dev.zeka.app.ui.chat

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.zeka.app.AppContainer
import dev.zeka.app.model.ModelState
import dev.zeka.core.chat.ChatMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    container: AppContainer,
    onOpenMenu: () -> Unit,
    selectedConversationId: String? = null,
) {
    val vm: ChatViewModel = viewModel { ChatViewModel(container) }

    LaunchedEffect(selectedConversationId) {
        selectedConversationId?.let { vm.select(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(vm.current?.title ?: "NEXORA") },
                navigationIcon = {
                    IconButton(onClick = onOpenMenu) {
                        Icon(Icons.Filled.Menu, contentDescription = "Menü")
                    }
                },
            )
        },
        bottomBar = { InputBar(vm) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            MessageList(vm, modelLoading = container.localModel.state is ModelState.Loading)
        }
    }
}

@Composable
private fun MessageList(vm: ChatViewModel, modelLoading: Boolean) {
    val messages = vm.current?.messages ?: emptyList()
    val listState = rememberLazyListState()
    val showConfirm = vm.pending is Pending.Confirm && !vm.isTyping

    // Yeni mesaj, "düşünüyor" göstergesi veya onay düğmeleri geldiğinde en alta kaydır.
    LaunchedEffect(messages.size, vm.isTyping, showConfirm) {
        val extra = (if (vm.isTyping) 1 else 0) + (if (showConfirm) 1 else 0)
        val lastIndex = messages.size + extra - 1
        if (lastIndex >= 0) listState.animateScrollToItem(lastIndex)
    }

    if (messages.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Merhaba! Bir mesaj yaz. Örnekler: \"hatırla: …\", \"görev ekle: …\", " +
                    "\"proje oluştur: …\", \"görevleri göster\", \"model durumu\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(messages) { msg ->
            MessageBubble(msg)
        }
        if (vm.isTyping) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(
                        if (modelLoading) " model belleğe yükleniyor (ilk seferde uzun sürebilir)…" else " çalışıyor…",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        if (showConfirm) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.answerConfirmation(true) }) { Text("Onayla") }
                    OutlinedButton(onClick = { vm.answerConfirmation(false) }) { Text("Reddet") }
                }
            }
        }
    }
}

private fun sourceLabel(msg: ChatMessage): String? = when {
    msg.role == ChatMessage.Role.USER -> null
    msg.fromApp -> "NEXORA uygulama mesajı (yapay zekâ yanıtı değil)"
    msg.provider == "local" -> "Yapay zekâ · yerel model (cihazda, çevrimdışı)"
    msg.provider == "openai" -> "Yapay zekâ · OpenAI uyumlu API (internet)"
    msg.provider == "ollama" -> "Yapay zekâ · Ollama (ağdaki sunucu)"
    else -> "Yapay zekâ yanıtı"
}

@Composable
private fun MessageBubble(msg: ChatMessage) {
    val isUser = msg.role == ChatMessage.Role.USER
    val label = sourceLabel(msg)
    val container = when {
        isUser -> MaterialTheme.colorScheme.primary
        msg.fromApp -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val content = when {
        isUser -> MaterialTheme.colorScheme.onPrimary
        msg.fromApp -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = container,
            contentColor = content,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(0.88f),
        ) {
            Column(Modifier.padding(12.dp)) {
                if (label != null) {
                    Text(label, style = MaterialTheme.typography.labelSmall)
                }
                Text(text = msg.content, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun InputBar(vm: ChatViewModel) {
    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri -> uri?.let { vm.addFileFromUri(it) } },
    )
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val text = result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()?.trim().orEmpty()
                if (text.isNotBlank()) vm.input = text
            }
        },
    )

    Surface(
        tonalElevation = 3.dp,
        modifier = Modifier.navigationBarsPadding().imePadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { fileLauncher.launch("*/*") }) {
                Icon(Icons.Filled.AttachFile, contentDescription = "Dosya ekle")
            }
            OutlinedTextField(
                value = vm.input,
                onValueChange = { vm.input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(if (vm.awaitingSecret) "Parola (gizli)…" else "Mesajını yaz…") },
                shape = RoundedCornerShape(24.dp),
                maxLines = if (vm.awaitingSecret) 1 else 4,
                visualTransformation = if (vm.awaitingSecret) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = if (vm.awaitingSecret) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
            )
            if (vm.input.isBlank()) {
                IconButton(onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                        )
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Konuşun…")
                    }
                    try {
                        speechLauncher.launch(intent)
                    } catch (e: ActivityNotFoundException) {
                        // Cihazda konuşma tanıma servisi yok; sessizce yoksay.
                    }
                }) {
                    Icon(Icons.Filled.Mic, contentDescription = "Sesle yaz")
                }
            } else {
                IconButton(onClick = { vm.send() }) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder")
                }
            }
        }
    }
}
