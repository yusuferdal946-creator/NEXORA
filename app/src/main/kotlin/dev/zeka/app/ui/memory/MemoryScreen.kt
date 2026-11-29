package dev.zeka.app.ui.memory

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.zeka.app.AppContainer
import dev.zeka.core.memory.MemoryRecord

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryScreen(container: AppContainer, onOpenMenu: () -> Unit) {
    val memory = container.memoryService
    var query by remember { mutableStateOf("") }
    var records by remember { mutableStateOf(memory.all()) }
    var newContent by remember { mutableStateOf("") }

    fun refresh() {
        records = if (query.isBlank()) memory.all() else memory.search(query)
    }

    LaunchedEffect(query) { refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hafıza") },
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
                value = query,
                onValueChange = { query = it },
                label = { Text("Hafızada ara") },
                modifier = Modifier.fillMaxWidth(),
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newContent,
                    onValueChange = { newContent = it },
                    label = { Text("Yeni kayıt") },
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (newContent.isNotBlank()) {
                            memory.add(newContent, "general")
                            newContent = ""
                            refresh()
                        }
                    },
                ) {
                    Text("Ekle")
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(records) { r: MemoryRecord ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(r.content, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${r.category} · önem ${r.importance}",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            TextButton(onClick = { memory.delete(r.id); refresh() }) {
                                Text("Sil")
                            }
                        }
                    }
                }
            }
        }
    }
}
