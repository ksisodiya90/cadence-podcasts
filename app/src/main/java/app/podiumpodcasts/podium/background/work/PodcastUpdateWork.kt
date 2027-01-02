package app.podiumpodcasts.podium.background.work

import android.content.Context
import app.podiumpodcasts.podium.SettingsRepository
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastModel
import app.podiumpodcasts.podium.api.db.model.ProblemKind
import app.podiumpodcasts.podium.api.rss.FetchPodcastClient
import app.podiumpodcasts.podium.api.rss.FetchPodcastClientResult
import app.podiumpodcasts.podium.background.notification.DebugUpdateNotification
import app.podiumpodcasts.podium.background.notification.NewPodcastEpisodeNotification
import app.podiumpodcasts.podium.background.isOnline
import app.podiumpodcasts.podium.background.problemSolved
import app.podiumpodcasts.podium.background.reportProblem
import app.podiumpodcasts.podium.manager.DownloadManager
import app.podiumpodcasts.podium.utils.rss.toPodcastEpisode
import coil3.Bitmap
import coil3.ImageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.prof18.rssparser.model.RssChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import java.io.IOException

const val HEADER_OVERHEAD = 1024L

class PodcastUpdateWork(
    val context: Context,
    val db: AppDatabase,
    val settingsRepository: SettingsRepository = SettingsRepository(context),
    val fetchPodcastClient: FetchPodcastClient = FetchPodcastClient()
) {

    var imageBitmapMap = mutableMapOf<String, Bitmap>()

    suspend fun doWork() {
        val enableDebugUpdateNotification =
            settingsRepository.debug.enableUpdateNotification.first()

        val subscriptions = db.podcastSubscriptions().allSortedByLastUpdate()

        var cachedPodcasts = 0
        var dataUsage = 0L

        // Failures wait here until a server answers: if none does, it is the connection, not the feeds.
        val failures = mutableListOf<Pair<PodcastModel, Exception>>()

        for(subscription in subscriptions) {
            val origin = subscription.podcast.origin

            val response = fetchPodcastClient.fetch(
                origin = origin,
                lastModified = subscription.subscription.cacheLastModified,
                eTag = subscription.subscription.cacheETag,
                contentLength = subscription.subscription.cacheContentLength
            )

            if(enableDebugUpdateNotification) {
                DebugUpdateNotification(subscription, response)
                    .send(context)
            }

            // One bad feed must not stop the ones after it.
            var failure: Exception? = null
            try {
                when(response) {
                    is FetchPodcastClientResult.Success -> {
                        dataUsage += response.fileSize + HEADER_OVERHEAD

                        val episodeIds = db.podcastEpisodes().getEpisodeIds(origin)
                        val podcast = subscription.podcast

                        val newEpisodes = response.rssChannel.items
                            .filter { !episodeIds.contains("$origin:${it.guid}") }
                            .distinctBy { it.guid }
                            .map { it.toPodcastEpisode(podcast = podcast, new = true) }

                        if(subscription.subscription.enableNotifications) for(episode in newEpisodes) NewPodcastEpisodeNotification(
                            podcastTitle = podcast.fetchTitle(),
                            episode = episode,
                            imageBitmap = loadBitmap(response.rssChannel)
                        ).send(context)

                        db.podcastEpisodes()
                            .insertAllAndUpdateNewEpisodesCount(
                                podcast.origin, *newEpisodes.toTypedArray()
                            )
                        newEpisodes.forEach {
                            db.podcastEpisodePlayStates().initState(it.id)
                        }

                        if(subscription.subscription.enableAutoDownload) newEpisodes.forEach {
                            try {
                                DownloadManager.downloadEpisode(
                                    context = context,
                                    db = db,
                                    episodeId = it.id,
                                    auto = true
                                )
                            } catch(e: Exception) {
                                e.printStackTrace()
                            }
                        }

                        db.podcastSubscriptions()
                            .logUpdate(origin = origin)
                        db.podcastSubscriptions()
                            .storeCacheValues(
                                origin = origin,
                                lastModified = response.lastModified,
                                eTag = response.eTag,
                                contentLength = response.contentLength
                            )
                        db.problemSolved(ProblemKind.FEED, origin)
                    }

                    is FetchPodcastClientResult.Unchanged -> {
                        dataUsage += HEADER_OVERHEAD
                        cachedPodcasts += 1

                        db.podcastSubscriptions()
                            .logUpdate(origin = origin)
                        db.problemSolved(ProblemKind.FEED, origin)
                    }

                    is FetchPodcastClientResult.Failure -> {
                        dataUsage += HEADER_OVERHEAD
                        // The client also returns a cancellation as a failure.
                        currentCoroutineContext().ensureActive()
                        failure = response.e
                    }
                }
            } catch(cancelled: CancellationException) {
                throw cancelled
            } catch(e: Exception) {
                failure = e
            }

            if(failure != null && context.isOnline()) failures.add(subscription.podcast to failure)

            if(failure !is IOException) {
                reportFailures(failures)
                failures.clear()
            }
        }

        // With a single failure there is no sign that the connection is to blame.
        if(failures.size == 1) reportFailures(failures)

        // don't log run when only a few podcasts are cached
        // because large requests can mess up avg
        if(cachedPodcasts >= 2) {
            db.statisticsUpdatePodcastRun()
                .log(dataUsage)
        }
    }

    private suspend fun reportFailures(failures: List<Pair<PodcastModel, Exception>>) {
        for((podcast, error) in failures)
            db.reportProblem(ProblemKind.FEED, podcast.origin, podcast.fetchTitle(), error)
    }

    suspend fun loadBitmap(rssChannel: RssChannel): Bitmap? {
        if(rssChannel.image?.url == null) return null

        if(imageBitmapMap.contains(rssChannel.image!!.url))
            return imageBitmapMap[rssChannel.image!!.url]

        val loader = ImageLoader(context)

        val request = ImageRequest.Builder(context)
            .data(rssChannel.image!!.url)
            .allowHardware(false)
            .build()

        val result = loader.execute(request)
        if(result is ErrorResult) {
            result.throwable.printStackTrace()
            return null
        } else if(result is SuccessResult) {
            val bitmap = result.image.toBitmap()
            imageBitmapMap[rssChannel.image!!.url!!] = bitmap
            return bitmap
        }

        return null
    }

}