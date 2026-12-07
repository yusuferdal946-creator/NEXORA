package dev.zeka.core.workspace

import java.io.File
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
        "kotlinc", "kotlin", "javac", "java", "gradle", "./gradlew",
        "python", "python3", "node", "npm", "npx", "tsc", "dart", "flutter",
        "git", "ls", "pwd", "cat", "echo", "mkdir", "rm", "cp", "mv",
        "chmod", "find", "grep", "sed", "awk", "tar", "zip", "unzip",
    ),
    val maxTimeoutMs: Long = 300_000,
    val maxOutputBytes: Long = 1_000_000,
    val requireConfirmationFor: Set<String> = setOf("rm", "chmod", "chown", "sudo", "mkfs", "dd", "format"),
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
    override suspend fun run(
        workDir: File,
        command: List<String>,
        timeoutMs: Long = 120_000,
        requireConfirmation: Boolean = false,
    ): CommandResult {
        val commandHead = command.firstOrNull() ?: return CommandResult(-1, "", "Boş komut")
        if (commandHead !in policy.allowedCommands) return CommandResult(-1, "", "İzin verilmeyen komut: $commandHead")
        val effectiveTimeout = minOf(timeoutMs, policy.maxTimeoutMs)
        if (requireConfirmation && commandHead in policy.requireConfirmationFor) {
            return CommandResult(-1, "", "Kullanıcı onayı gerekiyor: $commandHead")
        }
        val canonicalWorkDir = runCatching { workDir.canonicalPath }.getOrElse { workDir.absolutePath }
        if (policy.allowedWorkDirs.isNotEmpty() && canonicalWorkDir !in policy.allowedWorkDirs) {
            return CommandResult(-1, "", "Çalışma alanı izni yok: $canonicalWorkDir")
        }
        return try {
            val process = ProcessBuilder(command).directory(workDir).redirectErrorStream(false).start()
            val outFuture = java.util.concurrent.CompletableFuture.supplyAsync { process.inputStream.bufferedReader().readText() }
            val errFuture = java.util.concurrent.CompletableFuture.supplyAsync { process.errorStream.bufferedReader().readText() }
            val finished = process.waitFor(effectiveTimeout, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                return CommandResult(124, outFuture.get(1, TimeUnit.SECONDS), "Zaman aşımı")
            }
            val out = outFuture.get(1, TimeUnit.SECONDS)
            val err = errFuture.get(1, TimeUnit.SECONDS)
            CommandResult(
                process.exitValue(),
                if (out.length > policy.maxOutputBytes) out.substring(0, policy.maxOutputBytes.toInt()) else out,
                if (err.length > policy.maxOutputBytes) err.substring(0, policy.maxOutputBytes.toInt()) else err,
            )
        } catch (e: Exception) {
            CommandResult(-1, "", "Komut başlatılamadı: ${e.message}")
        }
    }
}
