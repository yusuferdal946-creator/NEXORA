package dev.zeka.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.zeka.app.AppContainer
import dev.zeka.app.arvon.security.SecureKeyStore
import dev.zeka.core.data.TransferService
import dev.zeka.core.settings.ResponseStyle
import dev.zeka.core.settings.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer, onOpenMenu: () -> Unit) {
    val store = container.settingsStore
    var settings by remember { mutableStateOf(store.load()) }
    var geminiApiKey by remember {
        mutableStateOf(container.secureKeyStore.get(SecureKeyStore.GEMINI_KEY).orEmpty())
    }

    fun save() {
        store.save(settings)
        container.updateProviderSettings(settings)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ayarlar") },
                navigationIcon = {
                    IconButton(onClick = onOpenMenu) {
                        Icon(Icons.Filled.Menu, contentDescription = "Menü")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Görünüm", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.theme == mode,
                        onClick = { settings = settings.copy(theme = mode); save() },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }

            HorizontalDivider()

            Text("Model Sağlayıcısı", style = MaterialTheme.typography.titleMedium)
            listOf("local", "openai", "gemini", "ollama").forEach { pid ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = settings.selectedProvider == pid,
                        onClick = { settings = settings.copy(selectedProvider = pid); save() },
                    )
                    Text(providerLabel(pid))
                }
            }

            if (settings.selectedProvider == "openai") {
                OutlinedTextField(
                    value = settings.openAiBaseUrl,
                    onValueChange = { settings = settings.copy(openAiBaseUrl = it); save() },
                    label = { Text("API uç noktası") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = settings.openAiApiKey,
                    onValueChange = { settings = settings.copy(openAiApiKey = it); save() },
                    label = { Text("API anahtarı") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = settings.openAiModel,
                    onValueChange = { settings = settings.copy(openAiModel = it); save() },
                    label = { Text("Model") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (settings.selectedProvider == "gemini") {
                OutlinedTextField(
                    value = geminiApiKey,
                    onValueChange = {
                        geminiApiKey = it
                        if (it.isBlank()) container.secureKeyStore.delete(SecureKeyStore.GEMINI_KEY)
                        else container.secureKeyStore.save(SecureKeyStore.GEMINI_KEY, it.trim())
                    },
                    label = { Text("Gemini API anahtarı") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = settings.geminiModel,
                    onValueChange = { settings = settings.copy(geminiModel = it); save() },
                    label = { Text("Gemini model adı") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }

            if (settings.selectedProvider == "ollama") {
                OutlinedTextField(
                    value = settings.ollamaBaseUrl,
                    onValueChange = { settings = settings.copy(ollamaBaseUrl = it); save() },
                    label = { Text("Ollama uç noktası") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = settings.ollamaModel,
                    onValueChange = { settings = settings.copy(ollamaModel = it); save() },
                    label = { Text("Model") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            HorizontalDivider()

            Text("Konuşma Tarzı", style = MaterialTheme.typography.titleMedium)
            ResponseStyle.entries.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = settings.responseStyle == s,
                        onClick = { settings = settings.copy(responseStyle = s); save() },
                    )
                    Text(s.name.lowercase().replaceFirstChar { it.uppercase() })
                }
            }

            Text("Modlar", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = settings.technicalMode, onCheckedChange = { settings = settings.copy(technicalMode = it); save() })
                Text("Teknik açıklama")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = settings.tutorialMode, onCheckedChange = { settings = settings.copy(tutorialMode = it); save() })
                Text("Öğretici anlatım")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = settings.creativeMode, onCheckedChange = { settings = settings.copy(creativeMode = it); save() })
                Text("Yaratıcı düşünme")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = settings.criticalMode, onCheckedChange = { settings = settings.copy(criticalMode = it); save() })
                Text("Eleştirel değerlendirme")
            }

            HorizontalDivider()

            Text("Veri Yönetimi", style = MaterialTheme.typography.titleMedium)
            var exportText by remember { mutableStateOf("") }
            var importText by remember { mutableStateOf("") }

            Button(
                onClick = {
                    exportText = TransferService.export(
                        container.memoryService.all(),
                        container.conversationRepository.all(),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Verileri dışa aktar") }

            if (exportText.isNotBlank()) {
                OutlinedTextField(
                    value = exportText,
                    onValueChange = { exportText = it },
                    label = { Text("Dışa aktarılan veri") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 6,
                )
            }

            OutlinedTextField(
                value = importText,
                onValueChange = { importText = it },
                label = { Text("İçe aktarılacak JSON") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 4,
            )
            Button(
                onClick = {
                    val bundle = TransferService.import(importText)
                    if (bundle != null) {
                        bundle.memories.forEach { m ->
                            container.memoryService.add(m.content, m.category, m.source, m.importance, m.tags)
                        }
                        importText = "İçe aktarma tamamlandı."
                    } else {
                        importText = "Geçersiz veri formatı."
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("İçe aktar") }
        }
    }
}

private fun providerLabel(pid: String): String = when (pid) {
    "openai" -> "OpenAI uyumlu API"
    "gemini" -> "Google Gemini"
    "ollama" -> "Ollama (yerel model)"
    else -> "Ollama yerel modeli + çevrimdışı yedek"
}
