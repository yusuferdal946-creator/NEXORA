package dev.zeka.core.intent

import dev.zeka.core.projects.ProjectStatus

/** Kullanıcının doğal dil komutundan çıkarılan, mevcut sistemlere bağlanan niyet. */
sealed class Intent(val label: String) {
    data class MemorySave(val content: String) : Intent("memory")
    object MemoryList : Intent("memory")
    data class MemoryForget(val query: String) : Intent("memory")
    object MemoryClear : Intent("memory")

    data class TaskCreate(val instruction: String) : Intent("task")
    object TaskList : Intent("task")
    object TaskRunNext : Intent("task")
    data class TaskCancel(val number: Int) : Intent("task")

    data class ProjectCreate(val name: String) : Intent("project")
    object ProjectList : Intent("project")
    data class ProjectStatusOf(val name: String) : Intent("project")
    data class ProjectSetStatus(val name: String, val status: ProjectStatus) : Intent("project")
    data class ProjectSetProgress(val name: String, val percent: Int) : Intent("project")

    object AutomationList : Intent("automation")
    data class AutomationCreate(val text: String) : Intent("automation")
    data class AutomationToggle(val name: String, val enabled: Boolean) : Intent("automation")
    data class AutomationDelete(val name: String) : Intent("automation")

    object SecurityStatus : Intent("security")
    object EmergencyStop : Intent("security")
    object EmergencyResume : Intent("security")
    object BackupCreate : Intent("backup")
    data class BackupRestore(val file: String?) : Intent("backup")

    object WorkspaceList : Intent("workspace")
    data class WorkspaceRead(val name: String) : Intent("workspace")
    data class WorkspaceWrite(val name: String, val content: String) : Intent("workspace")
    data class SaveCode(val name: String) : Intent("workspace")
    data class RunCommand(val commandLine: String) : Intent("command")

    /** Kod isteği: normal model sohbeti, kod odaklı ipucuyla. */
    object CodeChat : Intent("code")

    object ModelStatus : Intent("model")
    object ModelDownload : Intent("model")
    object ModelDelete : Intent("model")

    /** Tanınmadı: normal sohbet. Yanlış sınıflandırmada güvenli varsayılan budur. */
    object Chat : Intent("chat")
}

/**
 * Kural tabanlı, belirleyici (deterministik) niyet ayrıştırıcı. Kalıplar mesajın BAŞINA
 * demirlidir ve fiil+nesne ister; böylece sıradan cümleler yanlışlıkla işlem tetiklemez
 * ve "Chat" olarak modele gider.
 */
object IntentRouter {

    private fun r(p: String) = Regex("(?s)$p", RegexOption.IGNORE_CASE)

    private val memSave = r("^(?:lütfen\\s+)?(?:hafıza(?:ya|na)\\s+(?:kaydet|ekle|hatırla)|(?:(?:şunu|bunu)\\s+)?(?:hatırla|kaydet|öğren|unutma))(?=[\\s:,\\-])\\s*[:,\\-]?\\s*(.+)$")
    private val memList = listOf(
        r("^(?:hafızayı|hafıza kayıtlarını|hafıza kayıtlarımı|kayıtlı bilgileri)\\s+(?:göster|listele)$"),
        r("^ne(?:ler)?\\s+hatırlıyorsun$"),
        r("^hafıza(?:da|nda)\\s+ne(?:ler)?\\s+var$"),
    )
    private val memClear = listOf(
        r("^(?:tüm\\s+|bütün\\s+)?hafızayı\\s+(?:temizle|sil|sıfırla)$"),
        r("^hepsini\\s+unut$"),
    )
    private val memForget = listOf(
        r("^(?:şunu\\s+)?unut(?=[\\s:,\\-])\\s*[:,\\-]?\\s*(.+)$"),
        r("^hafızadan\\s+sil(?=[\\s:,\\-])\\s*[:,\\-]?\\s*(.+)$"),
    )

