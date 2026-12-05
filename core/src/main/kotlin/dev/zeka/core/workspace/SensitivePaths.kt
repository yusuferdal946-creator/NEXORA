package dev.zeka.core.workspace

/** Anahtar, parola ve ayar dosyası gibi hassas dosya adlarını tanır. */
object SensitivePaths {
    fun isSensitive(arg: String): Boolean {
        val value = if (arg.startsWith("-")) arg.substringAfter('=', "") else arg
        if (value.isEmpty()) return false
        val lower = value.lowercase()
        val name = lower.substringAfterLast('/').substringAfterLast('\\')
        val parts = lower.split('/', '\\')
        return name == ".env" || name.startsWith(".env.") ||
            name.endsWith(".pem") || name.endsWith(".key") || name.endsWith(".jks") ||
            name.endsWith(".keystore") || name.endsWith(".p12") ||
            name.startsWith("id_rsa") || name.startsWith("id_ed25519") ||
            name == "secrets.json" || "shared_prefs" in parts
    }
}
