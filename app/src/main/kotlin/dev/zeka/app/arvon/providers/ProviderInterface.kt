package dev.zeka.app.arvon.providers

/**
 * Tüm AI sağlayıcıları için ortak arayüz.
 * ARVON'un model bağımsız çalışabilmesini sağlar.
 */
interface ProviderInterface {

    /** Model'den yanıt üret */
    suspend fun generate(messages: List<Message>, options: ProviderOptions = ProviderOptions()): Response

    /** Model ismi */
    val modelName: String

    /** Sağlayıcının tipi */
    val providerType: ProviderType

    /** Sağlayıcı kullanıma hazır mı (ağ çağrısı yapmaz; yapılandırma kontrolüdür) */
    fun isAvailable(): Boolean
}

/** Mesaj veri sınıfı */
data class Message(
    val role: String,
    val content: String
)

/** Yanıt veri sınıfı */
data class Response(
    val text: String,
    val model: String,
    val provider: ProviderType,
    val usage: UsageInfo?
)

/** Kullanım bilgisi */
data class UsageInfo(
    val promptTokens: Int,
    val completionTokens: Int,
    val totalTokens: Int
)

/** Sağlayıcı tipi */
enum class ProviderType(val key: String) {
    OPENAI("openai"),
    GEMINI("gemini"),
    OLLAMA("ollama"),
    OFFLINE("offline"),
    LOCAL_MODEL("local")
}

/** Sağlayıcı seçenekleri */
data class ProviderOptions(
    val temperature: Double = 0.7,
    val maxTokens: Int = 1000,
    val stream: Boolean = false,
    val extraHeaders: Map<String, String> = emptyMap()
)
