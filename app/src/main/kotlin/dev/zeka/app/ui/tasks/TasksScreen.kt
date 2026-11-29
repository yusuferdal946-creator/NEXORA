package dev.zeka.app.ui.tasks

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.zeka.app.AppContainer
import dev.zeka.core.tasks.Task
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(container: AppContainer, onOpenMenu: () -> Unit) {
    val scope = rememberCoroutineScope()
    var tasks by remember { mutableStateOf(listOf<Task>()) }
    var titleInput by remember { mutableStateOf("") }

    fun refresh() {
        scope.launch { tasks = container.taskManager.all() }
    }

    LaunchedEffect(Unit) { refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Görevler") },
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Görev başlığı") },
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (titleInput.isNotBlank()) {
                            scope.launch {
                                container.taskManager.enqueue(titleInput) { task ->
                                    "Görev tamamlandı: ${task.title}"
                                }
                                titleInput = ""
                                refresh()
                            }
                        }
                    },
                ) {
                    Text("Ekle")
                }
            }

            Button(
                onClick = { scope.launch { container.taskManager.runNext(); refresh() } },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Sıradakini çalıştır")
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tasks) { t ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(t.title, style = MaterialTheme.typography.titleSmall)
                            Text("Durum: ${t.status.name}", style = MaterialTheme.typography.labelMedium)
                            t.result?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            t.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                            Row {
                                TextButton(onClick = { scope.launch { container.taskManager.pause(t.id); refresh() } }) { Text("Duraklat") }
                                TextButton(onClick = { scope.launch { container.taskManager.resume(t.id); refresh() } }) { Text("Devam") }
                                TextButton(onClick = { scope.launch { container.taskManager.cancel(t.id); refresh() } }) { Text("İptal") }
                            }
                        }
                    }
                }
            }
        }
    }
}
