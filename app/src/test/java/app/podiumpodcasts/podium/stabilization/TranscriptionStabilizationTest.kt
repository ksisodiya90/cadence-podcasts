package app.podiumpodcasts.podium.stabilization

import app.podiumpodcasts.podium.api.transcription.TranscriptionStatusRegistry
import app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class TranscriptionStabilizationTest {
    @Test fun simultaneousEpisodeUpdatesDoNotOverwriteEachOther() = runBlocking {
        val registry = TranscriptionStatusRegistry()
        val ids = (0 until 150).map { "stabilization-test-$it" }
        try {
            coroutineScope {
                ids.forEach { id -> launch(Dispatchers.Default) { registry.updateState(id, LocalTranscriptionState.Queued) } }
            }
            assertTrue(ids.all { registry.states.value[it] == LocalTranscriptionState.Queued })
            assertTrue(LocalTranscriptionState.Queued.isActive)
            coroutineScope {
                ids.forEach { id -> launch(Dispatchers.Default) { registry.clearState(id) } }
            }
            assertTrue(ids.none { registry.states.value.containsKey(it) })
        } finally {
            ids.forEach { registry.clearState(it) }
        }
    }
}
