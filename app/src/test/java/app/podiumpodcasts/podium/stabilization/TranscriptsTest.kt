package app.podiumpodcasts.podium.stabilization

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeModel
import app.podiumpodcasts.podium.api.db.model.PodcastModel
import app.podiumpodcasts.podium.api.transcription.LocalTranscriptStore
import app.podiumpodcasts.podium.api.transcription.StoredLocalTranscript
import app.podiumpodcasts.podium.api.transcription.StoredTranscriptCue
import app.podiumpodcasts.podium.ui.route.transcripts.MAX_HITS
import app.podiumpodcasts.podium.ui.route.transcripts.MAX_HITS_PER_EPISODE
import app.podiumpodcasts.podium.ui.route.transcripts.TranscriptHit
import app.podiumpodcasts.podium.ui.route.transcripts.findHits
import app.podiumpodcasts.podium.ui.route.transcripts.loadTranscripts
import app.podiumpodcasts.podium.ui.route.transcripts.searchTranscripts
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TranscriptsTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()

    @After fun close() {
        LocalTranscriptStore.clearAllLocalTranscripts(context)
        db.close()
    }

    private fun cues(vararg lines: String) = lines.mapIndexed { i, text ->
        StoredTranscriptCue(i * 5_000L, i * 5_000L + 4_000L, text)
    }

    private fun save(episodeId: String, createdAtMs: Long, vararg lines: String) =
        LocalTranscriptStore.saveLocalTranscript(
            context, StoredLocalTranscript(episodeId, "test", createdAtMs, cues(*lines), emptyList())
        )

    private suspend fun addEpisodes(vararg ids: String) {
        db.podcasts().insertAll(
            PodcastModel(
                origin = "show", link = "", title = "Show", description = "", author = "",
                imageUrl = "", imageSeedColor = 0, languageCode = "", fileSize = 0
            )
        )
        ids.forEach {
            db.podcastEpisodes()._insertAll(
                PodcastEpisodeModel(
                    id = it, guid = it, origin = "show", link = "", title = it, description = "", imageUrl = null,
                    author = "", pubDate = 0, duration = 60, audioUrl = it, podcastTitle = "Show", imageSeedColor = 0
                )
            )
        }
    }

    @Test fun matchesIgnoreCaseAndRunOnIntoTheNextLine() {
        val cues = cues("We start here", "the most", "careful hackers", "start again")
        assertEquals(listOf(0, 3), findHits(cues, "START").map { it.cueIndex })
        assertEquals(listOf(TranscriptHit(1, 5_000, "the most careful hackers")), findHits(cues, "most careful"))
        // Found once, in its own line, not also from the line before
        assertEquals(listOf(TranscriptHit(2, 10_000, "careful hackers")), findHits(cues, "careful"))
        assertEquals(emptyList<TranscriptHit>(), findHits(cues, "absent"))
    }

    @Test fun listIsNewestFirstAndSurvivesMissingEpisodesAndBrokenFiles() = runBlocking {
        addEpisodes("old", "new")
        save("old", 1_000, "hello")
        save("new", 3_000, "hello")
        save("gone", 2_000, "hello")
        LocalTranscriptStore.transcriptFile(context, "broken").writeText("{\"episodeId\":")

        val entries = loadTranscripts(context, db)
        assertEquals(listOf("new", "gone", "old"), entries.map { it.saved.episodeId })
        assertNull(entries[1].bundle)

        val results = searchTranscripts(context, entries, "hello").last()
        assertEquals(listOf("new", "old"), results.matches.map { it.bundle.episode.id })
        assertTrue(results.done)
        assertFalse(results.capped)
    }

    @Test fun hitsAreCappedPerEpisodeAndOverall() = runBlocking {
        val ids = (0..MAX_HITS / MAX_HITS_PER_EPISODE).map { "e$it" } // one more than fits
        addEpisodes(*ids.toTypedArray())
        val lines = Array(MAX_HITS_PER_EPISODE + 2) { "hello" }
        ids.forEachIndexed { i, id -> save(id, i.toLong(), *lines) }

        val results = searchTranscripts(context, loadTranscripts(context, db), "hello").last()
        assertEquals(MAX_HITS, results.matches.sumOf { it.hits.size })
        assertEquals(MAX_HITS_PER_EPISODE + 2, results.matches.first().total)
        assertTrue(results.capped)
    }
}
