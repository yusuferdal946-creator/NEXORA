package dev.zeka.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class BackupTest {

    @Test
    fun encryptDecryptBackup() {
        val sm = SecurityManager()
        val backup = BackupService(sm)
        val plain = """{"memories":[],"conversations":[]}"""
        val enc = backup.backup(plain, "parola")
        assertNotEquals(plain, enc)
        val restored = backup.restore(enc, "parola")
        assertNotNull(restored)
        assertEquals(plain, restored)
    }

    @Test
    fun wrongPassphraseFails() {
        val sm = SecurityManager()
        val backup = BackupService(sm)
        val enc = backup.backup("gizli", "doğru")
        // Yanlış parola çözümlemeyi başarısız kılmalı (null dönmeli).
        val restored = backup.restore(enc, "yanlış")
        org.junit.Assert.assertTrue(restored == null || restored != "gizli")
    }
}
