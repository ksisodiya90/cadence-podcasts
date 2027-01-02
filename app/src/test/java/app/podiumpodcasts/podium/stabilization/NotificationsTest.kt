package app.podiumpodcasts.podium.stabilization

import android.app.Application
import android.app.NotificationManager
import android.provider.Settings
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeModel
import app.podiumpodcasts.podium.api.db.model.PodcastModel
import app.podiumpodcasts.podium.background.notification.NewPodcastEpisodeNotification
import app.podiumpodcasts.podium.ui.route.settings.pane.AlertBlock
import app.podiumpodcasts.podium.ui.route.settings.pane.alertBlock
import app.podiumpodcasts.podium.ui.route.settings.pane.byDisplayedTitle
import app.podiumpodcasts.podium.ui.route.settings.pane.settingsIntent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class NotificationsTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun podcast(title: String, overrideTitle: String = "") = PodcastModel(
        origin = title, link = "", title = title, description = "", author = "", imageUrl = "",
        imageSeedColor = 0, languageCode = "", fileSize = 0, overrideTitle = overrideTitle
    )

    @Test fun showsAreSortedByTheTitleOnScreenAndSwitchTogetherOrAlone() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val dao = db.podcastSubscriptions()
        suspend fun shows() = dao.all().first().byDisplayedTitle()
        suspend fun alerts() = shows().map { it.subscription.enableNotifications }

        db.podcasts().insertAll(
            podcast("Zebra"), podcast("berlin"), podcast("Älter"), podcast("Yellow", overrideTitle = "Cinema"),
            podcast("Not subscribed")
        )
        listOf("Zebra", "berlin", "Älter", "Yellow").forEach { dao.subscribe(it) }
        assertEquals(listOf("Älter", "berlin", "Cinema", "Zebra"), shows().map { it.podcast.fetchTitle() })

        assertEquals(List(4) { false }, alerts())
        dao.setNotificationsForAll(true)
        assertEquals(List(4) { true }, alerts())
        dao.disableNotifications("berlin")
        assertEquals(listOf(true, false, true, true), alerts())
        dao.setNotificationsForAll(false)
        assertEquals(List(4) { false }, alerts())
        db.close()
    }

    @Test fun onlyARealBlockIsReportedAndOpensTheMatchingSettings() {
        val manager = context.getSystemService(NotificationManager::class.java)
        assertNull(alertBlock(context)) // no alert was sent yet, so the channel does not exist

        val episode = PodcastEpisodeModel(
            id = "e", guid = "e", origin = "o", link = "", title = "", description = "", imageUrl = null,
            author = "", pubDate = 0, duration = 0, audioUrl = "", podcastTitle = "", imageSeedColor = 0
        )
        val channel = NewPodcastEpisodeNotification("", episode).createChannel(context)
        channel.importance = NotificationManager.IMPORTANCE_NONE
        manager.createNotificationChannel(channel)
        assertEquals(AlertBlock.CHANNEL, alertBlock(context))
        val intent = AlertBlock.CHANNEL.settingsIntent(context)
        assertEquals(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, intent.action)
        assertEquals(channel.id, intent.getStringExtra(Settings.EXTRA_CHANNEL_ID))
        assertEquals(context.packageName, intent.getStringExtra(Settings.EXTRA_APP_PACKAGE))

        shadowOf(manager).setNotificationsEnabled(false)
        assertEquals(AlertBlock.APP, alertBlock(context))
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, AlertBlock.APP.settingsIntent(context).action)
    }
}
