package dev.zeka.core.settings

import kotlinx.serialization.Serializable

@Serializable
data class AppSettings(
    val openAiBaseUrl: String = "",
    val openAiApiKey: String = "",
    val openAiModel: String = "",
    val ollamaBaseUrl: String = "",
    val ollamaModel: String = "",
    val geminiModel: String = "gemini-2.5-flash",
    val localBrainEnabled: Boolean = true,
    val localBrainModel: String = "llama3.2",
    val localModelUrl: String = "",
    val memoryEnabled: Boolean = true,
    val technicalMode: Boolean = false,
    val tutorialMode: Boolean = false,
    val creativeMode: Boolean = false,
    val criticalMode: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val responseStyle: ResponseStyle = ResponseStyle.BALANCED,
    val selectedProvider: String = "local",
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ResponseStyle { BALANCED, PRECISE, CREATIVE }
