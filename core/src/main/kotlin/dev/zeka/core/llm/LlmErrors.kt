package dev.zeka.core.llm

import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** Kullanıcıya olduğu gibi gösterilebilecek, anlaşılır hata. */
open class LlmUserException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Yerel model yok, yüklenemiyor veya çalıştırılamıyor. */
class LocalModelException(message: String, cause: Throwable? = null) : LlmUserException(message, cause)

object LlmErrors {
    /** Ağ/sağlayıcı hatalarını anlaşılır Türkçe mesaja çevirir; API anahtarını mesajdan siler. */
    fun describe(provider: String, e: Throwable, secret: String = ""): LlmUserException {
        if (e is LlmUserException) return e
        val name = when (provider) {
            "openai" -> "OpenAI uyumlu API"
            "ollama" -> "Ollama sunucusu"
            else -> "Yerel model"
        }
        val text = when (e) {
            is UnknownHostException -> "$name adresi bulunamadı. Adresi ve internet bağlantısını kontrol et."
            is ConnectException -> "$name ile bağlantı kurulamadı. Adres/port doğru mu, sunucu çalışıyor mu?"
            is SocketTimeoutException -> "$name zamanında yanıt vermedi (zaman aşımı)."
            is SSLException -> "$name ile güvenli (TLS) bağlantı kurulamadı."
            is IllegalStateException -> e.message ?: "$name hatası."
            else -> "$name hatası: ${e.javaClass.simpleName}: ${e.message ?: "ayrıntı yok"}"
        }
        return LlmUserException(redact(text, secret), e)
    }

    /** HTTP durum koduna göre anlaşılır mesaj (gövde kısaltılır; anahtar silinir). */
    fun http(provider: String, status: Int, body: String, secret: String = ""): LlmUserException {
        val name = if (provider == "openai") "OpenAI uyumlu API" else "Ollama sunucusu"
        val hint = when (status) {
            401, 403 -> "API anahtarı geçersiz veya yetkisiz."
            404 -> "Adres ya da model adı bulunamadı."
            429 -> "İstek sınırı aşıldı veya kota bitti."
            in 500..599 -> "Sunucu tarafında hata."
            else -> "Beklenmeyen yanıt."
        }
        val detail = redact(body.take(200).replace('\n', ' '), secret)
        return LlmUserException("$name HTTP $status döndürdü. $hint ${if (detail.isNotBlank()) "($detail)" else ""}".trim())
    }

    fun redact(text: String, secret: String): String =
        if (secret.length >= 4) text.replace(secret, "[gizli]") else text
}
