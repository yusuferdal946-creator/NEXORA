package dev.zeka.app.model

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import dev.zeka.core.chat.ChatMessage
import dev.zeka.core.intent.LocalModelControl
import dev.zeka.core.llm.ChatTemplate
import dev.zeka.core.llm.LlmErrors
import dev.zeka.core.llm.LlmOptions
import dev.zeka.core.llm.LlmProvider
import dev.zeka.core.llm.LlmUserException
import dev.zeka.core.llm.LocalModelException
import dev.zeka.core.settings.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Yerel modelin görünür durumu (arayüz bunu okur). */
sealed interface ModelState {
    object Missing : ModelState
    data class Downloading(val done: Long, val total: Long) : ModelState
    object Ready : ModelState
    object Loading : ModelState
    object Loaded : ModelState
    data class Failed(val message: String) : ModelState
}

/**
 * Cihaz üstü model: indirme (devam ettirilebilir), dosyadan içe aktarma, silme, yükleme ve çıkarım.
 * Çıkarım motoru: Google MediaPipe LLM Inference (tasks-genai), CPU arka ucu, internet gerekmez.
 * Model dosyası APK içinde DEĞİLDİR; uygulama deposundaki "models" klasörüne indirilir.
 */
class LocalModelManager(
    context: Context,
    private val settingsProvider: () -> AppSettings,
) : LocalModelControl {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("nexora_model", Context.MODE_PRIVATE)
    private val modelsDir = File(appContext.filesDir, "models").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var engine: LlmInference? = null
    private var downloadJob: Job? = null

    var state: ModelState by mutableStateOf(if (activeFile() != null) ModelState.Ready else ModelState.Missing)
        private set

    fun effectiveUrl(): String = settingsProvider().localModelUrl.trim().ifEmpty { DEFAULT_URL }

    fun activeFile(): File? =
        prefs.getString("active", null)?.let { File(modelsDir, it) }?.takeIf { it.isFile && it.length() > MIN_BYTES }

    // ---------------- durum metni ----------------

    override fun statusText(): String {
        val file = activeFile()
        val head = when (val s = state) {
            ModelState.Missing -> "Yerel model indirilmemiş."
            is ModelState.Downloading -> "İndiriliyor: " + progress(s.done, s.total)
            ModelState.Ready -> "Model indirildi, henüz belleğe yüklenmedi (ilk mesajda yüklenir)."
            ModelState.Loading -> "Model belleğe yükleniyor…"
            ModelState.Loaded -> "Model yüklü ve kullanıma hazır."
            is ModelState.Failed -> "Hata: ${s.message}"
        }
        val detail = if (file != null) "\nDosya: ${file.name} (${mb(file.length())} MB)" else ""
        return head + detail + "\nÇalışma: cihazın işlemcisinde (CPU), internet gerekmez. " +
            "Hız ve kararlılık bu telefonda henüz ölçülmedi."
    }

    private fun mb(bytes: Long) = bytes / (1024 * 1024)

    private fun progress(done: Long, total: Long): String =
        if (total > 0) "${mb(done)} / ${mb(total)} MB (%${(done * 100 / total).toInt()})" else "${mb(done)} MB"

    // ---------------- indirme ----------------

    override suspend fun startDownload(): String {
        if (state is ModelState.Downloading) return "İndirme zaten sürüyor."
        val url = effectiveUrl()
        if (!url.startsWith("https://", ignoreCase = true)) return "Model adresi HTTPS olmalı: $url"
        val fileName = fileNameOf(url)
            ?: return "Model adresi .task veya .bin ile bitmeli (MediaPipe biçimi): $url"
        downloadJob = scope.launch {
            try {
                download(url, fileName)
            } catch (e: CancellationException) {
                state = if (activeFile() != null) ModelState.Ready else ModelState.Missing
                throw e
            } catch (e: Throwable) {
                state = ModelState.Failed(LlmErrors.describe("local", e).message ?: "İndirme başarısız.")
            }
        }
        return "İndirme başlatıldı. İlerlemeyi Ayarlar → Yerel Model bölümünden veya \"model durumu\" yazarak izle. " +
            "Uygulama kapanırsa durur; \"modeli indir\" dersen kaldığı yerden devam eder."
    }

    fun cancelDownload() {
        downloadJob?.cancel()
    }

    private suspend fun download(url: String, fileName: String) {
        val part = File(modelsDir, "$fileName.part")
        val existing = if (part.exists()) part.length() else 0L
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.instanceFollowRedirects = true
            if (existing > 0) conn.setRequestProperty("Range", "bytes=$existing-")
            val code = conn.responseCode
            if (code != 200 && code != 206) {
                val hint = when (code) {
                    401, 403 -> "Bu model erişim izni/giriş gerektiriyor (kısıtlı model)."
                    404 -> "Adres bulunamadı; model adresi değişmiş olabilir."
                    else -> "Beklenmeyen yanıt."
                }
                throw LlmUserException("Model sunucusu HTTP $code döndürdü. $hint")
            }
            val resumed = code == 206
            val startAt = if (resumed) existing else 0L
            val remaining = conn.contentLengthLong
            val total = if (remaining > 0) startAt + remaining else -1L

            if (total > 0) {
                val need = (total - startAt) + SPACE_MARGIN
                val free = StatFs(modelsDir.path).availableBytes
                if (free < need) {
                    throw LlmUserException(
                        "Yetersiz depolama: yaklaşık ${mb(need)} MB gerekli, ${mb(free)} MB boş. Yer açıp tekrar dene.",
                    )
                }
            }

            state = ModelState.Downloading(startAt, total)
            var done = startAt
            var lastReport = startAt
            conn.inputStream.use { input ->
                FileOutputStream(part, resumed).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        if (done - lastReport >= 1_048_576) {
                            lastReport = done
                            state = ModelState.Downloading(done, total)
                        }
                    }
                }
            }
            if (total > 0 && part.length() != total) {
                throw LlmUserException("İndirme eksik kaldı (${mb(part.length())}/${mb(total)} MB). Tekrar dene; kaldığı yerden devam eder.")
            }
            activate(part, fileName)
        } finally {
            conn.disconnect()
        }
    }

    /** .part dosyasını nihai ada taşır ve etkin model yapar. */
    private suspend fun activate(part: File, fileName: String) {
        mutex.withLock {
            engine?.close()
            engine = null
            val target = File(modelsDir, fileName)
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) throw LlmUserException("Model dosyası yerleştirilemedi.")
            val old = prefs.getString("active", null)
            prefs.edit().putString("active", fileName).apply()
            if (old != null && old != fileName) File(modelsDir, old).delete()
        }
        state = ModelState.Ready
    }

    // ---------------- dosyadan içe aktarma ----------------

    /** Kullanıcının seçtiği .task/.bin model dosyasını uygulama deposuna kopyalar. */
    suspend fun importFromUri(uri: Uri): String = withContext(Dispatchers.IO) {
        if (state is ModelState.Downloading) return@withContext "İndirme sürerken içe aktarma yapılamaz."
        var name: String? = null
        var size = -1L
        appContext.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val si = c.getColumnIndex(OpenableColumns.SIZE)
                if (ni >= 0) name = c.getString(ni)
                if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
            }
        }
        val fileName = sanitize(name ?: "")
        if (!(fileName.endsWith(".task") || fileName.endsWith(".bin"))) {
            return@withContext "Desteklenmeyen dosya: yalnızca MediaPipe biçimi (.task / .bin) içe aktarılabilir."
        }
        if (size > 0) {
            val free = StatFs(modelsDir.path).availableBytes
            if (free < size + SPACE_MARGIN) {
                return@withContext "Yetersiz depolama: ${mb(size + SPACE_MARGIN)} MB gerekli, ${mb(free)} MB boş."
            }
        }
        val part = File(modelsDir, "$fileName.part")
        try {
            state = ModelState.Downloading(0, size)
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(part, false).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    var last = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        if (done - last >= 1_048_576) {
                            last = done
                            state = ModelState.Downloading(done, size)
                        }
                    }
                }
            } ?: throw LlmUserException("Dosya okunamadı.")
            activate(part, fileName)
            "Model içe aktarıldı: $fileName (${mb(File(modelsDir, fileName).length())} MB)."
        } catch (e: Throwable) {
            part.delete()
            state = if (activeFile() != null) ModelState.Ready else ModelState.Missing
            "İçe aktarma başarısız: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    // ---------------- silme ----------------

    override fun delete(): String {
        downloadJob?.cancel()
        state = ModelState.Missing
        scope.launch {
            mutex.withLock {
                engine?.close()
                engine = null
                modelsDir.listFiles()?.forEach { it.delete() }
                prefs.edit().remove("active").apply()
            }
        }
        return "Yerel model dosyası siliniyor; depolama alanı boşaltılacak."
    }

    // ---------------- yükleme + çıkarım ----------------

    /** Sohbet geçmişi ve sistem istemi modelin şablonuyla tek istem metnine çevrilip çalıştırılır. */
    suspend fun generate(messages: List<ChatMessage>, options: LlmOptions): String = mutex.withLock {
        val file = activeFile() ?: throw LocalModelException(MISSING_MESSAGE)
        val llm = engine ?: load(file)
        val prompt = ChatTemplate.forFileName(file.name).format(messages, MAX_PROMPT_CHARS)
        try {
            val raw = withContext(Dispatchers.Default) { llm.generateResponse(prompt) }
            ChatTemplate.cleanOutput(raw)
        } catch (e: OutOfMemoryError) {
            unloadLocked()
            throw LocalModelException("Bellek yetersiz: yanıt üretilemedi. Diğer uygulamaları kapatıp tekrar dene.", e)
        } catch (e: Exception) {
            unloadLocked()
            throw LocalModelException(
                "Yerel model yanıt üretemedi: ${e.message ?: e.javaClass.simpleName}. " +
                    "Konuşma çok uzunsa yeni bir sohbet başlat.",
                e,
            )
        }
    }

    private suspend fun load(file: File): LlmInference {
        checkMemory(file)
        state = ModelState.Loading
        return try {
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(file.absolutePath)
                .setMaxTokens(MAX_TOKENS)
                .setPreferredBackend(LlmInference.Backend.CPU)
                .build()
            val created = withContext(Dispatchers.Default) { LlmInference.createFromOptions(appContext, options) }
            engine = created
            state = ModelState.Loaded
            created
        } catch (e: OutOfMemoryError) {
            state = ModelState.Failed("Bellek yetersiz")
            throw LocalModelException("Bellek yetersiz: model yüklenemedi. Diğer uygulamaları kapatıp tekrar dene.", e)
        } catch (e: Throwable) {
            val msg = "Model yüklenemedi: ${e.message ?: e.javaClass.simpleName}. " +
                "Dosya bozuk veya bu uygulamayla uyumsuz olabilir; modeli silip yeniden indir."
            state = ModelState.Failed(msg)
            throw LocalModelException(msg, e)
        }
    }

    private fun unloadLocked() {
        runCatching { engine?.close() }
        engine = null
        if (activeFile() != null) state = ModelState.Ready
    }

    private fun checkMemory(file: File) {
        val info = ActivityManager.MemoryInfo()
        (appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        val need = (file.length() * 1.25).toLong()
        if (info.availMem < need) {
            val msg = "Bellek yetersiz: yaklaşık ${mb(need)} MB gerekli, ${mb(info.availMem)} MB kullanılabilir. " +
                "Arka plandaki uygulamaları kapatıp tekrar dene."
            state = ModelState.Failed(msg)
            throw LocalModelException(msg)
        }
    }

    // ---------------- yardımcılar ----------------

    private fun sanitize(name: String) = name.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun fileNameOf(url: String): String? {
        val last = runCatching { URL(url).path.substringAfterLast('/') }.getOrDefault("")
        val clean = sanitize(last)
        return if (clean.endsWith(".task") || clean.endsWith(".bin")) clean else null
    }

    companion object {
        /** Apache-2.0, kısıtsız (gated değil), MediaPipe uyumlu; ~1,6 GB. */
        const val DEFAULT_URL =
            "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/" +
                "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.task"
        const val MISSING_MESSAGE =
            "Yerel model henüz indirilmemiş. Ayarlar → Yerel Model bölümünden indir ya da sohbete " +
                "\"modeli indir\" yaz. (İnternetsiz sohbet için model bir kez indirilmelidir.)"
        private const val MIN_BYTES = 1_000_000L
        private const val SPACE_MARGIN = 300L * 1024 * 1024
        private const val MAX_TOKENS = 3072
        private const val MAX_PROMPT_CHARS = 4500
    }
}

/** [LlmProvider] arayüzünü cihaz üstü modele bağlar. */
class LocalModelProvider(private val manager: LocalModelManager) : LlmProvider {
    override val id: String = "local"
    override val displayName: String = "Yerel model (cihazda)"
    override val isLocal: Boolean = true

    override suspend fun generate(messages: List<ChatMessage>, options: LlmOptions): String =
        manager.generate(messages, options)
}
