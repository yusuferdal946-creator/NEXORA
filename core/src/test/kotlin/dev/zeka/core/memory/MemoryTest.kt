package dev.zeka.core.memory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryTest {

    @Test
    fun addAndSearch() {
        val svc = MemoryService(InMemoryMemoryStore())
        svc.add("Kullanıcının adı Ahmet", "preference", importance = 0.9f)
        svc.add("Proje: futbol simülasyonu", "project", tags = listOf("futbol"))

        val res = svc.search("futbol")
        assertTrue(res.isNotEmpty())
        assertEquals("Proje: futbol simülasyonu", res.first().content)
    }

    @Test
    fun updateDeleteMerge() {
        val svc = MemoryService(InMemoryMemoryStore())
        val a = svc.add("Bilgi A", "general")
        val b = svc.add("Bilgi B", "general")

        svc.update(a.id, "Güncellenmiş A")
        assertEquals("Güncellenmiş A", svc.get(a.id)?.content)

        val merged = svc.merge(listOf(a.id, b.id))
        assertNotNull(merged)
        assertEquals(1, svc.all().size)

        svc.delete(merged!!.id)
        assertTrue(svc.all().isEmpty())
    }

    @Test
    fun contradictionDetection() {
        val svc = MemoryService(InMemoryMemoryStore())
        svc.add("Kullanıcı çayı sever", "preference", tags = listOf("çay"))
        val contradictions = svc.detectContradictions("Kullanıcı çayı sevmez")
        assertTrue(contradictions.isNotEmpty())
    }
}
