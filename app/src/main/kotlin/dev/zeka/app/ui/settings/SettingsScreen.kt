package dev.zeka.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.zeka.app.AppContainer
import dev.zeka.app.model.ModelState
import dev.zeka.core.data.TransferService
import dev.zeka.core.settings.ResponseStyle
import dev.zeka.core.settings.ThemeMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer, onOpenMenu: () -> Unit) {
    val store = container.settingsStore
    var settings by remember { mutableStateOf(store.load()) }

    var keyWarning by remember { mutableStateOf(false) }

    fun save() {
        val stored = store.save(settings)
        keyWarning = !stored && settings.openAiApiKey.isNotEmpty()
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
                        onClick = { settings = settings.copy(theme = mode); save(); container.themeMode = mode },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }

            HorizontalDivider()

            Text("Model Sağlayıcısı", style = MaterialTheme.typography.titleMedium)
            listOf("local", "openai", "ollama").forEach { pid ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = settings.selectedProvider == pid,
                        onClick = { settings = settings.copy(selectedProvider = pid); save() },
                    )
                    Text(providerLabel(pid))
                }
            }

            if (settings.selectedProvider == "local") {
                LocalModelSection(
                    container = container,
                    url = settings.localModelUrl,
                    onUrlChange = { settings = settings.copy(localModelUrl = it); save() },
                )
            }

            if (settings.selectedProvider == "openai") {
                Text(
                    "Anahtar yalnızca HTTPS uç noktalarına gönderilir ve Android Keystore ile şifreli saklanır.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (keyWarning) {
                    Text(
                        "Güvenli depo kullanılamadığı için API anahtarı KAYDEDİLMEDİ.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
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
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = settings.openAiModel,
                    onValueChange = { settings = settings.copy(openAiModel = it); save() },
                    label = { Text("Model") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (settings.selectedProvider == "ollama") {
                Text(
                    "Ollama telefonda çalışmaz; ağdaki bir bilgisayarda çalışmalıdır. \"localhost\" telefonun kendisidir. " +
                        "Örnek adres: http://192.168.1.20:11434",
                    style = MaterialTheme.typography.bodySmall,
                )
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

            Text("Hafıza ve Gizlilik", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = settings.memoryEnabled, onCheckedChange = { settings = settings.copy(memoryEnabled = it); save() })
                Text("Hafıza açık (kayıt ve sohbette kullanım)")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = settings.shareMemoryWithRemote,
                    onCheckedChange = { settings = settings.copy(shareMemoryWithRemote = it); save() },
                )
                Text("Hafıza kayıtlarını internet/ağ sağlayıcılarına gönder (OpenAI, Ollama)")
            }
            Text(
                "Kapalıyken hafıza yalnızca cihazdaki yerel modelle kullanılır; OpenAI/Ollama'ya hiçbir hafıza kaydı gitmez.",
                style = MaterialTheme.typography.bodySmall,
            )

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
                    val added = container.importBundle(importText)
                    importText = if (added != null) "İçe aktarma tamamlandı ($added öğe eklendi)." else "Geçersiz veri formatı."
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("İçe aktar") }
        }
    }
}

private fun providerLabel(pid: String): String = when (pid) {
    "openai" -> "OpenAI uyumlu API (internet)"
    "ollama" -> "Ollama (ağdaki bilgisayar/sunucu)"
    else -> "Yerel model (telefonda, çevrimdışı)"
}

@Composable
private fun LocalModelSection(container: AppContainer, url: String, onUrlChange: (String) -> Unit) {
    val model = container.localModel
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { message = model.importFromUri(uri) }
    }
    val st = model.state

    Text(model.statusText(), style = MaterialTheme.typography.bodySmall)
    if (st is ModelState.Downloading && st.total > 0) {
        LinearProgressIndicator(progress = { st.done.toFloat() / st.total.toFloat() }, modifier = Modifier.fillMaxWidth())
    }
    OutlinedTextField(
        value = url,
        onValueChange = onUrlChange,
        label = { Text("Model adresi (boş = varsayılan Qwen2.5-1.5B, ~1,6 GB)") },
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { scope.launch { message = model.startDownload() } },
            enabled = st !is ModelState.Downloading,
        ) { Text("İndir") }
        if (st is ModelState.Downloading) {
            OutlinedButton(onClick = { model.cancelDownload() }) { Text("Durdur") }
        }
        OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Dosyadan") }
        OutlinedButton(onClick = { message = model.delete() }) { Text("Sil") }
    }
    Text(
        "Model dosyası uygulamaya gömülü değildir; bir kez indirilir (Wi-Fi önerilir) ve telefonda saklanır. " +
            "İndirdikten sonra internet olmadan çalışır.",
        style = MaterialTheme.typography.bodySmall,
    )
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}
