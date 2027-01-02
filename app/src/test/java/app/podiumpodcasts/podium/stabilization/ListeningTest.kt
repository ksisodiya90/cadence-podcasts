package app.podiumpodcasts.podium.stabilization

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.ListeningModel
import app.podiumpodcasts.podium.api.db.model.PodcastModel
import app.podiumpodcasts.podium.background.ListeningClock
import app.podiumpodcasts.podium.background.ListeningShow
import app.podiumpodcasts.podium.background.saveListening
import app.podiumpodcasts.podium.ui.route.listening.listeningMinutes
import app.podiumpodcasts.podium.ui.route.listening.listeningWeek
import app.podiumpodcasts.podium.ui.route.listening.startOfWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ListeningTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val a = ListeningShow("a", "Show A", null)
    private val b = ListeningShow("b", "Show B", null)
    private val monday = LocalDate.of(2027, 1, 4)

    private fun millis(time: String) = LocalDateTime.parse(time).atZone(zone).toInstant().toEpochMilli()
    private fun row(day: LocalDate, origin: String, ms: Long, title: String = origin) =
        ListeningModel(day.toEpochDay(), origin, title, null, ms)

    @Test fun everyStretchIsCountedOnceForTheShowThatWasPlaying() {
        val clock = ListeningClock()
        val noon = millis("2027-01-04T12:00:00")
        fun next(show: ListeningShow?, at: Long) =
            clock.next(show, elapsed = 5_000 + at, now = noon + at, zone = zone).map { it.origin to it.ms }

        assertEquals(emptyList<Pair<String, Long>>(), next(a, 0))
        assertEquals(listOf("a" to 20_000L), next(a, 20_000)) // regular save
        assertEquals(listOf("a" to 5_000L), next(b, 25_000)) // next episode, other show
        assertEquals(listOf("b" to 1_000L), next(null, 26_000)) // paused
        assertEquals(emptyList<Pair<String, Long>>(), next(null, 90_000)) // service stopped
        assertEquals(emptyList<Pair<String, Long>>(), next(a, 95_000)) // the pause doesn't count
        assertEquals(emptyList<Pair<String, Long>>(), next(a, 95_000))
    }

    @Test fun midnightSplitsAStretch() {
        val clock = ListeningClock()
        clock.next(a, elapsed = 0, now = millis("2027-01-04T23:59:50"), zone = zone)
        val rows = clock.next(a, elapsed = 25_000, now = millis("2027-01-05T00:00:15"), zone = zone)
        assertEquals(
            listOf(monday.toEpochDay() to 10_000L, monday.toEpochDay() + 1 to 15_000L),
            rows.map { it.day to it.ms }
        )
    }

    @Test fun savingAddsUpAndUsesTheShowsOwnNameAndCover() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Application>(), AppDatabase::class.java
        ).build()
        db.podcasts().insertAll(
            PodcastModel(
                origin = "a", link = "", title = "Real name", description = "", author = "",
                imageUrl = "cover", imageSeedColor = 0, languageCode = "", fileSize = 0
            )
        )
        db.saveListening(listOf(row(monday, "a", 1_000), row(monday, "gone", 7, "Gone")))
        db.saveListening(listOf(row(monday, "a", 500)))

        val saved = db.listening().since(0).first().associateBy { it.origin }
        assertEquals(ListeningModel(monday.toEpochDay(), "a", "Real name", "cover", 1_500), saved["a"])
        assertEquals("Gone", saved["gone"]?.podcastTitle)
        db.close()
    }

    @Test fun aWeekHasSevenDaysAndItsTopShows() {
        val week = listeningWeek(
            listOf(
                row(monday.minusDays(1), "a", 999),
                row(monday, "a", 10, "Old name"), row(monday, "b", 25),
                row(monday.plusDays(6), "a", 20, "New name"),
                row(monday.plusDays(7), "a", 999)
            ), monday
        )
        assertEquals(listOf(35L, 0L, 0L, 0L, 0L, 0L, 20L), week.days)
        assertEquals(55L, week.total)
        assertEquals(listOf("New name" to 30L, "b" to 25L), week.shows.map { it.podcastTitle to it.ms })
    }

    @Test fun weeksStartWhereTheLocaleSays() {
        assertEquals(monday, startOfWeek(monday.plusDays(6), Locale.GERMANY))
        assertEquals(monday.minusDays(1), startOfWeek(monday, Locale.US))
    }

    @Test fun aFewSecondsAreNotShownAsNothing() {
        assertEquals(listOf(0L, 1L, 1L, 2L), listOf(0L, 5_000L, 119_000L, 120_000L).map(::listeningMinutes))
    }
}
