package app.podiumpodcasts.podium.api.transcription

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.JsonReader
import app.podiumpodcasts.podium.api.rss.EpisodeExtrasRepository
import app.podiumpodcasts.podium.api.rss.PodcastChapter
import app.podiumpodcasts.podium.api.rss.TranscriptCue
import app.podiumpodcasts.podium.api.rss.TranscriptWord
import app.podiumpodcasts.podium.utils.sha256
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.contentLength
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipInputStream

@Serializable
data class StoredTranscriptWord(
    val w: String,
    val s: Long,
    val e: Long,
    val c: Float = 1f
)

@Serializable
data class StoredTranscriptCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<StoredTranscriptWord> = emptyList()
)

@Serializable
data class StoredChapter(
    val startMs: Long,
    val title: String
)

@Serializable
data class StoredLocalTranscript(
    val episodeId: String,
    val modelId: String,
    val createdAtMs: Long,
    val cues: List<StoredTranscriptCue>,
    val chapters: List<StoredChapter>
) {
    fun toTranscriptCues(): List<TranscriptCue> = cues.map { cue ->
        TranscriptCue(
            startMs = cue.startMs,
            endMs = cue.endMs,
            text = cue.text,
            words = cue.words.map { word ->
                TranscriptWord(
                    word = word.w,
                    startMs = word.s,
                    endMs = word.e,
                    confidence = word.c
                )
            }
        )
    }

    fun toPodcastChapters(): List<PodcastChapter> = chapters.map {
        PodcastChapter(startMs = it.startMs, title = it.title)
    }
}

/** A transcript file on the phone, without its text. */
data class SavedTranscript(
    val episodeId: String,
    val createdAtMs: Long
)

/**
 * Manages:
 * 1. Atomic local persistence of word-synced transcripts & logical chapters in `noBackupFilesDir/transcripts/`.
 * 2. On-demand download, zip-slip-safe extraction, size inspection, and deletion of the Vosk English speech model (~41 MB).
 * 3. Reactive [StateFlow] status per episode + global store version counter for instant UI updates.
 */
object LocalTranscriptStore {

    const val MODEL_ID = "vosk-model-small-en-us-0.15"
    const val MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
    const val MODEL_APPROX_MB = 41f

    internal val transcriptionMutex = Mutex()
    private val modelMutex = Mutex()

