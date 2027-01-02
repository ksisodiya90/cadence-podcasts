package app.podiumpodcasts.podium.ui.route.problems

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.SettingsRepository
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastModel
import app.podiumpodcasts.podium.api.db.model.ProblemKind
import app.podiumpodcasts.podium.api.db.model.ProblemModel
import app.podiumpodcasts.podium.background.work.SingularPodcastUpdateWork
import app.podiumpodcasts.podium.background.worker.PodcastEpisodeDownloadWorker
import app.podiumpodcasts.podium.background.worker.sync.FullSynchronizationWorker
import app.podiumpodcasts.podium.background.worker.sync.PartialSynchronizationWorker
import app.podiumpodcasts.podium.manager.DownloadManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ProblemsViewModel(
    private val db: AppDatabase,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val problems = db.problems().all()

    /** The origins of the shows that are being refreshed from this page. */
    val refreshing = mutableStateListOf<String>()

    /** What a retried download or sync is doing as a string resource, or null when it isn't planned. */
    fun workStatus(context: Context, kind: ProblemKind, subject: String): Flow<Int?> {
        val names = when(kind) {
            ProblemKind.FEED -> return flowOf(null)
            ProblemKind.DOWNLOAD -> listOf(PodcastEpisodeDownloadWorker.generateUniqueWorkName(subject))
            ProblemKind.SYNC -> listOf(
                PartialSynchronizationWorker.UNIQUE_WORK_NAME,
                FullSynchronizationWorker.UNIQUE_WORK_NAME
            )
        }

        val workManager = WorkManager.getInstance(context)
        return combine(names.map { workManager.getWorkInfosForUniqueWorkFlow(it) }) { infos ->
            val states = infos.toList().flatten().map { it.state }
            when {
                WorkInfo.State.RUNNING in states -> R.string.problems_retrying
                states.any { !it.isFinished } -> R.string.common_waiting
                else -> null
            }
        }
    }

    /** Downloads and sync continue in the background. Returns whether every show could be refreshed. */
    fun retry(context: Context, problems: List<ProblemModel>): Deferred<Boolean> {
        viewModelScope.launch {
            for(problem in problems) when(problem.kind) {
                ProblemKind.FEED -> {}
                ProblemKind.DOWNLOAD -> DownloadManager.downloadEpisode(context, db, problem.subject)
                ProblemKind.SYNC -> retrySync(context)
            }
        }

        val origins = problems.filter { it.kind == ProblemKind.FEED }
            .map { it.subject }
            .filter { it !in refreshing }
        refreshing.addAll(origins)

        return viewModelScope.async {
            val work = SingularPodcastUpdateWork(context, db)
            var allWorked = true
            try {
                for(origin in origins) {
                    val podcast = db.podcasts().getSync(origin)
                    if(podcast != null && !refresh(work, podcast)) allWorked = false
                    refreshing.remove(origin)
                }
            } finally {
                refreshing.removeAll(origins)
            }
            allWorked
        }
    }

    private suspend fun refresh(work: SingularPodcastUpdateWork, podcast: PodcastModel): Boolean = try {
        withContext(Dispatchers.IO) { work.doWork(podcast) }
        true
    } catch(cancelled: CancellationException) {
        throw cancelled
    } catch(e: Exception) {
        false // the work has reported it
    }

    private suspend fun retrySync(context: Context) {
        // Without a timestamp the first full sync has not worked yet, and a partial one can't replace it.
        if(settingsRepository.sync.timestampSubscriptions.first() == 0L)
            FullSynchronizationWorker.enqueue(context)
        else
            PartialSynchronizationWorker.enqueue(context)
    }

    fun dismiss(problem: ProblemModel) {
        viewModelScope.launch {
            db.problems().solved(problem.kind, problem.subject)
        }
    }

}
