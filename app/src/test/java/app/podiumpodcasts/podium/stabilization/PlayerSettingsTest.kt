package app.podiumpodcasts.podium.stabilization

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.podiumpodcasts.podium.PlayerButton
import app.podiumpodcasts.podium.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PlayerSettingsTest {
    private val player = SettingsRepository(ApplicationProvider.getApplicationContext<Context>()).player

    @Test fun everythingStartsAsBeforeAndChoicesAreKept() = runBlocking {
        assertEquals(emptySet<PlayerButton>(), player.hiddenButtons.first())
        assertEquals(1, player.liveSentences.first())
        assertFalse(player.showLiveTranscript.first())

        player.setButtonVisible(PlayerButton.SPEED, false)
        player.setButtonVisible(PlayerButton.UP_NEXT, false)
        player.setButtonVisible(PlayerButton.SPEED, true)
        player.setLiveSentences(3)
        assertEquals(setOf(PlayerButton.UP_NEXT), player.hiddenButtons.first())
        assertEquals(3, player.liveSentences.first())

        // Leave the shared store clean for other tests
        player.setButtonVisible(PlayerButton.UP_NEXT, true)
        player.setLiveSentences(1)
        Unit
    }
}
