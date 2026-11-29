package dev.zeka.core.memory

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LessonsTest {

    @Test
    fun addAndFind() {
        val f = File.createTempFile("lessons", ".json")
        val store = LessonsStore(f)
        store.add("Derleme hatası", "Eksik import", "Import ekle")
        val relevant = store.findRelevant("derleme hatası oluştu")
        assertTrue(relevant.isNotEmpty())
        f.deleteOnExit()
    }
}
