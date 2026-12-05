package dev.zeka.core.settings

import kotlinx.serialization.Serializable

@Serializable
data class AppSettings(
    val openAiBaseUrl: String = "",
    val openAiApiKey: String = "",
    val openAiModel: String = "",
    val ollamaBaseUrl: String = "",
    val ollamaModel: String = "",
    /** Boş ise varsayılan model adresi kullanılır (yalnızca HTTPS). */
    val localModelUrl: String = "",
    val memoryEnabled: Boolean = true,
    /** Hafıza kayıtları OpenAI/Ollama gibi ağ sağlayıcılarına gönderilsin mi? Varsayılan: hayır. */
    val shareMemoryWithRemote: Boolean = false,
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
