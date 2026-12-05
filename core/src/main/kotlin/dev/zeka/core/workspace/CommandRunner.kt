package dev.zeka.core.workspace

import java.io.File
import java.io.InputStream
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

data class CommandResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
) {
    val succeeded: Boolean get() = exitCode == 0
}

/**
 * Komut politikası. Varsayılan liste, Android'de (toybox/toolbox) bulunması beklenen
 * temel dosya komutlarıdır. python/node/git/gradle gibi yorumlayıcı ve geliştirme araçları
 * telefonda bulunmadığı ve keyfi kod çalıştırabildiği için YOKTUR.
 * Bir komut listede olsa bile cihazda yoksa [ProcessCommandRunner] bunu açıkça bildirir.
 */
data class CommandPolicy(
    val allowedCommands: Set<String> = setOf(
        "ls", "cat", "echo", "pwd", "mkdir", "touch", "cp", "mv", "rm",
        "find", "grep", "head", "tail", "wc", "sort",
    ),
    val maxTimeoutMs: Long = 120_000,
    val maxOutputBytes: Long = 200_000,
    /**
     * Komutların çalışabileceği dizinler. BOŞ ise hiçbir komut çalışmaz
     * (güvenli varsayılan); çağıran taraf çalışma alanını açıkça vermelidir.
     */
    val allowedWorkDirs: Set<String> = emptySet(),
    /** Bu argümanlar başka program çalıştırabildiği için her zaman reddedilir. */
    val blockedArguments: Set<String> = setOf(
        "-exec", "-execdir", "-ok", "-okdir", "-delete",
        "--to-command", "--use-compress-program", "--checkpoint-action",
    ),
)

interface CommandRunner {
    /**
     * [userConfirmed] true değilse HİÇBİR komut çalışmaz: onay, çağıran arayüzün
     * değil çalıştırıcının kendi kuralıdır.
     */
    suspend fun run(
        workDir: File,
        command: List<String>,
        timeoutMs: Long = 30_000,
        userConfirmed: Boolean = false,
    ): CommandResult
}

