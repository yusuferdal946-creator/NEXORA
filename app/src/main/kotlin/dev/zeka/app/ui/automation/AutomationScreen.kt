package dev.zeka.app.ui.automation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Filled
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import dev.zeka.core.automation.Automation
import dev.zeka.core.automation.TriggerType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutomationScreen(container: AppContainer, onOpenMenu: () -> Unit) {
    val manager = container.automationManager
    var automations by remember { mutableStateOf(manager.all()) }
    var nameInput by remember { mutableStateOf("") }
    var actionInput by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf(TriggerType.SCHEDULED) }

    fun refresh() { automations = manager.all() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Otomasyonlar") },
                navigationIcon = {
                    IconButton(onClick = onOpenMenu) {
                        Icon(Icons.Filled.Menu, contentDescription = "Menü")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text("Otomasyon adı") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = actionInput,
                onValueChange = { actionInput = it },
                label = { Text("Eylem") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TriggerType.entries.forEach { t ->
                    Button(
                        onClick = { trigger = t },
                        enabled = trigger != t,
                    ) { Text(t.name) }
                }
            }
            Button(
                onClick = {
                    if (nameInput.isNotBlank() && actionInput.isNotBlank()) {
                        manager.create(nameInput, trigger, actionInput)
                        nameInput = ""; actionInput = ""
                        refresh()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Ekle") }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(automations) { a: Automation ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = a.enabled,
                                onCheckedChange = { manager.setEnabled(a.id, it); refresh() },
                            )
                            Column(Modifier.weight(1f)) {
                                Text(a.name, style = MaterialTheme.typography.titleSmall)
                                Text("${a.trigger.name}: ${a.action}", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { manager.delete(a.id); refresh() }) { Text("Sil") }
                        }
                    }
                }
            }
        }
    }
}
