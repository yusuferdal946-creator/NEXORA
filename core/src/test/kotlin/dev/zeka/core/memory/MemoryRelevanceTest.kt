package dev.zeka.core.memory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryRelevanceTest {

    @Test
    fun relevantUsesWordStems() {
        val svc = MemoryService(InMemoryMemoryStore())
        svc.add("Kullanıcı kahve sever")
        svc.add("Toplantı salı günü")
        val hits = svc.relevant("Kahveyi çok severim")
        assertEquals(1, hits.size)
        assertEquals("Kullanıcı kahve sever", hits.first().content)
        assertTrue(svc.relevant("futbol").isEmpty())
    }

    @Test
    fun forgetDeletesMatches() {
        val svc = MemoryService(InMemoryMemoryStore())
        svc.add("Kullanıcı kahve sever")
        svc.add("Toplantı salı günü")
        val removed = svc.forget("kahve")
        assertEquals(1, removed.size)
        assertEquals(1, svc.all().size)
    }
}
