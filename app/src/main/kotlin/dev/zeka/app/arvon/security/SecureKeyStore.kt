package dev.zeka.app.arvon.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** API anahtarlarını saklamak için soyutlama (testlerde sahte uygulama verilebilir). */
interface ApiKeyStore {
    fun save(name: String, secret: String)
    fun get(name: String): String?
    fun delete(name: String)
    fun has(name: String): Boolean = !get(name).isNullOrBlank()
}

/**
 * Android Keystore'daki AES-256/GCM anahtarıyla şifreler; yalnızca şifreli metin
 * (IV + ciphertext, Base64) SharedPreferences'ta durur. Düz metin anahtar diske yazılmaz.
 * Keystore anahtarı cihazdan çıkarılamaz.
 */
class SecureKeyStore(context: Context) : ApiKeyStore {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun save(name: String, secret: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(secret.toByteArray(Charsets.UTF_8))
        val blob = Base64.encodeToString(iv + encrypted, Base64.NO_WRAP)
        prefs.edit().putString(name, blob).apply()
    }

    override fun get(name: String): String? {
        val blob = prefs.getString(name, null) ?: return null
        return try {
            val bytes = Base64.decode(blob, Base64.NO_WRAP)
            val iv = bytes.copyOfRange(0, IV_SIZE)
            val data = bytes.copyOfRange(IV_SIZE, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        } catch (e: Exception) {
            // Anahtar geçersizleşmiş/bozulmuş: kullanıcı yeniden girsin.
            prefs.edit().remove(name).apply()
            null
        }
    }

    override fun delete(name: String) {
        prefs.edit().remove(name).apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        const val OPENAI_KEY = "openai_api_key"
        const val GEMINI_KEY = "gemini_api_key"
        private const val PREFS_NAME = "nexora_secure"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "nexora_arvon_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12
        private const val TAG_BITS = 128
    }
}