    private val taskCreate = r("^(?:yeni\\s+)?görev\\s+(?:oluştur|ekle|ver)(?=[\\s:,\\-])\\s*[:,\\-]?\\s*(.+)$")
    private val taskList = listOf(
        r("^(?:görevleri|görev listesini|görevlerimi)\\s+(?:göster|listele)$"),
        r("^görevlerim(?:\\s+neler)?$"),
        r("^hangi görevler var$"),
    )
    private val taskRun = r("^(?:sıradaki\\s+)?görev(?:i|leri)\\s+çalıştır$")
    private val taskCancel = listOf(
        r("^görev\\s+(\\d{1,3})\\s+(?:iptal(?:\\s+et)?|sil)$"),
        r("^(\\d{1,3})\\.?\\s*görevi\\s+iptal\\s+et$"),
    )

    private val projCreate = r("^(?:yeni\\s+)?proje\\s+(?:oluştur|ekle|başlat)(?=[\\s:,\\-])\\s*[:,\\-]?\\s*(.+)$")
    private val projList = listOf(
        r("^(?:projeleri|proje durumunu|proje durumlarını|projelerimi)\\s+(?:göster|listele)$"),
        r("^(?:proje durumu|projelerim|projeler)$"),
    )
    private val projStatusOf = r("^(.+?)\\s+projesinin\\s+durumu(?:\\s+ne)?$")
    private val projSetStatus = r("^(.+?)\\s+projesini\\s+(aktif yap|başlat|duraklat|tamamla|arşivle)$")
    private val projProgress = r("^(.+?)\\s+projesinin\\s+ilerlemesi\\s*%?\\s*(\\d{1,3})\\s*%?$")

    private val autoList = r("^(?:otomasyonları\\s+(?:göster|listele)|otomasyonlarım)$")
    private val autoCreate = r("^otomasyon\\s+(?:oluştur|ekle)(?=[\\s:,\\-])\\s*[:,\\-]?\\s*(.+)$")
    private val autoToggle = r("^(.+?)\\s+otomasyonunu\\s+(aç|kapat|etkinleştir|devre dışı bırak)$")
    private val autoDelete = r("^(.+?)\\s+otomasyonunu\\s+sil$")

    private val secStatus = r("^(?:güvenlik\\s+(?:durumu|raporu|kaydı)(?:\\s+göster)?|denetim\\s+kaydını\\s+göster)$")
    private val stop = r("^(?:acil\\s+durdur(?:ma)?|her şeyi durdur)$")
    private val resume = r("^acil\\s+durdurmayı\\s+kaldır$")
    private val backup = r("^(?:(?:şifreli\\s+)?yedek\\s+al|yedekle|verilerimi\\s+yedekle)$")
    private val restore = r("^yedek(?:ten|i)?\\s+geri\\s+yükle(?:\\s*[:,\\-]?\\s*(.+))?$")

    private val wsList = r("^(?:çalışma alanı(?:ndaki)?\\s+dosyaları\\s+(?:göster|listele)|dosyaları\\s+listele|dosyalarımı\\s+göster)$")
    private val wsRead = r("^(\\S+)\\s+dosyasını\\s+(?:oku|göster|aç)$")
    private val wsWrite = r("^(\\S+)\\s+dosyası\\s+(?:oluştur|kaydet|yaz)\\s*[:,\\-]\\s*(.+)$")
    private val saveCode = r("^kodu\\s+(\\S+)\\s+(?:olarak|adıyla)\\s+kaydet$")
    private val runCmd = r("^(?:komut\\s+çalıştır|çalıştır)\\s*[:,\\-]\\s*(.+)$")
    private val codeChat = r("^(?:kod|program|script|fonksiyon)\\s+yaz(?=[\\s:,.\\-]|$).*")

    private val modelStatus = r("^(?:yerel\\s+)?model\\s+durumu$")
    private val modelDownload = r("^(?:yerel\\s+)?modeli\\s+indir$")
    private val modelDelete = r("^(?:yerel\\s+)?modeli\\s+sil$")

