package dev.zeka.app.data

import android.content.Context
import dev.zeka.core.settings.AppSettings
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Ayarlar JSON olarak SharedPreferences'ta tutulur; API anahtarı JSON'a YAZILMAZ,
 * [SecretStore] ile Android Keystore üzerinden şifreli saklanır.
 * Eski sürümdeki düz metin anahtar ilk okumada otomatik ve kayıpsız taşınır.
 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("zeka_settings", Context.MODE_PRIVATE)
    private val secrets = SecretStore(context)
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile private var cachedKey: String? = null

    @Synchronized
    fun load(): AppSettings {
        val raw = prefs.getString("settings", null)
        val base = if (raw == null) AppSettings() else try {
            json.decodeFromString<AppSettings>(raw)
        } catch (e: Exception) {
            AppSettings()
        }

        // Geçiş: eski düz metin anahtar JSON içinde ise Keystore'a taşı.
        if (base.openAiApiKey.isNotBlank()) {
            if (secrets.put(KEY_NAME, base.openAiApiKey)) {
                prefs.edit().putString("settings", json.encodeToString(base.copy(openAiApiKey = ""))).apply()
                cachedKey = base.openAiApiKey
            }
            // Keystore başarısızsa anahtar kaybolmasın diye bellekteki değer kullanılır.
            return base
        }
        val key = cachedKey ?: (secrets.get(KEY_NAME) ?: "").also { cachedKey = it }
        return base.copy(openAiApiKey = key)
    }

    /** @return API anahtarı güvenli biçimde saklandıysa true; Keystore başarısızsa false. */
    @Synchronized
    fun save(settings: AppSettings): Boolean {
        val stored = secrets.put(KEY_NAME, settings.openAiApiKey)
        if (stored) cachedKey = settings.openAiApiKey
        prefs.edit().putString("settings", json.encodeToString(settings.copy(openAiApiKey = ""))).apply()
        return stored
    }

    private companion object {
        const val KEY_NAME = "openai_api_key"
    }
}
