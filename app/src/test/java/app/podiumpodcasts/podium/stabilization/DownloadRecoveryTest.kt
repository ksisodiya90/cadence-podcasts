package app.podiumpodcasts.podium.stabilization

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeDownloadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DownloadRecoveryTest {
    @Test fun recoveryOnlyResetsInterruptedRows() = runBlocking(Dispatchers.IO) {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val downloads = db.podcastEpisodeDownloads()
            for (id in listOf("interrupted", "finished")) {
                downloads.add(id)
                downloads.setState(id, PodcastEpisodeDownloadState.DOWNLOADING.value)
                downloads.setProgress(id, 12L, 32L)
            }
            downloads.setProgress("finished", 32L, 32L)
            downloads.registerDownload("finished", "episode.mp3")
            assertEquals(0, downloads.resetInterrupted("finished"))
            assertEquals(32L, downloads.getSync("finished")!!.progress)
            assertEquals(1, downloads.resetInterrupted("interrupted"))
            val recovered = downloads.getSync("interrupted")!!
            assertEquals(PodcastEpisodeDownloadState.NOT_DOWNLOADED, recovered.parseState())
            assertEquals(0L, recovered.progress)
            assertEquals(0L, recovered.size)
            assertEquals(0, downloads.resetInterrupted("interrupted"))
        } finally {
            db.close()
        }
    }
}
