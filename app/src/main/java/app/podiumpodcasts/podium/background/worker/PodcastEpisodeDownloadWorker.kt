package app.podiumpodcasts.podium.background.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.BackoffPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import androidx.work.workDataOf
import app.podiumpodcasts.podium.SettingsRepository
import app.podiumpodcasts.podium.api.db.model.ProblemKind
import app.podiumpodcasts.podium.background.reportProblem
import app.podiumpodcasts.podium.background.work.PodcastEpisodeDownloadWork
import app.podiumpodcasts.podium.manager.DatabaseManager
import app.podiumpodcasts.podium.api.download.shouldRetryDownload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

const val KEY_EPISODE_ID = "KEY_EPISODE_ID"

class PodcastEpisodeDownloadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(
    context, params
) {
    val db by lazy {
        DatabaseManager.build(context)
    }

    override suspend fun doWork(): Result {
        val episodeId = inputData.getString(KEY_EPISODE_ID)
            ?: return Result.failure()

        return try {
            val worker = PodcastEpisodeDownloadWork(applicationContext, db)
            val result = worker.doWork(episodeId)

            if(result) {
                Result.success()
            } else {
                Result.failure()
            }
        } catch (e: CancellationException) {
            throw e
        } catch(e: Exception) {
            if (e.shouldRetryDownload(runAttemptCount)) Result.retry() else {
                reportFailure(episodeId, e)
                Result.failure()
            }
        }
    }

    private suspend fun reportFailure(episodeId: String, error: Exception) {
        val episode = try {
            db.podcastEpisodes().getQueueEpisodes(listOf(episodeId)).firstOrNull()?.episode
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            null
        } ?: return
        db.reportProblem(ProblemKind.DOWNLOAD, episodeId, episode.title, error)
    }

    companion object {
        fun generateUniqueWorkName(episodeId: String): String {
            return "app.podiumpodcasts.podium.background.worker.PodcastEpisodeDownloadWorker:$episodeId"
        }

        suspend fun enqueueDownload(
            context: Context,
            episodeId: String,
            settingsRepository: SettingsRepository = SettingsRepository(context),
            auto: Boolean = false,
            replace: Boolean = false
        ) {
            val downloadMetered = settingsRepository.behavior.downloadMetered.first()
            val downloadInRoaming = settingsRepository.behavior.downloadInRoaming.first()
            val applySettingsForAutoDownloads =
                settingsRepository.behavior.applySettingsForAutoDownloads.first()

            val podcastData = workDataOf(
                KEY_EPISODE_ID to episodeId
            )

            val networkType = when(downloadMetered) {
                false -> NetworkType.UNMETERED
                else -> when(downloadInRoaming) {
                    true -> NetworkType.CONNECTED
                    false -> NetworkType.NOT_ROAMING
                }
            }

            val downloadRequest = OneTimeWorkRequestBuilder<PodcastEpisodeDownloadWorker>()
                .setInputData(podcastData)
                .apply {
                    if (android.os.Build.VERSION.SDK_INT >= 31) {
                        setExpedited(androidx.work.OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    }
                }
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(
                            networkType = if(auto && !applySettingsForAutoDownloads)
                                NetworkType.UNMETERED
                            else
                                networkType
                        )
                        .build()
                ).build()

            WorkManager
                .getInstance(context)
                .enqueueUniqueWork(
                    generateUniqueWorkName(episodeId),
                    if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                    downloadRequest
                )
        }

        fun stopDownload(
            context: Context,
            episodeId: String
        ) {
            WorkManager
                .getInstance(context)
                .cancelUniqueWork(generateUniqueWorkName(episodeId))
        }
    }

}