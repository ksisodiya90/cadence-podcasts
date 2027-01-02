package app.podiumpodcasts.podium.stabilization

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeModel
import app.podiumpodcasts.podium.api.db.model.PodcastModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class VoiceSearchTest {
    @Test fun prefersPodcastNameThenNewestEpisode() = runBlocking(Dispatchers.IO) {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            for (name in listOf("Daily News", "Other")) db.podcasts().insertAll(
                PodcastModel(
                    origin = name, link = "", title = name, description = "", author = "",
                    imageUrl = "", imageSeedColor = 0, languageCode = "", fileSize = 0
                )
            )
            fun episode(id: String, podcast: String, title: String, pubDate: Long) = PodcastEpisodeModel(
                id = id, guid = id, origin = podcast, link = "", title = title, description = "",
                imageUrl = null, author = "", pubDate = pubDate, duration = 60, audioUrl = id,
                podcastTitle = podcast, imageSeedColor = 0
            )
            val episodes = db.podcastEpisodes()
            episodes._insertAll(
                episode("old", "Daily News", "Monday", 1),
                episode("new", "Daily News", "Tuesday", 2),
                episode("mention", "Other", "Why daily news matters", 3)
            )

            assertEquals("new", episodes.findForVoiceSearch("daily news")?.episode?.id)
            assertEquals("mention", episodes.findForVoiceSearch("matters")?.episode?.id)
            assertEquals("mention", episodes.findForVoiceSearch("")?.episode?.id)
            assertNull(episodes.findForVoiceSearch("nothing like this"))
        } finally {
            db.close()
        }
    }
}
