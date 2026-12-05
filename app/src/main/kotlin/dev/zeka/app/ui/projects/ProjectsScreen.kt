package dev.zeka.app.ui.projects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import dev.zeka.core.projects.Project
import dev.zeka.core.projects.ProjectStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsScreen(container: AppContainer, onOpenMenu: () -> Unit) {
    val manager = container.projectManager
    var projects by remember { mutableStateOf(manager.all()) }
    var nameInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("") }

    fun refresh() { projects = manager.all() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Projeler") },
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
                label = { Text("Proje adı") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = descInput,
                onValueChange = { descInput = it },
                label = { Text("Açıklama") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    if (nameInput.isNotBlank()) {
                        manager.create(nameInput, descInput)
                        nameInput = ""; descInput = ""
                        refresh()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Proje oluştur")
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(projects) { p: Project ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                            if (p.description.isNotBlank()) {
                                Text(p.description, style = MaterialTheme.typography.bodySmall)
                            }
                            LinearProgressIndicator(
                                progress = { p.progress },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            )
                            Text("Durum: ${p.status.name}", style = MaterialTheme.typography.labelMedium)
                            Row {
                                TextButton(onClick = {
                                    manager.update(p.id, status = ProjectStatus.ACTIVE, progress = (p.progress + 0.1f).coerceAtMost(1f))
                                    refresh()
                                }) { Text("İlerlet") }
                                TextButton(onClick = { manager.delete(p.id); refresh() }) { Text("Sil") }
                            }
                        }
                    }
                }
            }
        }
    }
}
