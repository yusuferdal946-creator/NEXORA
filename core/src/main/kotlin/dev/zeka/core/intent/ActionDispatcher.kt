package dev.zeka.core.intent

import dev.zeka.core.automation.AutomationManager
import dev.zeka.core.automation.TriggerType
import dev.zeka.core.memory.MemoryService
import dev.zeka.core.projects.Project
import dev.zeka.core.projects.ProjectManager
import dev.zeka.core.projects.ProjectStatus
import dev.zeka.core.security.BackupService
import dev.zeka.core.security.RiskLevel
import dev.zeka.core.security.SecurityManager
import dev.zeka.core.settings.AppSettings
import dev.zeka.core.tasks.TaskManager
import dev.zeka.core.tasks.TaskStatus
import dev.zeka.core.workspace.CommandRunner
import dev.zeka.core.workspace.SensitivePaths
import dev.zeka.core.workspace.Workspace
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Yönlendirme için sohbet bağlamı. */
data class RouteContext(val lastModelReply: String? = null)

/** Yönlendirme sonucu. */
sealed class RouteResult {
    /** Komut tanınmadı: normal model sohbeti ([systemHint] varsa sistem istemine eklenir). */
    data class Chat(val systemHint: String? = null) : RouteResult()

    /** İşlem uygulandı (veya gerçekten uygulanamadığı açıkça söylendi); metin uygulama mesajıdır. */
    data class Reply(val text: String) : RouteResult()

    /** Kullanıcı onayı bekleyen işlem. Onay verilmeden [action] ÇALIŞMAZ. */
    data class Confirm(val prompt: String, val approvalId: String, val action: suspend () -> String) : RouteResult()

    /** Gizli girdi (parola) bekleyen işlem; girdi sohbete kaydedilmez, modele gönderilmez. */
    data class NeedSecret(val prompt: String, val action: suspend (String) -> String) : RouteResult()
}

/** Cihaz üstü model yönetimi (uygulama katmanı uygular). */
interface LocalModelControl {
    fun statusText(): String
    /** İndirmeyi arka planda başlatır ve hemen döner. */
    suspend fun startDownload(): String
    fun delete(): String
}

/**
 * Niyetleri MEVCUT sistemlere (görev, proje, hafıza, otomasyon, güvenlik, yedek, çalışma alanı,
 * komut çalıştırıcı, yerel model) bağlar. Tehlikeli işlemler [SecurityManager] onay kaydıyla
 * kullanıcı onayına sunulur; uygulanmayan hiçbir işlem "tamamlandı" diye raporlanmaz.
 */
