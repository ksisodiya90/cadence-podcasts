package app.podiumpodcasts.podium.background.work

import android.content.Context
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeDownloadState
import app.podiumpodcasts.podium.api.download.HttpDownloadClient
import app.podiumpodcasts.podium.api.download.HttpDownloadClientResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PodcastEpisodeDownloadWork(
    val context: Context,
    val db: AppDatabase,
    val httpDownloadClient: HttpDownloadClient = HttpDownloadClient()
) {
    // Bound memory while ensuring explicit downloads and transcription share a lock per episode.
    companion object {
        private val downloadLocks = Array(64) { Mutex() }
    }

    suspend fun doWork(episodeId: String): Boolean = try {
        downloadLocks[(episodeId.hashCode() and Int.MAX_VALUE) % downloadLocks.size].withLock {
            val bundle = db.podcastEpisodes().getSync(episodeId)
            val episode = bundle.episode
            val download = bundle.download ?: return@withLock false
            val file = episode.craftDownloadFile(context)
            if (download.state == PodcastEpisodeDownloadState.DOWNLOADED.value && file.isFile && file.length() > 0L) {
                return@withLock true
            }
            var lastProgressUpdate = 0L
            try {
                db.podcastEpisodeDownloads().setState(episodeId, PodcastEpisodeDownloadState.DOWNLOADING.value)
                val result = withContext(Dispatchers.IO) {
                    httpDownloadClient.download(episode.audioUrl, file) { progress, total ->
                        val now = System.currentTimeMillis()
                        if (total > 0 && now - lastProgressUpdate >= 250L) {
                            lastProgressUpdate = now
                            db.podcastEpisodeDownloads().setProgress(episodeId, progress, total)
                        }
                    }
                }
                when (result) {
                    is HttpDownloadClientResult.Success -> {
                        withContext(Dispatchers.IO) {
                            db.podcastEpisodeDownloads().setProgress(episodeId, file.length(), file.length())
                        }
                        db.podcastEpisodeDownloads().registerDownload(episodeId, file.absolutePath)
                        true
                    }
                    is HttpDownloadClientResult.Failure -> {
                        db.podcastEpisodeDownloads().setState(episodeId, PodcastEpisodeDownloadState.NOT_DOWNLOADED.value)
                        false
                    }
                }
            } catch (e: CancellationException) {
                withContext(NonCancellable) {
                    // Preserve cancellation semantics while allowing a future retry.
                    db.podcastEpisodeDownloads().setState(episodeId, PodcastEpisodeDownloadState.NOT_DOWNLOADED.value)
                }
                throw e
            }
        }
    } finally {
        httpDownloadClient.client.close()
    }
}
