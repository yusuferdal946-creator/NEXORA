package dev.zeka.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityTest {

    @Test
    fun approvalFlow() {
        val sm = SecurityManager()
        val req = sm.requestApproval("dosya-sil", RiskLevel.HIGH)
        assertNotNull(sm.pending().find { it.id == req.id })

        sm.grant(req.id)
        assertTrue(sm.pending().none { it.id == req.id })
        assertTrue(sm.log().isNotEmpty())
    }

    @Test
    fun encryptionRoundTrip() {
        val sm = SecurityManager()
        val secret = "sk-test-gizli-anahtar"
        val enc = sm.encryptSecret(secret, "parola123")
        assertNotEquals(secret, enc)
        assertEquals(secret, sm.decryptSecret(enc, "parola123"))
    }

    @Test
    fun emergencyStop() {
        val sm = SecurityManager()
        sm.emergencyStop()
        assertTrue(sm.isStopped())
    }
}