class ActionDispatcher(
    private val tasks: TaskManager,
    private val projects: ProjectManager,
    private val memory: MemoryService,
    private val automations: AutomationManager,
    private val security: SecurityManager,
    private val workspace: Workspace,
    private val commandRunner: CommandRunner,
    private val backup: BackupService,
    private val settingsProvider: () -> AppSettings,
    /** Görev talimatını modele çalıştırtır (gerçek model yanıtı döndürür). */
    private val runInstruction: suspend (String) -> String,
    private val exportData: () -> String,
    /** Dışa aktarım JSON'unu içe alır; eklenen öğe sayısını, geçersizse null döndürür. */
    private val importData: (String) -> Int?,
    private val model: LocalModelControl?,
) {

    suspend fun route(text: String, ctx: RouteContext = RouteContext()): RouteResult =
        when (val intent = IntentRouter.parse(text)) {
            Intent.Chat -> RouteResult.Chat()
            Intent.CodeChat -> RouteResult.Chat(
                "Kod isteklerinde tam ve çalışır kod ver; kodu ``` dil bloğu içinde göster; kısa açıklama ekle.",
            )

            is Intent.MemorySave -> memorySave(intent.content)
            Intent.MemoryList -> memoryList()
            is Intent.MemoryForget -> memoryForget(intent.query)
            Intent.MemoryClear -> memoryClear()

            is Intent.TaskCreate -> taskCreate(intent.instruction)
            Intent.TaskList -> taskList()
            Intent.TaskRunNext -> guarded { taskRunNext() }
            is Intent.TaskCancel -> taskCancel(intent.number)

            is Intent.ProjectCreate -> projectCreate(intent.name)
            Intent.ProjectList -> projectList()
            is Intent.ProjectStatusOf -> projectStatusOf(intent.name)
            is Intent.ProjectSetStatus -> projectSetStatus(intent.name, intent.status)
            is Intent.ProjectSetProgress -> projectSetProgress(intent.name, intent.percent)

            Intent.AutomationList -> automationList()
            is Intent.AutomationCreate -> automationCreate(intent.text)
            is Intent.AutomationToggle -> automationToggle(intent.name, intent.enabled)
            is Intent.AutomationDelete -> automationDelete(intent.name)

            Intent.SecurityStatus -> securityStatus()
            Intent.EmergencyStop -> emergencyStop()
            Intent.EmergencyResume -> emergencyResume()
            Intent.BackupCreate -> guarded { backupCreate() }
            is Intent.BackupRestore -> guarded { backupRestore(intent.file) }

            Intent.WorkspaceList -> workspaceList()
            is Intent.WorkspaceRead -> workspaceRead(intent.name)
            is Intent.WorkspaceWrite -> guarded { workspaceWrite(intent.name, intent.content) }
            is Intent.SaveCode -> guarded { saveCode(intent.name, ctx.lastModelReply) }
            is Intent.RunCommand -> guarded { runCommand(intent.commandLine) }

            Intent.ModelStatus -> reply(model?.statusText() ?: "Yerel model bileşeni bu sürümde yok.")
            Intent.ModelDownload -> guarded { modelDownload() }
            Intent.ModelDelete -> modelDelete()
        }

    // ---------------- yardımcılar ----------------

    private fun reply(t: String) = RouteResult.Reply(t)

    private inline fun guarded(block: () -> RouteResult): RouteResult =
        if (security.isStopped()) {
            reply("Acil durdurma etkin; bu işlem yapılmadı. Kaldırmak için \"acil durdurmayı kaldır\" yaz.")
        } else block()

    private fun confirm(description: String, risk: RiskLevel, action: suspend () -> String): RouteResult {
        val req = security.requestApproval(description, risk)
        return RouteResult.Confirm("$description\n\nOnaylıyor musun? (Evet / Hayır)", req.id, action)
    }

    private fun statusLabel(s: ProjectStatus) = when (s) {
        ProjectStatus.IDEA -> "fikir"
        ProjectStatus.ACTIVE -> "aktif"
        ProjectStatus.PAUSED -> "duraklatıldı"
        ProjectStatus.COMPLETED -> "tamamlandı"
        ProjectStatus.ARCHIVED -> "arşivlendi"
    }

    private fun taskLabel(s: TaskStatus) = when (s) {
        TaskStatus.QUEUED -> "bekliyor"
        TaskStatus.RUNNING -> "çalışıyor"
        TaskStatus.PAUSED -> "duraklatıldı"
        TaskStatus.COMPLETED -> "tamamlandı"
        TaskStatus.FAILED -> "başarısız"
        TaskStatus.CANCELLED -> "iptal edildi"
        TaskStatus.AWAITING_APPROVAL -> "onay bekliyor"
    }

    // ---------------- hafıza ----------------

    private fun memorySave(content: String): RouteResult {
        if (content.isBlank()) return reply("Neyi hatırlamam gerektiğini yazmadın.")
        if (!settingsProvider().memoryEnabled) {
            return reply("Hafıza kapalı olduğu için kaydetmedim. Ayarlar'dan açabilirsin.")
        }
        val conflicts = memory.detectContradictions(content)
        memory.add(content, "chat", "sohbet")
        val warn = if (conflicts.isNotEmpty()) "\nUyarı: önceki bir kayıtla çelişiyor olabilir: ${conflicts.first()}" else ""
        return reply("Hafızaya kaydedildi: \"$content\"$warn")
    }

    private fun memoryList(): RouteResult {
        if (!settingsProvider().memoryEnabled) return reply("Hafıza kapalı. Ayarlar'dan açabilirsin.")
        val all = memory.all()
        if (all.isEmpty()) return reply("Hafızada kayıt yok.")
        val lines = all.take(20).mapIndexed { i, m -> "${i + 1}. ${m.content}" }
        val more = if (all.size > 20) "\n…ve ${all.size - 20} kayıt daha." else ""
        return reply("Hafızadaki kayıtlar (${all.size}):\n" + lines.joinToString("\n") + more)
    }

    private fun memoryForget(query: String): RouteResult {
        if (!settingsProvider().memoryEnabled) return reply("Hafıza kapalı; silinecek bir şey yapılmadı.")
        val hits = memory.findToForget(query)
        if (hits.isEmpty()) return reply("\"$query\" ile eşleşen hafıza kaydı bulunamadı.")
        if (hits.size > 3) {
            return confirm("\"$query\" ile eşleşen ${hits.size} hafıza kaydı silinecek.", RiskLevel.MEDIUM) {
                hits.forEach { memory.delete(it.id) }
                "${hits.size} kayıt silindi."
            }
        }
        hits.forEach { memory.delete(it.id) }
        return reply("Unutuldu (silinen ${hits.size} kayıt):\n" + hits.joinToString("\n") { "- ${it.content}" })
    }

    private fun memoryClear(): RouteResult {
        val n = memory.all().size
        if (n == 0) return reply("Hafıza zaten boş.")
        return confirm("Hafızadaki TÜM kayıtlar ($n adet) kalıcı olarak silinecek.", RiskLevel.HIGH) {
            memory.clearAll()
            "Hafıza temizlendi ($n kayıt silindi)."
        }
    }

    // ---------------- görevler ----------------

    private suspend fun taskCreate(instruction: String): RouteResult {
        if (instruction.isBlank()) return reply("Görevin ne olduğunu yazmadın.")
        tasks.enqueue(title = instruction.take(60), description = instruction) { t -> runInstruction(t.description) }
        val n = tasks.all().size
        return reply(
            "Görev kuyruğa eklendi (toplam $n): \"${instruction.take(60)}\". Henüz ÇALIŞTIRILMADI; " +
                "çalıştırmak için \"görevi çalıştır\" yaz. Not: görevler yalnızca uygulama açıkken saklanır.",
        )
    }

    private suspend fun taskList(): RouteResult {
        val all = tasks.all()
        if (all.isEmpty()) return reply("Görev kuyruğu boş.")
        return reply(
            "Görevler (yalnızca uygulama açıkken saklanır):\n" +
                all.mapIndexed { i, t -> "${i + 1}. ${t.title} — ${taskLabel(t.status)}" }.joinToString("\n"),
        )
    }

    private suspend fun taskRunNext(): RouteResult {
        val t = tasks.runNext() ?: return reply("Çalıştırılacak bekleyen görev yok.")
        return when (t.status) {
            TaskStatus.COMPLETED -> reply("Görev tamamlandı: ${t.title}\n\nModel çıktısı:\n${t.result.orEmpty()}")
            else -> reply("Görev çalıştırılamadı: ${t.title}\nHata: ${t.error ?: "bilinmiyor"}")
        }
    }

    private suspend fun taskCancel(number: Int): RouteResult {
        val all = tasks.all()
        val t = all.getOrNull(number - 1) ?: return reply("$number numaralı görev yok.")
        tasks.cancel(t.id)
        return reply("Görev iptal edildi: ${t.title}")
    }

    // ---------------- projeler ----------------

    private fun findProject(name: String): Project? {
        val all = projects.all()
        return all.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: all.firstOrNull { it.name.contains(name, ignoreCase = true) }
    }

    private fun projectCreate(name: String): RouteResult {
        if (name.isBlank()) return reply("Proje adını yazmadın.")
        val p = projects.create(name.take(80))
        return reply("Proje oluşturuldu: ${p.name} (durum: ${statusLabel(p.status)}). Başlatmak için \"${p.name} projesini başlat\" yaz.")
    }

    private fun projectList(): RouteResult {
        val all = projects.all()
        if (all.isEmpty()) return reply("Henüz proje yok.")
        return reply(
            "Projeler:\n" + all.joinToString("\n") {
                "• ${it.name} — ${statusLabel(it.status)}, %${(it.progress * 100).toInt()}"
            },
        )
    }

    private fun projectStatusOf(name: String): RouteResult {
        val p = findProject(name) ?: return reply("\"$name\" adında proje bulunamadı.")
        val notes = if (p.notes.isEmpty()) "" else "\nNot sayısı: ${p.notes.size}"
        return reply("${p.name}: ${statusLabel(p.status)}, ilerleme %${(p.progress * 100).toInt()}$notes")
    }

    private fun projectSetStatus(name: String, status: ProjectStatus): RouteResult {
        val p = findProject(name) ?: return reply("\"$name\" adında proje bulunamadı.")
        projects.update(p.id, status = status)
        return reply("${p.name} projesinin durumu: ${statusLabel(status)}.")
    }

    private fun projectSetProgress(name: String, percent: Int): RouteResult {
        if (percent !in 0..100) return reply("İlerleme 0 ile 100 arasında olmalı.")
        val p = findProject(name) ?: return reply("\"$name\" adında proje bulunamadı.")
        projects.update(p.id, progress = percent / 100f)
        return reply("${p.name} projesinin ilerlemesi %$percent olarak kaydedildi.")
    }

    // ---------------- otomasyonlar ----------------

    private val automationNote =
        "Not: Otomasyonlar şu an yalnızca KAYDEDİLİR ve yönetilir; otomatik tetiklenip çalıştırılmaz."

    private fun automationList(): RouteResult {
        val all = automations.all()
        if (all.isEmpty()) return reply("Kayıtlı otomasyon yok.\n$automationNote")
        return reply(
            "Otomasyonlar:\n" + all.joinToString("\n") {
                "• ${it.name} — ${triggerLabel(it.trigger)} — ${if (it.enabled) "açık" else "kapalı"}"
            } + "\n$automationNote",
        )
    }

    private fun triggerLabel(t: TriggerType) = when (t) {
        TriggerType.SCHEDULED -> "zamanlanmış"
        TriggerType.ON_APP_OPEN -> "uygulama açılınca"
        TriggerType.ON_MESSAGE -> "her mesajda"
    }

    private fun automationCreate(text: String): RouteResult {
        val phrases = listOf(
            "uygulama açılınca" to TriggerType.ON_APP_OPEN,
            "uygulama açıldığında" to TriggerType.ON_APP_OPEN,
            "her mesajda" to TriggerType.ON_MESSAGE,
            "mesaj gelince" to TriggerType.ON_MESSAGE,
            "her gün" to TriggerType.SCHEDULED,
            "her sabah" to TriggerType.SCHEDULED,
            "her akşam" to TriggerType.SCHEDULED,
        )
        val lower = text.lowercase()
        val hit = phrases.firstOrNull { lower.contains(it.first) }
            ?: return reply(
                "Tetikleyici belirtmedin. Örnek: \"otomasyon ekle: uygulama açılınca günün özetini hazırla\" " +
                    "(tetikleyiciler: uygulama açılınca, her mesajda, her gün).",
            )
        val idx = lower.indexOf(hit.first)
        val action = (text.substring(0, idx) + text.substring(idx + hit.first.length))
            .trim(' ', ',', ':', '-').trim()
        if (action.isEmpty()) return reply("Otomasyonun ne yapacağını yazmadın.")
        val a = automations.create(action.take(40), hit.second, action)
        return reply("Otomasyon kaydedildi: ${a.name} (${triggerLabel(a.trigger)}).\n$automationNote")
    }

    private fun findAutomation(name: String) =
        automations.all().firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: automations.all().firstOrNull { it.name.contains(name, ignoreCase = true) }

    private fun automationToggle(name: String, enabled: Boolean): RouteResult {
        val a = findAutomation(name) ?: return reply("\"$name\" adında otomasyon bulunamadı.")
        automations.setEnabled(a.id, enabled)
        return reply("${a.name} otomasyonu ${if (enabled) "açıldı" else "kapatıldı"}.\n$automationNote")
    }

    private fun automationDelete(name: String): RouteResult {
        val a = findAutomation(name) ?: return reply("\"$name\" adında otomasyon bulunamadı.")
        return confirm("\"${a.name}\" otomasyonu silinecek.", RiskLevel.LOW) {
            automations.delete(a.id)
            "Otomasyon silindi: ${a.name}"
        }
    }

    // ---------------- güvenlik / yedek ----------------

    private fun securityStatus(): RouteResult {
        val log = security.log().take(5)
        val sb = StringBuilder()
        sb.append("Acil durdurma: ").append(if (security.isStopped()) "ETKİN" else "kapalı").append("\n")
        sb.append("Bekleyen onay: ").append(security.pending().size).append("\n")
        sb.append("Son kayıtlar (yalnızca bu oturum):")
        if (log.isEmpty()) sb.append("\n- kayıt yok")
        log.forEach { sb.append("\n- ").append(it.action).append(": ").append(it.detail) }
        return reply(sb.toString())
    }

    private fun emergencyStop(): RouteResult {
        security.emergencyStop()
        return reply(
            "Acil durdurma ETKİN. Komut çalıştırma, dosya yazma, görev çalıştırma, yedekleme ve model indirme engellendi. " +
                "Devam eden bir model yanıtını durdurmaz. Kaldırmak için \"acil durdurmayı kaldır\" yaz.",
        )
    }

    private fun emergencyResume(): RouteResult {
        if (!security.isStopped()) return reply("Acil durdurma zaten kapalı.")
        security.clearEmergencyStop()
        return reply("Acil durdurma kaldırıldı.")
    }

    private fun backupCreate(): RouteResult = RouteResult.NeedSecret(
        "Yedek için bir parola yaz (en az 6 karakter). Bu mesaj sohbete kaydedilmez ve modele gönderilmez. " +
            "Parolayı unutursan yedek açılamaz.",
    ) { pass ->
        if (pass.length < 6) {
            "Parola en az 6 karakter olmalı; yedek alınmadı. \"yedek al\" ile yeniden başla."
        } else {
            val encrypted = backup.backup(exportData(), pass)
            val name = "backups/yedek_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".nexora"
            workspace.writeFile(name, encrypted)
            "Şifreli yedek yazıldı: $name (${encrypted.length} karakter). İçerik: sohbetler ve hafıza (AES-GCM)."
        }
    }

    private fun backupRestore(file: String?): RouteResult {
        val backups = workspace.listFiles().filter { it.replace('\\', '/').startsWith("backups/") }.sortedDescending()
        val chosen = if (file != null) {
            backups.firstOrNull { it.endsWith(file) || it.contains(file) }
        } else backups.firstOrNull()
        if (chosen == null) {
            return reply(
                if (backups.isEmpty()) "Çalışma alanında yedek bulunamadı. Önce \"yedek al\" de."
                else "Yedek bulunamadı. Mevcut yedekler:\n" + backups.joinToString("\n"),
            )
        }
        return RouteResult.NeedSecret(
            "\"$chosen\" yedeğini geri yüklemek için parolayı yaz (sohbete kaydedilmez). " +
                "Veriler mevcut verilerle birleştirilir, hiçbir şey silinmez.",
        ) { pass ->
            val json = backup.restore(workspace.readFile(chosen), pass)
            if (json == null) {
                "Parola yanlış veya yedek bozuk; geri yükleme yapılmadı."
            } else {
                val count = importData(json)
                security.audit("backup_restore", chosen, RiskLevel.HIGH)
                if (count == null) "Yedek çözüldü ancak içeriği geçersiz; hiçbir şey yüklenmedi."
                else "Geri yüklendi: $count öğe eklendi (sohbet/hafıza)."
            }
        }
    }

    // ---------------- çalışma alanı / komut ----------------

    private fun workspaceList(): RouteResult {
        val files = workspace.listFiles()
        if (files.isEmpty()) return reply("Çalışma alanı boş.")
        return reply("Çalışma alanındaki dosyalar:\n" + files.take(50).joinToString("\n") { "- $it" })
    }

    private fun workspaceRead(name: String): RouteResult {
        if (SensitivePaths.isSensitive(name)) return reply("Hassas dosyalara erişim engellendi: $name")
        return try {
            if (!workspace.exists(name)) return reply("Dosya bulunamadı: $name")
            val text = workspace.readFile(name)
            val shown = if (text.length > 4000) text.take(4000) + "\n…[kesildi, toplam ${text.length} karakter]" else text
            reply("$name:\n$shown")
        } catch (e: Exception) {
            reply("Dosya okunamadı: ${e.message}")
        }
    }

    private fun workspaceWrite(name: String, content: String): RouteResult {
        if (SensitivePaths.isSensitive(name)) return reply("Hassas dosya adlarına yazılamaz: $name")
        val exists = runCatching { workspace.exists(name) }.getOrDefault(false)
        val extra = if (exists) " (mevcut dosyanın ÜZERİNE yazılacak)" else ""
        return confirm("\"$name\" dosyası çalışma alanına yazılacak: ${content.length} karakter$extra.", RiskLevel.MEDIUM) {
            workspace.writeFile(name, content)
            "Dosya yazıldı: $name"
        }
    }

    private fun saveCode(name: String, lastReply: String?): RouteResult {
        if (SensitivePaths.isSensitive(name)) return reply("Hassas dosya adlarına yazılamaz: $name")
        if (lastReply.isNullOrBlank()) return reply("Kaydedilecek bir model yanıtı yok. Önce kod iste.")
        val fenced = Regex("```[A-Za-z0-9+#_.-]*\\n([\\s\\S]*?)```").find(lastReply)?.groupValues?.get(1)
        val code = (fenced ?: lastReply).trimEnd() + "\n"
        val kind = if (fenced != null) "kod bloğu" else "yanıt metni (kod bloğu bulunamadı)"
        return confirm("Son model yanıtındaki $kind \"$name\" dosyasına yazılacak (${code.length} karakter).", RiskLevel.MEDIUM) {
            workspace.writeFile(name, code)
            "Kod kaydedildi: $name"
        }
    }

    private val shellMeta = setOf("|", ";", "&&", "||", ">", ">>", "<", "&", "`")

    private fun runCommand(line: String): RouteResult {
        val argv = IntentRouter.tokenize(line)
        if (argv.isEmpty()) return reply("Çalıştırılacak komutu yazmadın.")
        if (argv.any { it in shellMeta || it.contains("$(") }) {
            return reply("Kabuk yönlendirme/birleştirme (| ; && > < ``) desteklenmez; tek bir komut yaz.")
        }
        return confirm(
            "Çalışma alanında şu komut çalıştırılacak:\n  ${argv.joinToString(" ")}",
            RiskLevel.HIGH,
        ) {
            val res = commandRunner.run(java.io.File(workspace.rootPath()), argv, 30_000, requireConfirmation = true)
            buildString {
                append("Komut: ").append(argv.joinToString(" ")).append("\n")
                append("Çıkış kodu: ").append(res.exitCode).append(if (res.succeeded) " (başarılı)" else " (BAŞARISIZ)")
                if (res.stdout.isNotBlank()) append("\n--- çıktı ---\n").append(res.stdout.trimEnd().take(3000))
                if (res.stderr.isNotBlank()) append("\n--- hata ---\n").append(res.stderr.trimEnd().take(1500))
            }
        }
    }

    // ---------------- yerel model ----------------

    private fun modelDownload(): RouteResult {
        val m = model ?: return reply("Yerel model bileşeni bu sürümde yok.")
        return confirm(
            "Yerel yapay zekâ modeli internetten indirilecek (yaklaşık 1,6 GB; Wi-Fi önerilir, telefonda yer açar).",
            RiskLevel.MEDIUM,
        ) { m.startDownload() }
    }

    private fun modelDelete(): RouteResult {
        val m = model ?: return reply("Yerel model bileşeni bu sürümde yok.")
        return confirm("İndirilmiş yerel model dosyası silinecek.", RiskLevel.MEDIUM) { m.delete() }
    }
}
