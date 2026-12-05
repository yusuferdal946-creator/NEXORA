package dev.zeka.app.ui.agents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.zeka.app.AppContainer
import dev.zeka.core.agents.AgentResult
import dev.zeka.core.agents.AgentRole
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentsScreen(container: AppContainer, onOpenMenu: () -> Unit) {
    val scope = rememberCoroutineScope()
    val agents = container.agentRegistry.all()
    var selectedRole by remember { mutableStateOf(agents.first().role) }
    var taskInput by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<AgentResult>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ajanlar") },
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
            Text("Uzman ajanlar", style = MaterialTheme.typography.titleMedium)

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(agents) { agent ->
                    FilterChip(
                        selected = selectedRole == agent.role,
                        onClick = { selectedRole = agent.role },
                        label = { Text(agent.role.label) },
                    )
                }
            }

            OutlinedTextField(
                value = taskInput,
                onValueChange = { taskInput = it },
                label = { Text("Görev") },
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    if (taskInput.isNotBlank()) {
                        busy = true
                        scope.launch {
                            try {
                                results = container.orchestrator.delegate(taskInput, listOf(selectedRole))
                                errorText = null
                            } catch (e: Exception) {
                                results = emptyList()
                                errorText = "Hata: ${e.message}"
                            } finally {
                                busy = false
                            }
                        }
                    }
                },
                enabled = !busy,
            ) {
                Text("Görevlendir")
            }

            if (busy) {
                CircularProgressIndicator()
            }
            errorText?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            results.forEach { r ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(r.role.label, style = MaterialTheme.typography.titleSmall)
                        Text(r.output, style = MaterialTheme.typography.bodySmall)
                        Text("Süre: ${r.durationMs} ms", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