    private val json by lazy {
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = false
        }
    }

    private val statuses = TranscriptionStatusRegistry()
    val states: StateFlow<Map<String, LocalTranscriptionState>> = statuses.states

    private val _modelDownloadProgress = MutableStateFlow<Float?>(null)
    val modelDownloadProgress: StateFlow<Float?> = _modelDownloadProgress.asStateFlow()

    private val _storeVersion = MutableStateFlow(0)
    val storeVersion: StateFlow<Int> = _storeVersion.asStateFlow()

    fun updateState(episodeId: String, state: LocalTranscriptionState) {
        statuses.updateState(episodeId, state)
    }

    fun clearState(episodeId: String) {
        statuses.clearState(episodeId)
    }

    fun getTranscriptsDir(context: Context): File =
        File(context.noBackupFilesDir, "transcripts").apply { mkdirs() }

    fun getModelDir(context: Context): File =
        File(File(context.noBackupFilesDir, "asr_models"), MODEL_ID)

    fun isModelInstalled(context: Context): Boolean {
        val dir = getModelDir(context)
        return File(dir, ".ready").isFile && File(dir, "am/final.mdl").isFile && File(dir, "conf/model.conf").isFile
    }

    fun getModelSizeBytes(context: Context): Long {
        val dir = getModelDir(context)
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun deleteModel(context: Context): Boolean = withContext(Dispatchers.IO) {
        // Recognition must be finished before removing files that Vosk may still use.
        transcriptionMutex.withLock {
            modelMutex.withLock {
                val dir = getModelDir(context)
                val ok = if (dir.exists()) dir.deleteRecursively() else true
                _storeVersion.update { it + 1 }
                ok
            }
        }
    }

    fun transcriptFile(context: Context, episodeId: String): File =
        File(getTranscriptsDir(context), "${episodeId.sha256()}.json")

    fun hasLocalTranscript(context: Context, episodeId: String): Boolean =
        transcriptFile(context, episodeId).exists()

    fun loadLocalTranscript(context: Context, episodeId: String): StoredLocalTranscript? {
        val file = transcriptFile(context, episodeId)
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString<StoredLocalTranscript>(file.readText())
        }.getOrNull()
    }

    fun saveLocalTranscript(context: Context, transcript: StoredLocalTranscript) {
        val target = transcriptFile(context, transcript.episodeId)
        val tmp = File.createTempFile(".transcript-", ".tmp", target.parentFile)
        try {
            tmp.writeText(json.encodeToString(transcript))
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.delete()
        }
        EpisodeExtrasRepository.invalidateEpisodeCache(transcript.episodeId)
        _storeVersion.update { it + 1 }
    }

    fun deleteLocalTranscript(context: Context, episodeId: String): Boolean {
        val file = transcriptFile(context, episodeId)
        val deleted = if (file.exists()) file.delete() else true
        clearState(episodeId)
        EpisodeExtrasRepository.invalidateEpisodeCache(episodeId)
        _storeVersion.update { it + 1 }
        return deleted
    }

    /** Every transcript on the phone, newest first. Reads only the start of each file, not the text. */
    fun savedTranscripts(context: Context): List<SavedTranscript> =
        getTranscriptsDir(context).listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            .orEmpty()
            .mapNotNull { file -> runCatching { readHeader(file) }.getOrNull() }
            .sortedByDescending { it.createdAtMs }

    private fun readHeader(file: File): SavedTranscript? = JsonReader(file.bufferedReader()).use { reader ->
        var episodeId: String? = null
        var createdAtMs: Long? = null
        reader.beginObject()
        while ((episodeId == null || createdAtMs == null) && reader.hasNext()) {
            when (reader.nextName()) {
                "episodeId" -> episodeId = reader.nextString()
                "createdAtMs" -> createdAtMs = reader.nextLong()
                else -> reader.skipValue()
            }
        }
        episodeId?.let { SavedTranscript(it, createdAtMs ?: 0L) }
    }

    fun getSavedTranscriptStats(context: Context): Pair<Int, Long> {
        val dir = getTranscriptsDir(context)
        val files = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".json") }.orEmpty()
        return files.size to files.sumOf { it.length() }
    }

    fun clearAllLocalTranscripts(context: Context) {
        val dir = getTranscriptsDir(context)
        dir.listFiles()?.forEach { if (it.isFile) it.delete() }
        statuses.clearAll()
        EpisodeExtrasRepository.clearCache()
        _storeVersion.update { it + 1 }
    }

    fun isOnMeteredNetwork(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    /**
     * Downloads and extracts the compact Vosk English speech model (~41 MB) into `noBackupFilesDir/asr_models/`.
     * Safe against interrupted downloads (writes atomic `.ready` marker only after full extraction)
     * and zip-slip path traversal.
     */
    suspend fun ensureModelInstalled(
        context: Context,
        onProgress: (progress: Float, downloadedMb: Float, totalMb: Float) -> Unit = { _, _, _ -> }
    ): File = withContext(Dispatchers.IO) {
        modelMutex.withLock {
            installModel(context, onProgress)
        }
    }

    private suspend fun installModel(
        context: Context,
        onProgress: (Float, Float, Float) -> Unit
    ): File {
        val targetDir = getModelDir(context)
        if (isModelInstalled(context)) return targetDir

        val modelsRoot = targetDir.parentFile ?: File(context.noBackupFilesDir, "asr_models")
        modelsRoot.mkdirs()
        val zipFile = File(modelsRoot, "$MODEL_ID.zip.tmp")
        val stagingDir = File(modelsRoot, "$MODEL_ID.staging")

        try {
            if (zipFile.exists()) zipFile.delete()
            if (stagingDir.exists()) stagingDir.deleteRecursively()
            stagingDir.mkdirs()

            _modelDownloadProgress.value = 0f

            EpisodeExtrasRepository.sharedHttpClient.prepareGet(MODEL_URL).execute { response ->
                if (response.status.value != 200) {
                    throw IllegalStateException("Model download failed (HTTP ${response.status.value})")
                }
                val contentLength = response.contentLength()
                val totalBytes = contentLength ?: (MODEL_APPROX_MB * 1024f * 1024f).toLong()
                val totalMb = totalBytes / (1024f * 1024f)
                val channel = response.bodyAsChannel()
                val buffer = ByteArray(32 * 1024)
                var downloaded = 0L

                BufferedOutputStream(FileOutputStream(zipFile)).use { out ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = channel.readAvailable(buffer, 0, buffer.size)
                        if (read == -1) break
                        if (read == 0) {
                            yield()
                            continue
                        }
                        out.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded > 256L * 1024L * 1024L) throw IOException("Speech model download is too large")
                        val frac = (downloaded.toFloat() / totalBytes.coerceAtLeast(1L).toFloat())
                            .coerceIn(0f, 0.92f)
                        _modelDownloadProgress.value = frac
                        onProgress(frac, downloaded / (1024f * 1024f), totalMb)
                    }
                }
                if (downloaded == 0L || (contentLength != null && contentLength != downloaded)) {
                    throw IOException("Incomplete speech model download")
                }
            }

            // Extract zip safely (zip-slip guarded)
            _modelDownloadProgress.value = 0.94f
            onProgress(0.94f, MODEL_APPROX_MB, MODEL_APPROX_MB)

            val canonicalStaging = stagingDir.canonicalPath + File.separator
            var extractedBytes = 0L
            val extractionBuffer = ByteArray(32 * 1024)
            ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    currentCoroutineContext().ensureActive()
                    val relName = entry.name
                        .removePrefix("$MODEL_ID/")
                        .trimStart('/')
                    if (relName.isNotEmpty()) {
                        val outFile = File(stagingDir, relName)
                        if (!outFile.canonicalPath.startsWith(canonicalStaging)) {
                            throw SecurityException("Blocked unsafe zip entry: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            BufferedOutputStream(FileOutputStream(outFile)).use { out ->
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    val read = zis.read(extractionBuffer)
                                    if (read == -1) break
                                    extractedBytes += read
                                    if (extractedBytes > 512L * 1024L * 1024L) throw IOException("Speech model archive is too large")
                                    out.write(extractionBuffer, 0, read)
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (!File(stagingDir, "am/final.mdl").isFile || !File(stagingDir, "conf/model.conf").isFile) {
                throw IOException("Incomplete speech model archive")
            }
            File(stagingDir, ".ready").writeText("ok")
            if (targetDir.exists()) targetDir.deleteRecursively()
            if (!stagingDir.renameTo(targetDir)) {
                throw IllegalStateException("Failed to finalize speech model directory")
            }

            _modelDownloadProgress.value = null
            _storeVersion.update { it + 1 }
            return targetDir
        } catch (e: Throwable) {
            _modelDownloadProgress.value = null
            runCatching { stagingDir.deleteRecursively() }
            throw e
        } finally {
            runCatching { if (zipFile.exists()) zipFile.delete() }
        }
    }
}
