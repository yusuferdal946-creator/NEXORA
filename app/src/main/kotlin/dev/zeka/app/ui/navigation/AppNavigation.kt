package dev.zeka.app.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.zeka.app.AppContainer
import dev.zeka.app.NEXORAApplication
import dev.zeka.app.ui.chat.ChatScreen
import dev.zeka.app.ui.settings.SettingsScreen
import kotlinx.coroutines.launch

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val container = (context.applicationContext as NEXORAApplication).container
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var selectedScreen by remember { mutableStateOf<Screen?>(null) }
    var selectedConversationId by remember { mutableStateOf<String?>(null) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "NEXORA",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
                NavigationDrawerItem(
                    selected = selectedScreen == Screen.CHAT,
                    label = { Text(text = "Sohbet") },
                    icon = { Icon(Icons.Filled.ChatBubbleOutline, contentDescription = null) },
                    onClick = { selectedScreen = Screen.CHAT; scope.launch { drawerState.close() } },
                )
                NavigationDrawerItem(
                    selected = selectedScreen == Screen.HISTORY,
                    label = { Text(text = "Sohbet Geçmişi") },
                    icon = { Icon(Icons.Filled.History, contentDescription = null) },
                    onClick = { selectedScreen = Screen.HISTORY; scope.launch { drawerState.close() } },
                )
                NavigationDrawerItem(
                    selected = selectedScreen == Screen.SETTINGS,
                    label = { Text(text = "Ayarlar") },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    onClick = { selectedScreen = Screen.SETTINGS; scope.launch { drawerState.close() } },
                )
                NavigationDrawerItem(
                    selected = false,
                    label = { Text(text = "Yeni Sohbet") },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    onClick = {
                        val newConversation = container.conversationRepository.create()
                        selectedConversationId = newConversation.id
                        selectedScreen = Screen.CHAT
                        scope.launch { drawerState.close() }
                    },
                )
            }
        },
        content = {
            when (selectedScreen) {
                Screen.CHAT -> ChatScreen(
                    container = container,
                    onOpenMenu = { scope.launch { drawerState.open() } },
                    selectedConversationId = selectedConversationId,
                )
                Screen.HISTORY -> HistoryScreen(
                    container = container,
                    onSelect = { id ->
                        selectedConversationId = id
                        selectedScreen = Screen.CHAT
                        scope.launch { drawerState.close() }
                    },
                )
                Screen.SETTINGS -> SettingsScreen(
                    container = container,
                    onOpenMenu = { scope.launch { drawerState.open() } },
                )
                null -> ChatScreen(
                    container = container,
                    onOpenMenu = { scope.launch { drawerState.open() } },
                    selectedConversationId = selectedConversationId,
                )
            }
        },
    )
}

private enum class Screen { CHAT, HISTORY, SETTINGS }

@Composable
fun HistoryScreen(container: AppContainer, onSelect: (String) -> Unit) {
    val conversations = container.conversationRepository.all()
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "Sohbet Geçmişi", style = MaterialTheme.typography.headlineSmall)
        LazyColumn {
            items(conversations, key = { it.id }) { conversation ->
                Text(
                    text = conversation.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(conversation.id) }
                        .padding(vertical = 8.dp),
                )
            }
        }
    }
}
