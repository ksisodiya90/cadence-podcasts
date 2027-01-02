package app.podiumpodcasts.podium.stabilization

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.podiumpodcasts.podium.api.db.ALL_MIGRATIONS
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.MomentModel
import app.podiumpodcasts.podium.api.rss.TranscriptCue
import app.podiumpodcasts.podium.ui.component.media.heardLine
import app.podiumpodcasts.podium.ui.component.media.momentText
import app.podiumpodcasts.podium.ui.route.moments.momentShareText
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MomentsTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun open() = Room.databaseBuilder(context, AppDatabase::class.java, "moments-test.db")
        .addMigrations(*ALL_MIGRATIONS)
        .build()

    private fun moment(startMs: Long, note: String = "") = MomentModel(
        episodeId = "e", episodeTitle = "Episode", podcastTitle = "Podcast", imageUrl = null,
        startMs = startMs, text = "A line.", note = note
    )

    @Test fun updatingFromVersion15KeepsDataAndAddsMoments() = runBlocking {
        open().apply { podcastEpisodeDownloads().add("kept"); close() }
        SQLiteDatabase.openDatabase(context.getDatabasePath("moments-test.db").path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("DROP TABLE moment")
            it.version = 15
        }
        val db = open() // Room checks the migrated table against the model here
        assertEquals("kept", db.podcastEpisodeDownloads().getSync("kept")?.episodeId)
        db.moments().add(moment(1))
        assertEquals(1, db.moments().count().first())
        db.close()
    }

    @Test fun aLineIsSavedOnceAndANoteIsNeverLostByAQuickTap() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val dao = db.moments()
        assertTrue(dao.add(moment(1)) != -1L)
        assertEquals(-1L, dao.add(moment(1)))
        dao.setNote(dao.all().first().single().id, "mine")
        assertEquals(0, dao.deleteWithoutNote("e", 1))

        val noted = dao.all().first().single()
        dao.delete(noted)
        dao.add(noted) // undo
        assertEquals("mine", dao.all().first().single().note)

        dao.setNote(noted.id, "")
        assertEquals(1, dao.deleteWithoutNote("e", 1))
        assertEquals(emptyList<Long>(), dao.startsIn("e").first())
        db.close()
    }

    private val cues = listOf("We start here.", "This sentence is", "cut in two.", "Then more.")
        .mapIndexed { i, text -> TranscriptCue(i * 5_000L, i * 5_000L + 4_000L, text = text) }

    @Test fun textRunsToTheEndOfTheSentence() {
        assertEquals("This sentence is cut in two.", momentText(cues, 1))
        assertEquals("Then more.", momentText(cues, 3))
    }

    @Test fun savingWhileListeningTakesTheSentenceJustHeard() {
        assertEquals(1, heardLine(cues, 14_000)) // in "cut in two.", so from the start of that sentence
        assertEquals(1, heardLine(cues, 16_000)) // the next line has only just begun
        assertEquals(3, heardLine(cues, 19_000))
        assertEquals(0, heardLine(cues, 1_000))
        assertNull(heardLine(cues, 60_000)) // nobody has spoken for a while
        assertNull(heardLine(emptyList(), 1_000))
    }

    @Test fun sharedTextLeavesOutThePrivateNote() {
        assertEquals("“A line.”\n\nEpisode · Podcast · 01:05", momentShareText(moment(65_000, note = "secret")))
    }
}
