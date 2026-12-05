package dev.zeka.core.intent

import dev.zeka.core.projects.ProjectStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentRouterTest {

    @Test
    fun memoryIntents() {
        assertEquals(Intent.MemorySave("toplantı yarın saat 10"), IntentRouter.parse("Hatırla: toplantı yarın saat 10"))
        assertEquals(Intent.MemorySave("yarın rapor teslim"), IntentRouter.parse("Şunu unutma: yarın rapor teslim"))
        assertEquals(Intent.MemoryForget("kahve"), IntentRouter.parse("unut: kahve"))
        assertEquals(Intent.MemoryClear, IntentRouter.parse("hepsini unut"))
        assertEquals(Intent.MemoryList, IntentRouter.parse("Ne hatırlıyorsun?"))
    }

    @Test
    fun ordinarySentencesStayChat() {
        assertEquals(Intent.Chat, IntentRouter.parse("Bunu hatırlıyor musun?"))
        assertEquals(Intent.Chat, IntentRouter.parse("Görev nedir"))
        assertEquals(Intent.Chat, IntentRouter.parse("Merhaba"))
        assertEquals(Intent.Chat, IntentRouter.parse("bugün hava nasıl olacak"))
        assertEquals(Intent.Chat, IntentRouter.parse(""))
    }

    @Test
    fun taskIntents() {
        assertEquals(Intent.TaskCreate("raporu özetle"), IntentRouter.parse("görev ekle: raporu özetle"))
        assertEquals(Intent.TaskList, IntentRouter.parse("görevleri göster"))
        assertEquals(Intent.TaskRunNext, IntentRouter.parse("görevi çalıştır"))
        assertEquals(Intent.TaskCancel(2), IntentRouter.parse("görev 2 iptal et"))
    }

    @Test
    fun projectIntents() {
        assertEquals(Intent.ProjectCreate("Oyun"), IntentRouter.parse("proje oluştur: Oyun"))
        assertEquals(Intent.ProjectStatusOf("Oyun"), IntentRouter.parse("Oyun projesinin durumu"))
        assertEquals(Intent.ProjectSetStatus("Oyun", ProjectStatus.ACTIVE), IntentRouter.parse("Oyun projesini başlat"))
        assertEquals(Intent.ProjectSetProgress("Oyun", 60), IntentRouter.parse("Oyun projesinin ilerlemesi %60"))
        assertEquals(Intent.ProjectList, IntentRouter.parse("projeleri göster"))
    }

    @Test
    fun securityBackupWorkspaceIntents() {
        assertEquals(Intent.BackupCreate, IntentRouter.parse("yedek al"))
        assertEquals(Intent.EmergencyStop, IntentRouter.parse("acil durdur"))
        assertEquals(Intent.EmergencyResume, IntentRouter.parse("acil durdurmayı kaldır"))
        assertEquals(Intent.RunCommand("ls -la"), IntentRouter.parse("çalıştır: ls -la"))
        assertEquals(
            Intent.WorkspaceWrite("notlar.txt", "merhaba dünya"),
            IntentRouter.parse("notlar.txt dosyası oluştur: merhaba dünya"),
        )
        assertEquals(Intent.SaveCode("app.py"), IntentRouter.parse("kodu app.py olarak kaydet"))
        assertEquals(Intent.CodeChat, IntentRouter.parse("kod yaz: fibonacci"))
    }

    @Test
    fun tokenizeKeepsQuotedParts() {
        assertEquals(listOf("echo", "a b", "c"), IntentRouter.tokenize("echo \"a b\" c"))
    }

    @Test
    fun yesNo() {
        assertTrue(IntentRouter.isYes("Evet"))
        assertTrue(IntentRouter.isNo("hayır"))
        assertFalse(IntentRouter.isYes("belki"))
    }
}
