package dev.zeka.core.workspace

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class CommandRunnerTest {

    private fun tmp(): File = Files.createTempDirectory("nexora_cmd").toFile()

    private fun runner(dir: File, allowed: Set<String>? = null): ProcessCommandRunner {
        val base = CommandPolicy(allowedWorkDirs = setOf(dir.path))
        return ProcessCommandRunner(if (allowed == null) base else base.copy(allowedCommands = allowed))
    }

    @Test
    fun refusesWithoutConfirmation() = runBlocking {
        val dir = tmp()
        val r = runner(dir).run(dir, listOf("echo", "x"), 5000, false)
        assertEquals(-1, r.exitCode)
        assertTrue(r.stderr.contains("onay"))
    }

    @Test
    fun runsAllowedCommandWhenConfirmed() = runBlocking {
        val dir = tmp()
        val r = runner(dir).run(dir, listOf("echo", "merhaba"), 5000, true)
        assertEquals(0, r.exitCode)
        assertEquals("merhaba", r.stdout.trim())
    }

    @Test
    fun blocksUnlistedInterpreters() = runBlocking {
        val dir = tmp()
        val r = runner(dir).run(dir, listOf("python3", "-c", "print(1)"), 5000, true)
        assertEquals(-1, r.exitCode)
        assertTrue(r.stderr.contains("İzin verilmeyen"))
    }

    @Test
    fun blocksAccessOutsideWorkspace() = runBlocking {
        val dir = tmp()
        val abs = runner(dir).run(dir, listOf("cat", "/etc/passwd"), 5000, true)
        assertEquals(-1, abs.exitCode)
        assertTrue(abs.stderr.contains("dışına"))
        val rel = runner(dir).run(dir, listOf("cat", "../x"), 5000, true)
        assertEquals(-1, rel.exitCode)
        assertTrue(rel.stderr.contains("dışına"))
    }

    @Test
    fun blocksSensitiveFilesAndDangerousArguments() = runBlocking {
        val dir = tmp()
        val sensitive = runner(dir).run(dir, listOf("cat", ".env"), 5000, true)
        assertEquals(-1, sensitive.exitCode)
        assertTrue(sensitive.stderr.contains("Hassas"))
        val exec = runner(dir).run(dir, listOf("find", ".", "-exec", "echo", "x"), 5000, true)
        assertEquals(-1, exec.exitCode)
    }

    @Test
    fun reportsCommandMissingOnDevice() = runBlocking {
        val dir = tmp()
        val r = runner(dir, setOf("nexora_yok_komut")).run(dir, listOf("nexora_yok_komut"), 5000, true)
        assertEquals(127, r.exitCode)
        assertTrue(r.stderr.contains("bulunamadı"))
    }

    @Test
    fun refusesWhenNoWorkDirConfigured() = runBlocking {
        val dir = tmp()
        val r = ProcessCommandRunner(CommandPolicy()).run(dir, listOf("echo", "x"), 5000, true)
        assertEquals(-1, r.exitCode)
        assertTrue(r.stderr.contains("İzinli çalışma dizini"))
    }

    @Test
    fun refusesWorkDirOutsideAllowedRoot() = runBlocking {
        val dir = tmp()
        val r = runner(dir).run(File("/"), listOf("echo", "x"), 5000, true)
        assertEquals(-1, r.exitCode)
        assertTrue(r.stderr.contains("dışında"))
    }
}
