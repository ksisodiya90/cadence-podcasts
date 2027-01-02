package app.podiumpodcasts.podium.manager

import android.content.Context
import app.podiumpodcasts.podium.SettingsRepository
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeModel
import app.podiumpodcasts.podium.api.db.model.ProblemKind
import app.podiumpodcasts.podium.background.problemSolved
import app.podiumpodcasts.podium.background.worker.PodcastEpisodeDownloadWorker
import java.io.File
import androidx.work.WorkManager
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeDownloadState
import app.podiumpodcasts.podium.api.transcription.LocalTranscriptionWorker
import kotlinx.coroutines.flow.first

class DownloadManager {
    companion object {
        suspend fun recoverInterrupted(context: Context, db: AppDatabase) {
            val work = WorkManager.getInstance(context)
            val downloads = db.podcastEpisodeDownloads()
            for (row in downloads.allNotDownloadedSync()) {
                if (row.state != PodcastEpisodeDownloadState.DOWNLOADING.value) continue
                val id = row.episodeId
                val jobs = listOf(
                    PodcastEpisodeDownloadWorker.generateUniqueWorkName(id),
                    LocalTranscriptionWorker.uniqueWorkName(id)
                ).flatMap { work.getWorkInfosForUniqueWorkFlow(it).first() }
                if (jobs.any { !it.state.isFinished }) continue
                if (downloads.resetInterrupted(id) == 0) continue
                // A finished job may have been cancelled or exhausted its retries.
                if (jobs.isEmpty()) {
                    PodcastEpisodeDownloadWorker.enqueueDownload(context, id, auto = true)
                }
            }
        }

        suspend fun requeueDownloads(
            context: Context,
            db: AppDatabase,
            settingsRepository: SettingsRepository = SettingsRepository(context)
        ) {
            db.podcastEpisodeDownloads().allNotDownloadedSync().forEach { download ->
                PodcastEpisodeDownloadWorker.enqueueDownload(
                    context = context,
                    episodeId = download.episodeId,
                    settingsRepository = settingsRepository,
                    replace = true
                )
            }
        }

        suspend fun downloadEpisode(
            context: Context,
            db: AppDatabase,
            episodeId: String,
            auto: Boolean = false
        ) {
            db.podcastEpisodeDownloads()
                .add(episodeId)

            PodcastEpisodeDownloadWorker.enqueueDownload(
                context = context,
                episodeId = episodeId,
                auto = auto
            )
        }

        suspend fun deleteEpisodeDownload(
            context: Context,
            db: AppDatabase,
            episode: PodcastEpisodeModel
        ) {
            val downloadFile = episode.craftDownloadFile(context)
            if(downloadFile.exists()) downloadFile.delete()

            PodcastEpisodeDownloadWorker.stopDownload(
                context = context,
                episodeId = episode.id
            )

            db.podcastEpisodeDownloads()
                .delete(episode.id)

            db.problemSolved(ProblemKind.DOWNLOAD, episode.id)
        }

        fun getDownloadsDirectory(context: Context): File {
            val downloadsDir = File(context.noBackupFilesDir, "downloads")
            downloadsDir.mkdirs()
            return downloadsDir
        }
    }
}