package dev.zeka.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import dev.zeka.app.ui.navigation.AppNavigation
import dev.zeka.app.ui.theme.NEXORATheme
import dev.zeka.core.settings.ThemeMode

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as NEXORAApplication).container
        setContent {
            val dark = when (container.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            NEXORATheme(darkTheme = dark) {
                AppNavigation()
            }
        }
    }
}
