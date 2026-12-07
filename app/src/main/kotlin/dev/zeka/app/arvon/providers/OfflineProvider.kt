package dev.zeka.app.arvon.providers

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * İnternet/model yokken çalışan yerleşik komut motoru.
 * Bu bir yapay zekâ modeli değildir; anahtar kelimeye dayalı sabit yanıtlar verir
 * ve bunu kullanıcıya açıkça söyler (model adı: "komut-motoru (yerel)").
 */
class OfflineProvider : ProviderInterface {

    override val modelName: String = "komut-motoru (yerel)"
    override val providerType: ProviderType = ProviderType.OFFLINE

    override suspend fun generate(messages: List<Message>, options: ProviderOptions): Response {
        // Son KULLANICI mesajı (sistem/asistan mesajı değil)
        val lastMessage = messages.lastOrNull { it.role == "user" }?.content
            ?: messages.lastOrNull()?.content
            ?: ""
        val text = respond(lastMessage)

        return Response(
            text = text,
            model = modelName,
            provider = providerType,
            usage = UsageInfo(
                promptTokens = lastMessage.length / 4,
                completionTokens = text.length / 4,
                totalTokens = (lastMessage.length + text.length) / 4
            )
        )
    }

    /** Test edilebilir saf fonksiyon */
    fun respond(input: String, now: Date = Date()): String {
        val lower = input.lowercase(TR)
        if (lower.isBlank()) return "Boş bir mesaj aldım. Ne yapmamı istersiniz?"

        return when {
            lower.containsAny("merhaba", "selam") ->
                "Merhaba! NEXORA burada (çevrimdışı komut modu). Size nasıl yardımcı olabilirim?"

            lower.containsAny("nasılsın", "hali nasıl") ->
                "İyiyim, teşekkür ederim! Siz nasılsınız?"

            lower.containsAny("saat") ->
                "Şu an saat ${SimpleDateFormat("HH:mm", TR).format(now)}."

            lower.containsAny("tarih", "bugün", "hangi gün") ->
                "Bugün ${SimpleDateFormat("d MMMM yyyy, EEEE", TR).format(now)}."

            lower.containsAny("kod", "program") ->
                "Kod konusunda yardımcı olmak için bir model bağlantısı gerekir (OpenAI veya Ollama). " +
                    "Şu an çevrimdışı komut modundayım; hangi dilde çalıştığınızı yazarsanız not alırım."

            lower.containsAny("dosya", "okuma") ->
                "Dosya analizi şu an çevrimdışı modda desteklenmiyor. Bir model bağlantısı kurulunca denenebilir."

            lower.containsAny("hafta", "plan") ->
                "Planlama için bir model bağlantısı daha verimli olur. Şimdilik hedefinizi yazın, hafızama kaydedeyim."

            lower.containsAny("güvenlik", "siber", "zafiyet", "pentest", "hack", "exploit", "cve") ->
                "Güvenlik konularında daha iyi yardımcı olmak için bir model bağlantısı (OpenAI/Gemini/Ollama) gerekir. " +
                    "Not: NEXORA canlı bir sisteme karşı tarama/sızma yapmaz; yalnızca verdiğiniz kodu, " +
                    "log'u veya tarama çıktısını analiz eder ya da genel bilgi verir."

            lower.containsAny("teşekkür", "sağ ol", "sağol", "thanks") ->
                "Rica ederim! Başka bir şey için buradayım."

            else ->
                "Çevrimdışı komut modundayım; bu isteği anlamlı yanıtlamak için bir model gerekiyor " +
                    "(Ayarlar'dan OpenAI anahtarı girin veya Ollama adresini ayarlayın). " +
                    "Alınan mesaj: \"${input.take(200)}\""
        }
    }

    /** Her zaman çalışır */
    override fun isAvailable(): Boolean = true

    private fun String.containsAny(vararg words: String): Boolean = words.any { this.contains(it) }

    private companion object {
        val TR: Locale = Locale("tr", "TR")
    }
}
