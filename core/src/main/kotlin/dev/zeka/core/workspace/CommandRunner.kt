package dev.zeka.core.workspace

import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class CommandResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
) {
    val succeeded: Boolean get() = exitCode == 0
}

data class CommandPolicy(
    val allowedCommands: Set<String> = setOf(
        "gradle", "./gradlew",
        "git", "ls", "pwd", "cat", "echo", "mkdir", "rm", "cp", "mv",
        "chmod", "find", "grep", "sed", "awk", "tar", "zip", "unzip",
    ),
    val maxTimeoutMs: Long = 300_000,
    val maxOutputBytes: Long = 1_000_000,
    val requireConfirmationFor: Set<String> = setOf(
        "rm", "chmod", "chown", "sudo", "mkfs", "dd", "format"
    ),
    val allowedWorkDirs: Set<String> = emptySet(),
)

interface CommandRunner {
    suspend fun run(
        workDir: File,
        command: List<String>,
        timeoutMs: Long = 120_000,
        requireConfirmation: Boolean = false,
    ): CommandResult
}

class ProcessCommandRunner(
    private val policy: CommandPolicy = CommandPolicy(),
) : CommandRunner {

    private fun failure(message: String) = CommandResult(-1, "", message)

    private fun canonical(file: File): String =
        runCatching { file.canonicalPath }.getOrElse { file.absolutePath }

    private fun isInside(path: String, root: String): Boolean =
        path == root || path.startsWith(root.trimEnd(File.separatorChar) + File.separator)

    private fun validateArguments(workDir: File, args: List<String>): String? {
        val blockedArguments = setOf(
            "-exec", "-execdir", "-delete", "--no-preserve-root",
            "&&", "||", ";", "|", ">", ">>", "<"
        )

        for (arg in args) {
            if (arg in blockedArguments) {
                return "Tehlikeli komut argümanı engellendi: $arg"
            }

            if (arg.startsWith("-") && !arg.contains("=")) continue

            if (SensitivePaths.isSensitive(arg)) {
                return "Hassas dosyaya erişim engellendi: $arg"
            }

            val candidate = if (arg.startsWith("-") && arg.contains("=")) {
                arg.substringAfter("=")
            } else {
                arg
            }

            val pathLike = candidate.startsWith("/") ||
                candidate.startsWith("./") ||
                candidate.startsWith("../") ||
                candidate == "." ||
                candidate == ".." ||
                candidate.contains("/") ||
                candidate.contains("\\")

            if (pathLike) {
                val target = canonical(
                    if (File(candidate).isAbsolute) File(candidate)
                    else File(workDir, candidate)
                )
                val root = canonical(workDir)

                if (!isInside(target, root)) {
                    return "Çalışma alanı dışına erişim engellendi: $arg"
                }
            }
        }

        return null
    }

    override suspend fun run(
        workDir: File,
        command: List<String>,
        timeoutMs: Long,
        requireConfirmation: Boolean,
    ): CommandResult {
        val commandHead = command.firstOrNull()
            ?: return failure("Boş komut")

        if (commandHead !in policy.allowedCommands) {
            return failure("İzin verilmeyen komut: $commandHead")
        }

        if (!requireConfirmation) {
            return failure("Komutu çalıştırmak için kullanıcı onayı gerekiyor")
        }

        if (commandHead in policy.requireConfirmationFor && !requireConfirmation) {
            return failure("Kullanıcı onayı gerekiyor: $commandHead")
        }

        if (policy.allowedWorkDirs.isEmpty()) {
            return failure("İzinli çalışma dizini yapılandırılmamış")
        }

        if (!workDir.exists() || !workDir.isDirectory) {
            return failure("Çalışma dizini bulunamadı veya geçersiz")
        }

        val canonicalWorkDir = canonical(workDir)
        val allowedRoots = policy.allowedWorkDirs.map {
            canonical(File(it))
        }

        if (allowedRoots.none { isInside(canonicalWorkDir, it) }) {
            return failure("Çalışma dizini izinli kökün dışında: $canonicalWorkDir")
        }

        val argumentError = validateArguments(workDir, command.drop(1))
        if (argumentError != null) return failure(argumentError)

        val effectiveTimeout = timeoutMs
            .coerceAtLeast(1)
            .coerceAtMost(policy.maxTimeoutMs.coerceAtLeast(1))

        return try {
            val process = ProcessBuilder(command)
                .directory(workDir)
                .redirectErrorStream(false)
                .start()

            val outFuture = java.util.concurrent.CompletableFuture.supplyAsync {
                process.inputStream.bufferedReader().use { it.readText() }
            }
            val errFuture = java.util.concurrent.CompletableFuture.supplyAsync {
                process.errorStream.bufferedReader().use { it.readText() }
            }

            val finished = process.waitFor(effectiveTimeout, TimeUnit.MILLISECONDS)

            if (!finished) {
                process.destroyForcibly()
                process.waitFor(1, TimeUnit.SECONDS)
                return CommandResult(
                    124,
                    runCatching { outFuture.get(1, TimeUnit.SECONDS) }.getOrDefault(""),
                    "Zaman aşımı"
                )
            }

            val out = outFuture.get(2, TimeUnit.SECONDS)
            val err = errFuture.get(2, TimeUnit.SECONDS)
            val limit = policy.maxOutputBytes
                .coerceAtLeast(0)
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()

            CommandResult(
                process.exitValue(),
                out.take(limit),
                err.take(limit),
            )
        } catch (e: IOException) {
            if (e.message.orEmpty().contains("error=2") ||
                e.message.orEmpty().contains("No such file")) {
                CommandResult(127, "", "Komut bulunamadı: $commandHead")
            } else {
                failure("Komut başlatılamadı: ${e.message}")
            }
        } catch (e: Exception) {
            failure("Komut çalıştırma hatası: ${e.message}")
        }
    }
}
