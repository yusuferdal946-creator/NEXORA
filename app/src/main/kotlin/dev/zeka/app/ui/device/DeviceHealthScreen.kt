package dev.zeka.app.ui.device

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Filled
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.zeka.app.AppContainer
import dev.zeka.app.device.DeviceHealth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceHealthScreen(container: AppContainer, onOpenMenu: () -> Unit) {
    val context = LocalContext.current
    val report = remember { DeviceHealth.report(context) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cihaz Sağlığı") },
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
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    row("Cihaz", report.device)
                    row("Android", "${report.androidVersion} (SDK ${report.sdk})")
                    row("RAM", "${report.availableRamMb} MB / ${report.totalRamMb} MB boş")
                    row("Depolama", "${report.freeStorageMb} MB / ${report.totalStorageMb} MB boş")
                    row("Pil", "%${report.batteryLevel} — ${report.batteryStatus}")
                }
            }
        }
    }
}

@Composable
private fun row(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
