package app.podiumpodcasts.podium.stabilization

import android.app.Application
import android.os.Looper
import androidx.media3.common.PlaybackException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeModel
import app.podiumpodcasts.podium.api.db.model.PodcastModel
import app.podiumpodcasts.podium.api.opml.model.OpmlFile
import app.podiumpodcasts.podium.api.opml.model.OpmlOutline
import app.podiumpodcasts.podium.api.rss.FetchPodcastClient
import app.podiumpodcasts.podium.manager.PodcastManager
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel
import app.podiumpodcasts.podium.ui.vm.importing.OpmlImportingViewModel
import app.podiumpodcasts.podium.ui.vm.importing.State
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private const val DEAD = "https://dead.example/feed"
private const val GOOD = "https://good.example/feed"
private const val OWNED = "https://owned.example/feed"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ReliabilityTest {
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Application>(), AppDatabase::class.java
    ).build()

    private val rss = """<?xml version="1.0"?><rss version="2.0"><channel><title>Good show</title>
        <link>https://good.example</link><description>d</description>
        <item><title>One</title><guid>1</guid><enclosure url="https://good.example/1.mp3" type="audio/mpeg" length="1"/></item>
        </channel></rss>"""

    private val manager = PodcastManager(db, FetchPodcastClient(HttpClient(MockEngine { request ->
        if (request.url.host == "good.example") respond(rss) else respondError(HttpStatusCode.NotFound)
    })))

    @After fun close() = db.close()

    private suspend fun addPodcast(origin: String) = db.podcasts().insertAll(
        PodcastModel(
            origin = origin, link = "", title = origin, description = "", author = "",
            imageUrl = "", imageSeedColor = 0, languageCode = "", fileSize = 0
        )
    )

    @Test fun importSkipsDeadFeedsAndSubscribesTheRest() {
        runBlocking(Dispatchers.IO) { addPodcast(OWNED) }
        val vm = OpmlImportingViewModel()
        val podcasts = listOf(DEAD to "Dead show", GOOD to "Good show", OWNED to "Owned show")
            .map { (url, name) -> OpmlOutline(text = name, xmlUrl = url) }
        vm.state.value = State.SelectOutlines("Shows", null, podcasts)
        vm.selectedOrigins.addAll(podcasts.map { it.xmlUrl!! })
        vm.add(manager)

        val deadline = System.currentTimeMillis() + 15_000
        while (vm.state.value !is State.Done && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }

        assertEquals(State.Done(listOf("Dead show")), vm.state.value)
        runBlocking(Dispatchers.IO) {
            assertEquals(setOf(GOOD, OWNED), db.podcastSubscriptions().allOrigins().toSet())
            assertNotNull(db.podcastEpisodes().findForVoiceSearch("One"))
            assertEquals(setOf(GOOD, OWNED), db.syncActions().allBefore(Long.MAX_VALUE).map { it.origin }.toSet())
        }
    }

    @Test fun deadFeedIsReportedNotThrown() = runBlocking(Dispatchers.IO) {
        assertNull(manager.addAndSubscribe(DEAD))
        assertEquals(GOOD, manager.addAndSubscribe(GOOD))
        assertEquals(GOOD, manager.addAndSubscribe(GOOD))
        assertEquals(listOf(GOOD), db.podcastSubscriptions().allOrigins())
    }

    @Test fun opmlReadsPodcastsInsideFolders() {
        val file = OpmlFile.parse(
            """<?xml version="1.0"?><opml version="1.0"><head><title>Feeds</title></head><body>
            <outline text="feeds"><outline type="rss" text="A" xmlUrl="$GOOD"/>
            <outline text="News"><outline type="rss" text="B" xmlUrl="$DEAD"/></outline></outline>
            <outline type="rss" text="C" xmlUrl="$OWNED"/><outline type="rss" text="A again" xmlUrl="$GOOD"/>
            </body></opml>"""
        )
        assertEquals(listOf("A", "B", "C"), file.podcasts().map { it.text })
        assertEquals(listOf("A", "B", "C"), OpmlFile.parse(file.toString()).podcasts().map { it.text })
    }

    @Test fun waitingDownloadsAreNeverOld() = runBlocking(Dispatchers.IO) {
        addPodcast(OWNED)
        val downloads = db.podcastEpisodeDownloads()
        for (id in listOf("waiting", "old", "recent")) {
            db.podcastEpisodes()._insertAll(
                PodcastEpisodeModel(
                    id = id, guid = id, origin = OWNED, link = "", title = id, description = "",
                    imageUrl = null, author = "", pubDate = 0, duration = 60, audioUrl = id,
                    podcastTitle = OWNED, imageSeedColor = 0
                )
            )
            db.podcastEpisodePlayStates().initState(id)
            downloads.add(id)
        }
        downloads.registerDownload("old", "old.mp3", timestamp = 1_000L)
        downloads.registerDownload("recent", "recent.mp3", timestamp = 9_000L)
        assertEquals(listOf("old"), downloads.getOlderThanSync(5_000L).map { it.episode.id })
    }

    @Test fun playbackErrorIsKeptUntilPlaybackRecovers() {
        val vm = MediaPlayerViewModel()
        val error = PlaybackException("gone", null, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
        vm.listener.onPlayerErrorChanged(error)
        assertEquals(error, vm.playbackError)
        vm.listener.onPlayerErrorChanged(null)
        assertNull(vm.playbackError)
    }
}