class ProcessCommandRunner(
    private val policy: CommandPolicy = CommandPolicy(),
    /** Test edilebilirlik için: komut adını çalıştırılabilir dosya yoluna çözer. */
    private val executableResolver: (String) -> File? = { name -> defaultResolve(name) },
) : CommandRunner {

    // Not: override eden fonksiyonlar varsayılan parametre değeri belirtemez.
    override suspend fun run(
        workDir: File,
        command: List<String>,
        timeoutMs: Long,
        userConfirmed: Boolean,
    ): CommandResult {
        val head = command.firstOrNull() ?: return CommandResult(-1, "", "Boş komut")
        if (!userConfirmed) {
            return CommandResult(-1, "", "Kullanıcı onayı olmadan komut çalıştırılmaz.")
        }
        if (head.contains('/') || head.contains('\\')) {
            return CommandResult(-1, "", "Komut yolu belirtilemez; yalnızca komut adı kullanılabilir: $head")
        }
        if (head !in policy.allowedCommands) {
            return CommandResult(-1, "", "İzin verilmeyen komut: $head")
        }

        val allowedRoots = policy.allowedWorkDirs.map { canonical(File(it)) }
        if (allowedRoots.isEmpty()) {
            return CommandResult(-1, "", "İzinli çalışma dizini tanımlı değil; komut çalıştırılmadı.")
        }
        val canonicalWorkDir = canonical(workDir)
        if (!isInside(canonicalWorkDir, allowedRoots)) {
            return CommandResult(-1, "", "Çalışma alanı dışında komut çalıştırılamaz.")
        }

        for (arg in command.drop(1)) {
            if (arg in policy.blockedArguments) {
                return CommandResult(-1, "", "Güvenlik nedeniyle engellenen argüman: $arg")
            }
            if (isSensitive(arg)) {
                return CommandResult(-1, "", "Hassas dosyaya erişim engellendi: $arg")
            }
            if (escapesWorkspace(arg, canonicalWorkDir, allowedRoots)) {
                return CommandResult(-1, "", "Çalışma alanı dışına erişim engellendi: $arg")
            }
        }

        val executable = executableResolver(head)
            ?: return CommandResult(127, "", "\"$head\" komutu bu cihazda bulunamadı (Android'de her komut yoktur).")

        val effectiveTimeout = minOf(timeoutMs, policy.maxTimeoutMs)
        return try {
            val process = ProcessBuilder(listOf(executable.absolutePath) + command.drop(1))
                .directory(canonicalWorkDir)
                .start()
            process.outputStream.close()
            val outFuture = CompletableFuture.supplyAsync { readLimited(process.inputStream) }
            val errFuture = CompletableFuture.supplyAsync { readLimited(process.errorStream) }
            val finished = process.waitFor(effectiveTimeout, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                val partial = runCatching { outFuture.get(1, TimeUnit.SECONDS) }.getOrDefault("")
                return CommandResult(124, partial, "Zaman aşımı (${effectiveTimeout / 1000} sn); komut durduruldu.")
            }
            val out = runCatching { outFuture.get(2, TimeUnit.SECONDS) }.getOrDefault("")
            val err = runCatching { errFuture.get(2, TimeUnit.SECONDS) }.getOrDefault("")
            CommandResult(process.exitValue(), out, err)
        } catch (e: Exception) {
            CommandResult(-1, "", "Komut başlatılamadı: ${e.message}")
        }
    }

    /** En fazla [CommandPolicy.maxOutputBytes] bayt tutar, fazlasını okuyup atar (bellek şişmez). */
    private fun readLimited(stream: InputStream): String {
        val limit = policy.maxOutputBytes.toInt()
        val buffer = ByteArray(8192)
        val kept = java.io.ByteArrayOutputStream()
        var truncated = false
        stream.use { s ->
            while (true) {
                val n = s.read(buffer)
                if (n < 0) break
                val room = limit - kept.size()
                if (room > 0) kept.write(buffer, 0, minOf(n, room)) else truncated = true
                if (n > room) truncated = true
            }
        }
        val text = kept.toString(Charsets.UTF_8.name())
        return if (truncated) "$text\n…[çıktı ${limit} bayttan sonra kesildi]" else text
    }

    private fun canonical(f: File): File = runCatching { f.canonicalFile }.getOrElse { f.absoluteFile }

    private fun isInside(target: File, roots: List<File>): Boolean =
        roots.any { target.path == it.path || target.path.startsWith(it.path + File.separator) }

    /**
     * Yol gibi görünen veya var olan bir dosyaya işaret eden argüman, izinli dizinlerin
     * dışına çözülüyorsa (".." , mutlak yol, "~", sembolik bağlantı) true döner.
     */
    private fun escapesWorkspace(arg: String, workDir: File, roots: List<File>): Boolean {
        val value = if (arg.startsWith("-")) arg.substringAfter('=', "") else arg
        if (value.isEmpty()) return false
        if (value.startsWith("~")) return true
        val looksLikePath = value.startsWith("/") || value.split('/', '\\').any { it == ".." }
        val target = if (value.startsWith("/")) File(value) else File(workDir, value)
        if (!looksLikePath && !target.exists()) return false
        return !isInside(canonical(target), roots)
    }

    private fun isSensitive(arg: String): Boolean = SensitivePaths.isSensitive(arg)

    companion object {
        /** PATH (ve Android/Linux standart dizinleri) içinde çalıştırılabilir dosyayı arar. */
        fun defaultResolve(name: String): File? {
            val dirs = (System.getenv("PATH") ?: "").split(File.pathSeparator).filter { it.isNotBlank() } +
                listOf("/system/bin", "/system/xbin", "/bin", "/usr/bin")
            return dirs.distinct().map { File(it, name) }.firstOrNull { it.isFile && it.canExecute() }
        }
    }
}
