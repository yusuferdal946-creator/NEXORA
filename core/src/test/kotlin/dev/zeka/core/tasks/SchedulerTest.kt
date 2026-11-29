package dev.zeka.core.tasks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SchedulerTest {

    @Test
    fun scheduleAndDue() {
        val f = File.createTempFile("sched", ".json")
        val s = Scheduler(f)
        val t = s.schedule("Rapor", System.currentTimeMillis() - 1000)
        val due = s.dueTasks()
        assertTrue(due.any { it.id == t.id })

        s.markExecuted(t.id, "tamam")
        assertEquals(0, s.dueTasks().size)
        f.deleteOnExit()
    }
}
