package dev.zeka.core.security

import dev.zeka.core.util.Ids
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** İşlem risk seviyesi. */
enum class RiskLevel { LOW, MEDIUM, HIGH, CRITICAL }

/** Bir eylem için gereken izin. */
data class Permission(val action: String, val risk: RiskLevel)

/** Kullanıcı onayı bekleyen işlem. */
data class ApprovalRequest(
    val id: String,
    val action: String,
    val risk: RiskLevel,
    val createdAt: Long,
    var approved: Boolean? = null,
)

/** Denetim kaydı girişi. */
data class AuditEntry(
    val timestamp: Long,
    val action: String,
    val detail: String,
    val risk: RiskLevel,
)

/**
 * Güvenlik merkezi: merkezi izin sistemi, risk seviyesine göre onay kapıları,
 * denetim kaydı, acil durdurma ve AES-GCM tabanlı anahtar şifreleme sunar.
 */
class SecurityManager {

    private val auditLog = mutableListOf<AuditEntry>()
    private val pendingApprovals = mutableListOf<ApprovalRequest>()
    private var stopped = false

    fun requestApproval(action: String, risk: RiskLevel): ApprovalRequest {
        val req = ApprovalRequest(Ids.new("appr_"), action, risk, System.currentTimeMillis())
        pendingApprovals.add(req)
        audit(action, "Onay istendi", risk)
        return req
    }

    fun grant(requestId: String) {
        pendingApprovals.find { it.id == requestId }?.approved = true
    }

    fun deny(requestId: String) {
        pendingApprovals.find { it.id == requestId }?.approved = false
    }

    fun pending(): List<ApprovalRequest> = pendingApprovals.filter { it.approved == null }

    fun emergencyStop() {
        stopped = true
        audit("emergency_stop", "Acil durdurma etkinleştirildi", RiskLevel.CRITICAL)
    }

    fun clearEmergencyStop() {
        if (stopped) {
            stopped = false
            audit("emergency_resume", "Acil durdurma kaldırıldı", RiskLevel.HIGH)
        }
    }

    fun isStopped(): Boolean = stopped

    fun audit(action: String, detail: String, risk: RiskLevel = RiskLevel.LOW) {
        auditLog.add(AuditEntry(System.currentTimeMillis(), action, detail, risk))
    }

    fun log(): List<AuditEntry> = auditLog.sortedByDescending { it.timestamp }

    // ---- Şifreleme: AES-GCM + PBKDF2 ----
    private val random = SecureRandom()

    /** Paroladan türetilmiş anahtarla metni şifreler. Çıktı: salt+iv+ct (Base64). */
    fun encryptSecret(plain: String, passphrase: String): String {
        val salt = ByteArray(16); random.nextBytes(salt)
        val key = deriveKey(passphrase, salt)
        val iv = ByteArray(12); random.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(salt + iv + ct)
    }

    fun decryptSecret(encoded: String, passphrase: String): String {
        val payload = Base64.getDecoder().decode(encoded)
        val salt = payload.copyOfRange(0, 16)
        val iv = payload.copyOfRange(16, 28)
        val ct = payload.copyOfRange(28, payload.size)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 120_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }
}
