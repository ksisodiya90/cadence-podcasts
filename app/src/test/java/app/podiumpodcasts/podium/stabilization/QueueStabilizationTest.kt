package app.podiumpodcasts.podium.stabilization

import app.podiumpodcasts.podium.ui.vm.findRemovableQueueIndex
import org.junit.Assert.*
import org.junit.Test

class QueueStabilizationTest {
    @Test fun emptyQueueNeverIndexes() {
        assertNull(findRemovableQueueIndex(0, -1, "missing") { error("Must not read an empty queue") })
    }
    @Test fun missingEpisodeNeverIndexesPastEnd() {
        val queue = listOf("current", "next")
        assertNull(findRemovableQueueIndex(queue.size, 0, "missing", queue::get))
    }
    @Test fun currentlyPlayingEpisodeCannotBeRemoved() {
        val queue = listOf("current", "next")
        assertNull(findRemovableQueueIndex(queue.size, 0, "current", queue::get))
    }
    @Test fun matchingUpcomingEpisodeCanBeRemoved() {
        val queue = listOf("current", "next")
        assertEquals(1, findRemovableQueueIndex(queue.size, 0, "next", queue::get))
    }
}