    fun parse(raw: String): Intent {
        val t = raw.trim().trimEnd('?', '!', '.').trim()
        if (t.isEmpty()) return Intent.Chat

        modelStatus.matchEntire(t)?.let { return Intent.ModelStatus }
        modelDownload.matchEntire(t)?.let { return Intent.ModelDownload }
        modelDelete.matchEntire(t)?.let { return Intent.ModelDelete }

        if (memClear.any { it.matchEntire(t) != null }) return Intent.MemoryClear
        if (memList.any { it.matchEntire(t) != null }) return Intent.MemoryList
        for (p in memForget) p.matchEntire(t)?.let { return Intent.MemoryForget(it.groupValues[1].trim()) }
        memSave.matchEntire(t)?.let { return Intent.MemorySave(it.groupValues[1].trim()) }

        taskCreate.matchEntire(t)?.let { return Intent.TaskCreate(it.groupValues[1].trim()) }
        if (taskList.any { it.matchEntire(t) != null }) return Intent.TaskList
        if (taskRun.matchEntire(t) != null) return Intent.TaskRunNext
        for (p in taskCancel) p.matchEntire(t)?.let { return Intent.TaskCancel(it.groupValues[1].toInt()) }

        projCreate.matchEntire(t)?.let { return Intent.ProjectCreate(it.groupValues[1].trim()) }
        if (projList.any { it.matchEntire(t) != null }) return Intent.ProjectList
        projStatusOf.matchEntire(t)?.let { return Intent.ProjectStatusOf(it.groupValues[1].trim()) }
        projSetStatus.matchEntire(t)?.let {
            val status = when (it.groupValues[2].lowercase()) {
                "aktif yap", "başlat" -> ProjectStatus.ACTIVE
                "duraklat" -> ProjectStatus.PAUSED
                "tamamla" -> ProjectStatus.COMPLETED
                else -> ProjectStatus.ARCHIVED
            }
            return Intent.ProjectSetStatus(it.groupValues[1].trim(), status)
        }
        projProgress.matchEntire(t)?.let {
            return Intent.ProjectSetProgress(it.groupValues[1].trim(), it.groupValues[2].toInt())
        }

        if (autoList.matchEntire(t) != null) return Intent.AutomationList
        autoCreate.matchEntire(t)?.let { return Intent.AutomationCreate(it.groupValues[1].trim()) }
        autoToggle.matchEntire(t)?.let {
            val on = it.groupValues[2].lowercase().let { w -> w == "aç" || w == "etkinleştir" }
            return Intent.AutomationToggle(it.groupValues[1].trim(), on)
        }
        autoDelete.matchEntire(t)?.let { return Intent.AutomationDelete(it.groupValues[1].trim()) }

        if (secStatus.matchEntire(t) != null) return Intent.SecurityStatus
        if (resume.matchEntire(t) != null) return Intent.EmergencyResume
        if (stop.matchEntire(t) != null) return Intent.EmergencyStop
        if (backup.matchEntire(t) != null) return Intent.BackupCreate
        restore.matchEntire(t)?.let { return Intent.BackupRestore(it.groupValues[1].trim().ifEmpty { null }) }

        if (wsList.matchEntire(t) != null) return Intent.WorkspaceList
        wsRead.matchEntire(t)?.let { return Intent.WorkspaceRead(it.groupValues[1]) }
        wsWrite.matchEntire(t)?.let { return Intent.WorkspaceWrite(it.groupValues[1], it.groupValues[2]) }
        saveCode.matchEntire(t)?.let { return Intent.SaveCode(it.groupValues[1]) }
        runCmd.matchEntire(t)?.let { return Intent.RunCommand(it.groupValues[1].trim()) }
        if (codeChat.matchEntire(t) != null) return Intent.CodeChat

        return Intent.Chat
    }

    /** Boşlukla ayırır; tek/çift tırnak içindeki boşlukları korur. Kabuk yorumlamaz. */
    fun tokenize(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var quote: Char? = null
        var any = false
        for (c in line) {
            when {
                quote != null -> if (c == quote) quote = null else cur.append(c)
                c == '"' || c == '\'' -> { quote = c; any = true }
                c.isWhitespace() -> if (cur.isNotEmpty() || any) { out.add(cur.toString()); cur.clear(); any = false }
                else -> cur.append(c)
            }
        }
        if (cur.isNotEmpty() || any) out.add(cur.toString())
        return out
    }

    private val yes = setOf("evet", "e", "onaylıyorum", "onayla", "tamam", "olur", "yes", "y")
    private val no = setOf("hayır", "hayir", "h", "iptal", "vazgeç", "reddet", "no", "n")

    fun isYes(text: String): Boolean = text.trim().trimEnd('.', '!').lowercase() in yes
    fun isNo(text: String): Boolean = text.trim().trimEnd('.', '!').lowercase() in no
}
