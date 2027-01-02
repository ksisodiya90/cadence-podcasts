package app.podiumpodcasts.podium.background.work

import android.content.Context
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeDownloadState
import app.podiumpodcasts.podium.api.db.model.ProblemKind
import app.podiumpodcasts.podium.api.download.HttpDownloadClient
import app.podiumpodcasts.podium.api.download.HttpDownloadClientResult
import app.podiumpodcasts.podium.background.problemSolved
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
                        db.problemSolved(ProblemKind.DOWNLOAD, episodeId)
                        true
                    }
                    is HttpDownloadClientResult.Failure -> throw result.e
                }
            } catch (e: Exception) {
                withContext(NonCancellable + Dispatchers.IO) {
                    db.podcastEpisodeDownloads().resetInterrupted(episodeId)
                }
                throw e
            }
        }
    } finally {
        httpDownloadClient.client.close()
    }
}
