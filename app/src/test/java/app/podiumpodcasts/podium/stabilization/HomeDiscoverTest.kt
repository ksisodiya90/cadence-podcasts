package app.podiumpodcasts.podium.stabilization

import app.podiumpodcasts.podium.ui.route.discover.cleanSearchHistory
import app.podiumpodcasts.podium.ui.route.home.heroProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeDiscoverTest {
    @Test fun unknownPlayerDurationKeepsSavedProgress() {
        // The player reports 1 ms until the real duration is known.
        assertEquals(0.5f, heroProgress(live = 1_800_000f, playerDurationMs = 1L, savedSeconds = 1800, episodeSeconds = 3600), 0f)
    }
    @Test fun knownPlayerDurationUsesLiveProgress() {
        assertEquals(0.75f, heroProgress(live = 0.75f, playerDurationMs = 3_600_000L, savedSeconds = 1800, episodeSeconds = 3600), 0f)
    }
    @Test fun missingEpisodeDurationHasNoProgress() {
        assertEquals(0f, heroProgress(live = null, playerDurationMs = 1L, savedSeconds = 30, episodeSeconds = 0), 0f)
    }
    @Test fun historyMovesRepeatedTermToFrontAndKeepsFive() {
        assertEquals(listOf("news", "a", "b", "c", "d"), cleanSearchHistory(listOf(" news ", "a", "News", "b", "", "c", "d", "e")))
    }
    @Test fun historyNeverKeepsLinks() {
        assertEquals(listOf("history"), cleanSearchHistory(listOf("https://example.com/feed?token=x", "example.com/feed", "example.com?token=x", "history")))
    }
}
