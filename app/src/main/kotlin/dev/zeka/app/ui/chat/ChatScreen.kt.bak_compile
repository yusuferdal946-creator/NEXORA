package dev.zeka.app.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.zeka.app.AppContainer
import dev.zeka.core.chat.ChatMessage
import dev.zeka.core.workspace.Workspace
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore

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
        bottomBar = { InputBar(vm, container) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            MessageList(vm)
        }
    }
}

@Composable
private fun MessageList(vm: ChatViewModel) {
    val messages = vm.current?.messages ?: emptyList()
    if (messages.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Merhaba! Bana bir mesaj yaz. " +
                    "Önemli bilgileri \"hatırla\" diyerek hafızama kaydedebilirim. " +
                    "Dosya ekleyebileceğin ve sesli sohbet yapabileceğin menüye bak.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp),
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
                        " düşünüyor…",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(msg: ChatMessage) {
    val isUser = msg.role == ChatMessage.Role.USER
    val align = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (isUser) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 16.dp),
            modifier = Modifier.fillMaxWidth(0.85f),
        ) {
            Text(
                text = msg.content,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

@Composable
private fun InputBar(vm: ChatViewModel, container: AppContainer) {
    val context = LocalContext.current
    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri ->
            uri?.let { vm.addFileFromUri(it) }
        }
    )
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val data = result.data
                val text = data?.getStringArrayExtra(android.content.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim() ?: ""
                if (text.isNotBlank()) {
                    vm.input = text
                }
            }
        }
    )

    Surface(tonalElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                val intent = android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).apply {
                    type = "*/*"
                }
                fileLauncher.launch("*/*")
            }) {
                Icon(Icons.Filled.AttachFile, contentDescription = "Dosya ekle")
            }
            OutlinedTextField(
                value = vm.input,
                onValueChange = { vm.input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Mesajını yaz…") },
                shape = RoundedCornerShape(24.dp),
                maxLines = 4,
            )
            if (vm.input.isBlank()) {
                IconButton(onClick = {
                    val intent = android.content.Intent(android.content.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(android.content.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            android.content.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(android.content.speech.RecognizerIntent.EXTRA_PROMPT, "Konuşun…")
                    }
                    speechLauncher.launch(intent)
                }) {
                    Icon(Icons.Filled.Mic, contentDescription = "Sesli sohbet")
                }
            } else {
                IconButton(onClick = { vm.send() }) {
                    Icon(Icons.Filled.Send, contentDescription = "Gönder")
                }
            }
        }
    }
}
