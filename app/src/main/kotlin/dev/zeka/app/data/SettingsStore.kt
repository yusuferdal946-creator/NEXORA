package dev.zeka.app.data

import android.content.Context
import dev.zeka.core.settings.AppSettings
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Ayarları SharedPreferences içinde JSON olarak saklar. */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("zeka_settings", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): AppSettings {
        val raw = prefs.getString("settings", null) ?: return AppSettings()
        return try {
            json.decodeFromString<AppSettings>(raw)
        } catch (e: Exception) {
            AppSettings()
        }
    }

    fun save(settings: AppSettings) {
        prefs.edit().putString("settings", json.encodeToString(settings)).apply()
    }
}
