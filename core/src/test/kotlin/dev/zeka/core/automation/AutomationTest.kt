package dev.zeka.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AutomationTest {

    @Test
    fun createAndMatch() {
        val f = File.createTempFile("auto", ".json")
        val mgr = AutomationManager(f)
        mgr.create("Günlük özet", TriggerType.SCHEDULED, "Özet üret")
        mgr.create("Açılış", TriggerType.ON_APP_OPEN, "Selamla")

        assertEquals(2, mgr.all().size)
        assertTrue(mgr.matching(TriggerType.ON_APP_OPEN).size == 1)

        mgr.setEnabled(mgr.all()[0].id, false)
        assertEquals(0, mgr.matching(TriggerType.SCHEDULED).size)
        f.deleteOnExit()
    }
}
