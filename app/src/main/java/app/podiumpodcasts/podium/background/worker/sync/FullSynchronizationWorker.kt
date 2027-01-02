package app.podiumpodcasts.podium.background.worker.sync

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.podiumpodcasts.podium.SettingsRepository
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.ProblemKind
import app.podiumpodcasts.podium.api.sync.model.result.SyncResult
import app.podiumpodcasts.podium.background.isOnline
import app.podiumpodcasts.podium.background.problemSolved
import app.podiumpodcasts.podium.background.reportProblem
import app.podiumpodcasts.podium.manager.DatabaseManager
import app.podiumpodcasts.podium.manager.PodcastManager
import app.podiumpodcasts.podium.manager.SyncManager
import app.podiumpodcasts.podium.utils.normalizeOrigin
import kotlinx.coroutines.flow.first

/** The result of a sync that gave up. Without a connection nothing is wrong with sync itself. */
internal suspend fun failedSync(
    context: Context,
    db: AppDatabase,
    error: Exception
): ListenableWorker.Result {
    if(context.isOnline()) db.reportProblem(ProblemKind.SYNC, "", "", error)
    return ListenableWorker.Result.failure()
}

class FullSynchronizationWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(
    context, params
) {
    val db by lazy { DatabaseManager.build(context) }
    val settingsRepository: SettingsRepository = SettingsRepository(context)

    val podcastManager = PodcastManager(db)

    override suspend fun doWork(): Result {
        val isEnabled = settingsRepository.sync.enable.first()
        if(!isEnabled) {
            Log.d("FullSynchronizationWorker", "Sync is disabled. Returning.")
            db.problemSolved(ProblemKind.SYNC, "")
            return Result.success()
        }

        val client = SyncManager.createClient(settingsRepository)

        return try {
            val deviceId = settingsRepository.sync.deviceId.first()

            val subscriptionsResult = client.subscriptions.getChanges(0L)

            val remoteOrigins = subscriptionsResult.result.add
            val localOrigins = db.podcastSubscriptions().allOrigins()
                .map { it.normalizeOrigin() }
                .toSet()

            val newOrigins = remoteOrigins.filterNot { it.normalizeOrigin() in localOrigins }
            val failedOrigins = newOrigins.filter { podcastManager.addAndSubscribe(it) == null }

            val episodeActionsResult = client.episodeActions.get(0L, true)
            episodeActionsResult.result.actions.forEach { action ->
                if(action.type == "play") {
                    val episode = db.podcastEpisodes()
                        .getSyncByOriginAndAudioUrl(action.podcastOrigin, action.episodeAudioUrl)
                    if(episode == null) {
                        Log.d(
                            "FullSynchronizationWorker",
                            "Episode action for episode ${action.podcastOrigin}:${action.episodeAudioUrl} could not be processed: not found."
                        )
                        return@forEach
                    }

                    if(action.timestampUnix <= (episode.playState?.lastUpdate ?: 0L)) {
                        Log.d(
                            "FullSynchronizationWorker",
                            "Episode action for episode ${action.podcastOrigin}:${action.episodeAudioUrl} is outdated, skipping."
                        )
                        return@forEach
                    }

                    db.podcastEpisodePlayStates().set(
                        episodeId = episode.episode.id,
                        state = action.position ?: 0,
                        played = action.total == action.position,
                        lastUpdate = action.timestampUnix
                    )

                    Log.d(
                        "FullSynchronizationWorker",
                        "Synced progress for ${episode.episode.id}: ${action.position} / ${action.total} seconds"
                    )
                }
            }

            // Start from 0 again if a feed failed, so the next sync tries it again.
            settingsRepository.sync.setTimestampSubscriptions(
                if(failedOrigins.isEmpty()) subscriptionsResult.result.timestamp else 0L
            )
            settingsRepository.sync.setTimestampEpisodeActions(episodeActionsResult.result.timestamp)

            // gpodder replaces its whole list with this one: leaving out a feed that failed
            // to load would unsubscribe it on the server.
            client.subscriptions.upload(db.podcastSubscriptions().allOrigins() + failedOrigins)
            client.episodeActions.upload(
                db.podcastEpisodePlayStates().allSync().map {
                    it.toEpisodeAction(
                        deviceId = deviceId
                    )
                }
            )

            db.problemSolved(ProblemKind.SYNC, "")
            Result.success()
        } catch(e: SyncResult.Unauthenticated) {
            e.printStackTrace()

            try {
                val response = client.auth.relogin()
                if(response is SyncResult.Success) {
                    settingsRepository.sync.setAuth(response.result.cookie)
                    if (runAttemptCount < 3) Result.retry() else failedSync(applicationContext, db, e)
                } else {
                    failedSync(applicationContext, db, e)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch(e: Exception) {
                Log.e("FullSynchronizationWorker", "Error while trying to reauthenticate:")

                e.printStackTrace()
                failedSync(applicationContext, db, e)
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch(e: Exception) {
            Log.e("FullSynchronizationWorker", "Error while trying to run full sync:")

            e.printStackTrace()
            failedSync(applicationContext, db, e)
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "FullSynchronizationWorker"

        fun enqueue(
            context: Context
        ) {
            WorkManager.getInstance(context)
                .enqueueUniqueWork(
                    uniqueWorkName = UNIQUE_WORK_NAME,
                    existingWorkPolicy = ExistingWorkPolicy.KEEP,
                    request = OneTimeWorkRequestBuilder<FullSynchronizationWorker>()
                        .setConstraints(
                            Constraints(
                                requiredNetworkType = NetworkType.NOT_ROAMING
                            )
                        ).build()
                )
        }
    }
}