package dev.zeka.core.workspace

import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * Güvenli yazılım geliştirme çalışma alanı. Tüm dosya işlemleri bir kök
 * dizinle sınırlandırılır; yol dışına çıkma girişimleri (path traversal)
 * engellenir. Ajanlar kod yazma, dosya oluşturma ve test çalıştırma gibi
 * işlemleri yalnızca bu alan içinde yapabilir.
 */
class Workspace(private val root: File) {

    init {
        root.mkdirs()
    }

    /** Kök dizinin kanonik yolu (sembolik bağlantılar çözülmüş). */
    fun rootPath(): String = runCatching { root.canonicalPath }.getOrElse { root.absolutePath }

    /** Göreli yolu kök dizine çözer; kök dışına çıkmayı reddeder. */
    fun resolve(relative: String): File {
        require(!relative.contains("..")) {
            "Güvenlik: yol traversal girişimi engellendi: $relative"
        }
        val target = File(root, relative)
        val rootCanonical = root.canonicalPath
        val targetCanonical = runCatching { target.canonicalPath }.getOrElse { target.absolutePath }
        require(targetCanonical.startsWith(rootCanonical + File.separator) || targetCanonical == rootCanonical) {
            "Güvenlik: çalışma alanı dışına erişim engellendi: $relative"
        }
        // Sembolik bağlantı kontrolü: kök dışına işaret eden sembolik bağlantıları engelle
        val targetPath: Path = target.toPath()
        if (Files.isSymbolicLink(targetPath)) {
            val real = targetPath.toRealPath(java.nio.file.LinkOption.NOFOLLOW_LINKS)
            require(real.toString() == rootCanonical || real.toString().startsWith(rootCanonical + File.separator)) {
                "Güvenlik: sembolik bağlantı çalışma alanı dışına işaret ediyor: $relative"
            }
        }
        return target
    }

    fun exists(relative: String): Boolean = resolve(relative).exists()

    fun writeFile(relative: String, content: String) {
        val f = resolve(relative)
        f.parentFile?.mkdirs()
        f.writeText(content)
    }

    fun readFile(relative: String): String = resolve(relative).readText()

    fun listFiles(): List<String> =
        root.walkTopDown().filter { it.isFile }.map { it.relativeTo(root).path }.sorted().toList()

    fun deleteFile(relative: String): Boolean = resolve(relative).delete()

    fun sizeBytes(): Long = root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}
