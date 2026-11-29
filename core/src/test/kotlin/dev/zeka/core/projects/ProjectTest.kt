package dev.zeka.core.projects

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProjectTest {

    @Test
    fun lifecycle() {
        val f = File.createTempFile("projects", ".json")
        val mgr = ProjectManager(f)
        val p = mgr.create("Oyun", "3D futbol simülasyonu")
        assertEquals(ProjectStatus.IDEA, p.status)

        mgr.update(p.id, status = ProjectStatus.ACTIVE, progress = 0.5f)
        assertEquals(ProjectStatus.ACTIVE, mgr.get(p.id)?.status)
        assertEquals(0.5f, mgr.get(p.id)?.progress ?: 0f)

        mgr.addNote(p.id, "Motor seçimi tamam")
        assertTrue(mgr.get(p.id)?.notes?.isNotEmpty() == true)

        assertTrue(mgr.statusReport().contains("Oyun"))
        f.deleteOnExit()
    }
}
