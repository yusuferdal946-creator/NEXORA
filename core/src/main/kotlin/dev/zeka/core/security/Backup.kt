package dev.zeka.core.security

import dev.zeka.core.data.TransferService

/**
 * Şifreli yedekleme servisi. Kullanıcı verilerini [SecurityManager] ile
 * AES-GCM kullanarak şifreler ve geri yükler. Parola kullanıcıdan alınır;
 * hiçbir yerde saklanmaz.
 */
class BackupService(private val security: SecurityManager) {

    /** Veriyi parolayla şifreler. */
    fun encryptBackup(plainJson: String, passphrase: String): String =
        security.encryptSecret(plainJson, passphrase)

    /** Şifreli yedeği parolayla çözer. */
    fun decryptBackup(encrypted: String, passphrase: String): String =
        security.decryptSecret(encrypted, passphrase)

    /** Dışa aktarılmış paketi şifreli yedek olarak hazırlar. */
    fun backup(exportedJson: String, passphrase: String): String =
        encryptBackup(exportedJson, passphrase)

    /** Şifreli yedeği çözer ve içe aktarılabilir JSON döndürür. */
    fun restore(encrypted: String, passphrase: String): String? {
        return try {
            decryptBackup(encrypted, passphrase)
        } catch (e: Exception) {
            null
        }
    }
}
