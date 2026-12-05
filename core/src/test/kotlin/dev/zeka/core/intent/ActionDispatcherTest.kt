package dev.zeka.core.intent

import dev.zeka.core.automation.AutomationManager
import dev.zeka.core.memory.InMemoryMemoryStore
import dev.zeka.core.memory.MemoryService
import dev.zeka.core.projects.ProjectManager
import dev.zeka.core.security.BackupService
import dev.zeka.core.security.SecurityManager
import dev.zeka.core.settings.AppSettings
import dev.zeka.core.tasks.TaskManager
import dev.zeka.core.workspace.CommandPolicy
import dev.zeka.core.workspace.ProcessCommandRunner
import dev.zeka.core.workspace.Workspace
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ActionDispatcherTest {

    private class Env(settings: AppSettings = AppSettings()) {
        val dir: File = Files.createTempDirectory("nexora_disp").toFile()
        val memory = MemoryService(InMemoryMemoryStore())
        val security = SecurityManager()
        val workspace = Workspace(File(dir, "ws"))
        val dispatcher = ActionDispatcher(
            tasks = TaskManager(),
            projects = ProjectManager(File(dir, "p.json")),
            memory = memory,
            automations = AutomationManager(File(dir, "a.json")),
            security = security,
            workspace = workspace,
            commandRunner = ProcessCommandRunner(CommandPolicy(allowedWorkDirs = setOf(workspace.rootPath()))),
            backup = BackupService(security),
            settingsProvider = { settings },
            runInstruction = { "yanıt: $it" },
            exportData = { "{}" },
            importData = { 0 },
            model = null,
        )
    }

    private fun reply(r: RouteResult): String = (r as RouteResult.Reply).text

    @Test
    fun normalSentenceGoesToChat() = runBlocking {
        assertTrue(Env().dispatcher.route("Bugün hava nasıl?") is RouteResult.Chat)
    }

    @Test
    fun memorySaveListForget() = runBlocking {
        val e = Env()
        assertTrue(reply(e.dispatcher.route("hatırla: kahve severim")).contains("kaydedildi"))
        assertTrue(reply(e.dispatcher.route("ne hatırlıyorsun")).contains("kahve severim"))
        assertTrue(reply(e.dispatcher.route("unut: kahve")).contains("Unutuldu"))
        assertEquals(0, e.memory.all().size)
    }

    @Test
    fun memoryDisabledSavesNothing() = runBlocking {
        val e = Env(AppSettings(memoryEnabled = false))
        assertTrue(reply(e.dispatcher.route("hatırla: kahve severim")).contains("kapalı"))
        assertEquals(0, e.memory.all().size)
    }

    @Test
    fun taskLifecycleUsesRealModelCallback() = runBlocking {
        val e = Env()
        assertTrue(reply(e.dispatcher.route("görev ekle: selam de")).contains("kuyruğa eklendi"))
        assertTrue(reply(e.dispatcher.route("görevleri göster")).contains("selam de"))
        assertTrue(reply(e.dispatcher.route("görevi çalıştır")).contains("yanıt: selam de"))
    }

    @Test
    fun projectCreateStartStatus() = runBlocking {
        val e = Env()
        assertTrue(reply(e.dispatcher.route("proje oluştur: Oyun")).contains("Oyun"))
        e.dispatcher.route("Oyun projesini başlat")
        assertTrue(reply(e.dispatcher.route("Oyun projesinin durumu")).contains("aktif"))
    }

    @Test
    fun commandNeedsConfirmationThenRunsForReal() = runBlocking {
        val e = Env()
        val r = e.dispatcher.route("çalıştır: echo selam")
        assertTrue(r is RouteResult.Confirm)
        assertEquals(1, e.security.pending().size)
        val out = (r as RouteResult.Confirm).action()
        assertTrue(out.contains("selam"))
        assertTrue(out.contains("başarılı"))
    }

    @Test
    fun shellOperatorsAreRejected() = runBlocking {
        val e = Env()
        assertTrue(reply(e.dispatcher.route("çalıştır: ls | cat")).contains("desteklenmez"))
    }

    @Test
    fun emergencyStopBlocksExecution() = runBlocking {
        val e = Env()
        e.dispatcher.route("acil durdur")
        assertTrue(reply(e.dispatcher.route("çalıştır: echo x")).contains("Acil durdurma"))
        e.dispatcher.route("acil durdurmayı kaldır")
        assertTrue(e.dispatcher.route("çalıştır: echo x") is RouteResult.Confirm)
    }

    @Test
    fun backupAndRestoreNeedPassphrase() = runBlocking {
        val e = Env()
        val create = e.dispatcher.route("yedek al") as RouteResult.NeedSecret
        assertTrue(create.action("parola123").contains("backups/yedek_"))
        val restore = e.dispatcher.route("yedekten geri yükle") as RouteResult.NeedSecret
        assertTrue(restore.action("yanlisparola").contains("yanlış"))
        assertTrue(restore.action("parola123").contains("Geri yüklendi"))
    }

    @Test
    fun saveCodeWritesFencedBlockAfterConfirmation() = runBlocking {
        val e = Env()
        val ctx = RouteContext("Tamam:\n```kotlin\nfun main() {}\n```\nBitti")
        val r = e.dispatcher.route("kodu a.kt olarak kaydet", ctx) as RouteResult.Confirm
        r.action()
        assertEquals("fun main() {}\n", e.workspace.readFile("a.kt"))
    }

    @Test
    fun sensitiveFilesCannotBeRead() = runBlocking {
        assertTrue(reply(Env().dispatcher.route(".env dosyasını oku")).contains("Hassas"))
    }
}
