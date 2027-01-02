package app.podiumpodcasts.podium.api.transcription

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import app.podiumpodcasts.podium.api.download.shouldRetryDownload
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeDownloadState
import app.podiumpodcasts.podium.api.rss.TranscriptCue
import app.podiumpodcasts.podium.api.rss.TranscriptWord
import app.podiumpodcasts.podium.background.work.PodcastEpisodeDownloadWork
import app.podiumpodcasts.podium.manager.DatabaseManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.vosk.Model
import org.vosk.Recognizer
import java.util.Locale
import kotlin.coroutines.coroutineContext

/**
 * Background Foreground Worker that executes the complete 1-tap on-device transcription pipeline:
 * 1. Ensures the ~41 MB Vosk English speech model is installed (downloads once if missing).
 * 2. Downloads the podcast episode audio if not yet downloaded locally.
 * 3. Streams 16 kHz mono PCM from [AudioPcmDecoder] into Vosk [Recognizer] with `setWords(true)`.
 * 4. Groups word-level timestamps into readable sentences/cues.
 * 5. Derives logical topic chapters via [TranscriptChapterGenerator].
 * 6. Saves atomically to [LocalTranscriptStore] so the Player & Chapters update live.
 */
class LocalTranscriptionWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val db by lazy { DatabaseManager.build(applicationContext) }
    private val json by lazy { Json { ignoreUnknownKeys = true; isLenient = true } }

    override suspend fun doWork(): Result {
        val episodeId = inputData.getString(KEY_EPISODE_ID) ?: return Result.failure()
        val episodeTitle = inputData.getString(KEY_EPISODE_TITLE) ?: "Podcast episode"
        val notificationId = NOTIFICATION_BASE_ID + (episodeId.hashCode() and 0x7FFF)

        LocalTranscriptStore.updateState(episodeId, LocalTranscriptionState.Queued)
        return try {
            ensureNotificationChannel()
            setForeground(buildForegroundInfo(notificationId, "Waiting to transcribe", episodeTitle, 0, true))
            LocalTranscriptStore.transcriptionMutex.withLock {
                transcribe(episodeId, notificationId)
            }
        } catch (e: CancellationException) {
            LocalTranscriptStore.clearState(episodeId)
            throw e
        } catch (e: Exception) {
            LocalTranscriptStore.updateState(episodeId, LocalTranscriptionState.Error("Preparing", e.message?.take(180) ?: "Could not start transcription"))
            Result.failure()
        }
    }

    private suspend fun transcribe(episodeId: String, notificationId: Int): Result {
        var currentStage = "Preparing"
        return try {

            // Step 1: Ensure Vosk speech model is downloaded
            currentStage = "Downloading speech model"
            val modelDir = if (!LocalTranscriptStore.isModelInstalled(applicationContext)) {
                LocalTranscriptStore.updateState(
                    episodeId,
                    LocalTranscriptionState.DownloadingModel(0f, 0f, LocalTranscriptStore.MODEL_APPROX_MB)
                )
                var lastNotifyMs = 0L
                LocalTranscriptStore.ensureModelInstalled(applicationContext) { progress, dlMb, totalMb ->
                    LocalTranscriptStore.updateState(
                        episodeId,
                        LocalTranscriptionState.DownloadingModel(progress, dlMb, totalMb)
                    )
                    val now = System.currentTimeMillis()
                    if (now - lastNotifyMs > 600L) {
                        lastNotifyMs = now
                        updateNotification(
                            notificationId = notificationId,
                            title = "Downloading speech model",
                            subtitle = "${dlMb.toInt()} / ${totalMb.toInt()} MB",
                            progress = (progress * 100).toInt(),
                            indeterminate = false
                        )
                    }
                }
            } else {
                LocalTranscriptStore.getModelDir(applicationContext)
            }

            coroutineContext.ensureActive()

            // Step 2: Ensure episode audio is downloaded locally
            currentStage = "Downloading episode audio"
            val bundle = db.podcastEpisodes().getSync(episodeId)
            val episode = bundle.episode
            val audioFile = episode.craftDownloadFile(applicationContext)
            if (bundle.download?.state != PodcastEpisodeDownloadState.DOWNLOADED.value || !audioFile.isFile || audioFile.length() == 0L) {
                LocalTranscriptStore.updateState(
                    episodeId,
                    LocalTranscriptionState.DownloadingAudio(0f)
                )
                updateNotification(
                    notificationId = notificationId,
                    title = "Downloading episode audio",
                    subtitle = episode.title,
                    progress = 0,
                    indeterminate = true
                )
                db.podcastEpisodeDownloads().add(episodeId)
                val ok = PodcastEpisodeDownloadWork(applicationContext, db).doWork(episodeId)
                if (!ok || !audioFile.isFile || audioFile.length() == 0L) {
                    throw IllegalStateException("Could not download episode audio")
                }
            }

            coroutineContext.ensureActive()

            // Step 3: Stream audio through Vosk Recognizer with exact word-level timestamps
            currentStage = "Transcribing audio on device"
            LocalTranscriptStore.updateState(
                episodeId,
                LocalTranscriptionState.Transcribing(0f, 0)
            )
            updateNotification(
                notificationId = notificationId,
                title = "Transcribing on device",
                subtitle = episode.title,
                progress = 0,
                indeterminate = false
            )

            val allWords = ArrayList<TranscriptWord>(4096)
            var lastUiMs = 0L
            var lastNotifMs = 0L

            withContext(Dispatchers.Default) {
                val model = Model(modelDir.absolutePath)
                try {
                    val recognizer = Recognizer(model, AudioPcmDecoder.TARGET_SAMPLE_RATE.toFloat())
                    try {
                        recognizer.setWords(true)

                        AudioPcmDecoder.decodeTo16kMonoPcm(
                            audioFile = audioFile,
                            fallbackDurationMs = episode.duration * 1_000L
                        ) { pcm, count, progress ->
                            if (recognizer.acceptWaveForm(pcm, count)) {
                                parseVoskWords(recognizer.result, allWords)
                            }
                            val now = System.currentTimeMillis()
                            if (now - lastUiMs >= 350L) {
                                lastUiMs = now
                                LocalTranscriptStore.updateState(
                                    episodeId,
                                    LocalTranscriptionState.Transcribing(progress, allWords.size)
                                )
                            }
                            if (now - lastNotifMs >= 1_200L) {
                                lastNotifMs = now
                                updateNotification(
                                    notificationId = notificationId,
                                    title = "Transcribing (${(progress * 100).toInt()}%)",
                                    subtitle = episode.title,
                                    progress = (progress * 100).toInt(),
                                    indeterminate = false
                                )
                            }
                        }

                        parseVoskWords(recognizer.finalResult, allWords)
                    } finally {
                        runCatching { recognizer.close() }
                    }
                } finally {
                    runCatching { model.close() }
                }
            }

            if (allWords.isEmpty()) {
                throw IllegalStateException("No speech detected in this episode")
            }

            coroutineContext.ensureActive()

            // Step 4: Group word timestamps into natural readable cues & generate logical chapters
            currentStage = "Generating logical chapters"
            LocalTranscriptStore.updateState(episodeId, LocalTranscriptionState.GeneratingChapters)
            updateNotification(
                notificationId = notificationId,
                title = "Building logical chapters",
                subtitle = episode.title,
                progress = 98,
                indeterminate = true
            )

            val cues = groupWordsIntoCues(allWords)
            val chapters = TranscriptChapterGenerator.generateLogicalChapters(cues)

            val stored = StoredLocalTranscript(
                episodeId = episodeId,
                modelId = LocalTranscriptStore.MODEL_ID,
                createdAtMs = System.currentTimeMillis(),
                cues = cues.map { cue ->
                    StoredTranscriptCue(
                        startMs = cue.startMs,
                        endMs = cue.endMs,
                        text = cue.text,
                        words = cue.words.map { w ->
                            StoredTranscriptWord(w.word, w.startMs, w.endMs, w.confidence)
                        }
                    )
                },
                chapters = chapters.map { StoredChapter(it.startMs, it.title) }
            )

            LocalTranscriptStore.saveLocalTranscript(applicationContext, stored)
            LocalTranscriptStore.updateState(
                episodeId,
                LocalTranscriptionState.Completed(cues.size, chapters.size)
            )
            Result.success()
        } catch (ce: CancellationException) {
            LocalTranscriptStore.clearState(episodeId)
            throw ce
        } catch (e: Exception) {
            if (currentStage == "Downloading episode audio" && e.shouldRetryDownload(runAttemptCount)) {
                LocalTranscriptStore.updateState(episodeId, LocalTranscriptionState.Queued)
                return Result.retry()
            }
            LocalTranscriptStore.updateState(
                episodeId,
                LocalTranscriptionState.Error(
                    stage = currentStage,
                    message = e.message?.take(180) ?: "Transcription failed"
                )
            )
            Result.failure()
        }
    }

    private fun parseVoskWords(rawJson: String?, out: MutableList<TranscriptWord>) {
        if (rawJson.isNullOrBlank()) return
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return
        val arr = root["result"]?.let { runCatching { it.jsonArray }.getOrNull() } ?: return
        for (elem in arr) {
            val obj = runCatching { elem.jsonObject }.getOrNull() ?: continue
            val word = obj["word"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (word.isEmpty()) continue
            val startSec = obj["start"]?.jsonPrimitive?.doubleOrNull ?: continue
            val endSec = obj["end"]?.jsonPrimitive?.doubleOrNull ?: startSec
            val conf = obj["conf"]?.jsonPrimitive?.floatOrNull ?: 1f
            val startMs = (startSec * 1_000.0).toLong().coerceAtLeast(0L)
            val endMs = (endSec * 1_000.0).toLong().coerceAtLeast(startMs + 40L)
            out.add(TranscriptWord(word = word, startMs = startMs, endMs = endMs, confidence = conf))
        }
    }

    /**
     * Groups raw Vosk word tokens into readable, naturally paced cues (splitting on pauses > 850ms
     * or ~22 words), capitalizing sentence starts and standalone "I".
     */
    private fun groupWordsIntoCues(words: List<TranscriptWord>): List<TranscriptCue> {
        if (words.isEmpty()) return emptyList()
        val cues = ArrayList<TranscriptCue>()
        val current = ArrayList<TranscriptWord>(24)

        fun flush() {
            if (current.isEmpty()) return
            val formattedWords = current.mapIndexed { idx, w ->
                val text = when {
                    idx == 0 -> w.word.replaceFirstChar { it.titlecase(Locale.US) }
                    w.word == "i" -> "I"
                    w.word.startsWith("i'") -> "I" + w.word.substring(1)
                    else -> w.word
                }
                w.copy(word = text)
            }
            val joined = formattedWords.joinToString(" ") { it.word }
            cues.add(
                TranscriptCue(
                    startMs = formattedWords.first().startMs,
                    endMs = formattedWords.last().endMs,
                    text = joined,
                    words = formattedWords
                )
            )
            current.clear()
        }

        for (word in words) {
            if (current.isNotEmpty()) {
                val prev = current.last()
                val pauseMs = word.startMs - prev.endMs
                val durationMs = word.endMs - current.first().startMs
                if (pauseMs >= 850L || current.size >= 22 || durationMs >= 12_000L) {
                    flush()
                }
            }
            current.add(word)
        }
        flush()
        return cues
    }

    private fun ensureNotificationChannel() {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "On-Device Transcription",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows progress while transcribing downloaded episodes on device"
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundInfo(
        notificationId: Int,
        title: String,
        subtitle: String,
        progress: Int,
        indeterminate: Boolean
    ): ForegroundInfo {
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_icon)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress.coerceIn(0, 100), indeterminate)
            .addAction(0, "Cancel", cancelIntent)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun updateNotification(
        notificationId: Int,
        title: String,
        subtitle: String,
        progress: Int,
        indeterminate: Boolean
    ) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_icon)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress.coerceIn(0, 100), indeterminate)
            .addAction(0, "Cancel", cancelIntent)
            .build()
        runCatching { nm.notify(notificationId, notification) }
    }

    companion object {
        private const val CHANNEL_ID = "cadence_local_transcription"
        private const val NOTIFICATION_BASE_ID = 42_000
        private const val KEY_EPISODE_ID = "episode_id"
        private const val KEY_EPISODE_TITLE = "episode_title"

        fun uniqueWorkName(episodeId: String): String = "local_transcription:$episodeId"

        fun enqueue(context: Context, episodeId: String, episodeTitle: String) {
            val request = OneTimeWorkRequestBuilder<LocalTranscriptionWorker>()
                .setInputData(
                    workDataOf(
                        KEY_EPISODE_ID to episodeId,
                        KEY_EPISODE_TITLE to episodeTitle
                    )
                )
                    .build()

            WorkManager.getInstance(context)
                .enqueueUniqueWork(
                    uniqueWorkName(episodeId),
                    ExistingWorkPolicy.KEEP,
                    request
                )
        }

        fun cancel(context: Context, episodeId: String) {
            WorkManager.getInstance(context).cancelUniqueWork(uniqueWorkName(episodeId))
            LocalTranscriptStore.clearState(episodeId)
        }
    }
}
