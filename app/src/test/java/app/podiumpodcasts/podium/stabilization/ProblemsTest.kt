package app.podiumpodcasts.podium.stabilization

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeModel
import app.podiumpodcasts.podium.api.db.model.PodcastModel
import app.podiumpodcasts.podium.api.db.model.ProblemKind
import app.podiumpodcasts.podium.api.download.DownloadStatusException
import app.podiumpodcasts.podium.api.rss.FetchPodcastClient
import app.podiumpodcasts.podium.background.problemMessage
import app.podiumpodcasts.podium.background.reportProblem
import app.podiumpodcasts.podium.background.work.PodcastUpdateWork
import app.podiumpodcasts.podium.manager.SubscriptionManager
import app.podiumpodcasts.podium.ui.route.problems.problemReason
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private const val UNREACHABLE = "https://unreachable.example/feed"
private const val GONE = "https://gone.example/feed"
private const val WORKING = "https://working.example/feed"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ProblemsTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()

    private val rss = """<?xml version="1.0"?><rss version="2.0"><channel><title>Show</title>
        <link>https://working.example</link><description>d</description></channel></rss>"""

    @After fun close() = db.close()

    private suspend fun subscribe(origin: String, lastUpdate: Long) {
        db.podcasts().insertAll(
            PodcastModel(
                origin = origin, link = "", title = origin, description = "", author = "",
                imageUrl = "", imageSeedColor = 0, languageCode = "", fileSize = 0
            )
        )
        db.podcastSubscriptions().subscribe(origin)
        db.podcastSubscriptions().logUpdate(origin, lastUpdate) // feeds are updated in this order
    }

    private fun setOnline(online: Boolean) {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val capabilities = ShadowNetworkCapabilities.newInstance()
        if (online) shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        shadowOf(manager).setNetworkCapabilities(manager.activeNetwork, capabilities)
    }

    /** Updates all feeds; the hosts in [working] answer, gone.example says 404, the rest can't be reached. */
    private suspend fun update(vararg working: String) = PodcastUpdateWork(
        context, db,
        fetchPodcastClient = FetchPodcastClient(HttpClient(MockEngine { request ->
            when (request.url.host) {
                in working -> respond(rss)
                "gone.example" -> respondError(HttpStatusCode.NotFound)
                else -> throw UnknownHostException(request.url.host)
            }
        }))
    ).doWork()

    private suspend fun problems() = db.problems().all().first().map { it.subject }.toSet()

    @Test fun aBrokenFeedIsListedUntilItWorksAgain() = runBlocking(Dispatchers.IO) {
        subscribe(UNREACHABLE, 1)
        subscribe(GONE, 2)
        subscribe(WORKING, 3)
        setOnline(true)

        update("working.example")
        assertEquals(setOf(UNREACHABLE, GONE), problems())

        update("working.example", "gone.example", "unreachable.example")
        assertEquals(emptySet<String>(), problems())
    }

    @Test fun aLostConnectionIsNotBlamedOnTheFeeds() = runBlocking(Dispatchers.IO) {
        subscribe(UNREACHABLE, 1)
        subscribe(WORKING, 2)

        setOnline(false)
        update()
        assertEquals(emptySet<String>(), problems())

        setOnline(true) // Android has not noticed yet that nothing gets through
        update()
        assertEquals(emptySet<String>(), problems())
    }

    @Test fun serversWithoutHeadAndFeedsWithRepeatedEpisodesStillUpdate() = runBlocking(Dispatchers.IO) {
        subscribe(WORKING, 1)
        setOnline(true)
        val episode = "<item><guid>1</guid><title>Once</title></item>"
        PodcastUpdateWork(context, db, fetchPodcastClient = FetchPodcastClient(HttpClient(MockEngine { request ->
            if (request.method == HttpMethod.Head) respondError(HttpStatusCode.MethodNotAllowed)
            else respond(rss.replace("</channel>", "$episode$episode</channel>"))
        }))).doWork()

        assertEquals(listOf("$WORKING:1"), db.podcastEpisodes().getEpisodeIds(WORKING))
        assertEquals(emptySet<String>(), problems())
    }

    @Test fun nothingStaleIsListedOrCounted() = runBlocking(Dispatchers.IO) {
        subscribe(WORKING, 1)
        for (id in listOf("finished", "deleted")) {
            db.podcastEpisodes()._insertAll(
                PodcastEpisodeModel(
                    id = id, guid = id, origin = WORKING, link = "", title = id, description = "",
                    imageUrl = null, author = "", pubDate = 0, duration = 60, audioUrl = id,
                    podcastTitle = WORKING, imageSeedColor = 0
                )
            )
            db.podcastEpisodeDownloads().add(id)
            db.reportProblem(ProblemKind.DOWNLOAD, id, id, IOException())
        }
        db.reportProblem(ProblemKind.FEED, WORKING, "Show", IOException())
        db.reportProblem(ProblemKind.SYNC, "", "", IOException())
        assertEquals(4, db.problems().count().first())

        db.podcastEpisodeDownloads().registerDownload("finished", "finished.mp3")
        db.podcastEpisodes().delete("deleted")
        assertEquals(setOf(WORKING, ""), problems())

        SubscriptionManager(db).unsubscribe(WORKING)
        assertEquals(1, db.problems().count().first())
    }

    @Test fun errorsGetAPlainExplanation() {
        fun reason(kind: ProblemKind, error: Exception) = problemReason(kind, problemMessage(error))

        assertEquals(
            R.string.problems_reason_not_found_feed,
            reason(ProblemKind.FEED, Exception("UNHANDLED STATUS CODE 404 Not Found"))
        )
        assertEquals(R.string.problems_reason_server, reason(ProblemKind.DOWNLOAD, DownloadStatusException(503)))
        assertEquals(R.string.problems_reason_refused, reason(ProblemKind.DOWNLOAD, DownloadStatusException(403)))
        assertEquals(R.string.problems_reason_sign_in, problemReason(ProblemKind.SYNC, "HTTP 401"))
        assertEquals(R.string.problems_reason_timeout, reason(ProblemKind.SYNC, SocketTimeoutException()))
        assertEquals(R.string.problems_reason_unreachable, reason(ProblemKind.FEED, UnknownHostException("a.example")))
        assertEquals(
            R.string.problems_reason_space,
            reason(ProblemKind.DOWNLOAD, IOException("write failed", IOException("ENOSPC (No space left on device)")))
        )
        assertEquals(R.string.problems_reason_unknown, reason(ProblemKind.SYNC, IllegalStateException()))
    }
}
