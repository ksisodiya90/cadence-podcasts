package app.podiumpodcasts.podium.stabilization

import app.podiumpodcasts.podium.background.PlaybackCheckpoint
import app.podiumpodcasts.podium.background.PlaybackCheckpointStore
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PlaybackCheckpointTest {
    @get:Rule val folder = TemporaryFolder()
    private val saved = PlaybackCheckpoint(listOf("a", "b", "a"), 12345L)

    @Test fun restartPreservesOrderAndMilliseconds() {
        val file = folder.newFile()
        PlaybackCheckpointStore(file).save(saved)
        assertEquals(saved, PlaybackCheckpointStore(file).read())
        assertEquals(listOf(1, 2, 1) to 12345L, saved.resolve(mapOf("b" to 2, "a" to 1)))
    }

    @Test fun missingCurrentEpisodeDoesNotTransferOffset() {
        assertEquals(listOf(2) to 0L, saved.resolve(mapOf("b" to 2)))
    }

    @Test fun missingFutureEpisodeKeepsCurrentOffset() {
        assertEquals(listOf(1, 1) to 12345L, saved.resolve(mapOf("a" to 1)))
    }

    @Test fun clearAndCompletionRemoveCheckpoint() {
        val store = PlaybackCheckpointStore(folder.newFile())
        store.save(saved)
        store.save(null)
        assertNull(store.read())
        store.save(saved)
        store.save(PlaybackCheckpoint(emptyList(), 0))
        assertNull(store.read())
    }
}
