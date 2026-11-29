package dev.zeka.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF4F5DFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDEE0FF),
    background = Color(0xFFF6F7FB),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE9EAF3),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8B97FF),
    onPrimary = Color(0xFF0B0E1E),
    primaryContainer = Color(0xFF2A2E55),
    background = Color(0xFF12131A),
    surface = Color(0xFF1A1B2E),
    surfaceVariant = Color(0xFF26283C),
)

@Composable
fun NEXORATheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
