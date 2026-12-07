package dev.zeka.app.data

import android.content.Context
import dev.zeka.app.arvon.security.SecureKeyStore
import dev.zeka.core.settings.AppSettings
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Ayarları saklar; API anahtarını JSON/SharedPreferences içine düz metin yazmaz. */
class SettingsStore(
    context: Context,
    private val keyStore: SecureKeyStore = SecureKeyStore(context)
) {
    private val prefs = context.applicationContext.getSharedPreferences("zeka_settings", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null)
        val decoded = try {
            if (raw.isNullOrBlank()) AppSettings() else json.decodeFromString<AppSettings>(raw)
        } catch (_: Exception) {
            AppSettings()
        }

        // Eski sürümlerde API anahtarı JSON içinde düz metin tutuluyordu.
        // İlk açılışta Keystore'a taşı ve başarılı olursa eski düz metni sil.
        val legacyKey = decoded.openAiApiKey.trim()
        var secureKey = runCatching { keyStore.get(SecureKeyStore.OPENAI_KEY) }.getOrNull()
        if (secureKey.isNullOrBlank() && legacyKey.isNotBlank()) {
            runCatching { keyStore.save(SecureKeyStore.OPENAI_KEY, legacyKey) }
                .onSuccess {
                    secureKey = legacyKey
                    persistWithoutSecret(decoded)
                }
        }
        return decoded.copy(openAiApiKey = secureKey ?: legacyKey)
    }

    @Synchronized
    fun save(settings: AppSettings) {
        val secret = settings.openAiApiKey.trim()
        if (secret.isNotEmpty()) {
            // Şifreleme başarısızsa ayarı sessizce düz metin olarak kaydetme.
            keyStore.save(SecureKeyStore.OPENAI_KEY, secret)
        } else {
            keyStore.delete(SecureKeyStore.OPENAI_KEY)
        }
        persistWithoutSecret(settings)
    }

    private fun persistWithoutSecret(settings: AppSettings) {
        prefs.edit().putString(KEY_SETTINGS, json.encodeToString(settings.copy(openAiApiKey = ""))).apply()
    }

    private companion object {
        const val KEY_SETTINGS = "settings"
    }
}
