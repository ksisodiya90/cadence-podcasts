package app.podiumpodcasts.podium.stabilization

import app.podiumpodcasts.podium.api.rss.TranscriptCue
import app.podiumpodcasts.podium.api.rss.TranscriptWord
import app.podiumpodcasts.podium.ui.component.media.liveTranscriptPhrases
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveTranscriptPhrasesTest {

    private fun spoken(text: String, startMs: Long = 0L) = text.split(" ").mapIndexed { i, w ->
        TranscriptWord(w, startMs + i * 300L, startMs + i * 300L + 250L)
    }.let { TranscriptCue(it.first().startMs, it.last().endMs, text = text, words = it) }

    @Test fun longCueWithoutPunctuationIsSplitEvenlyAndLosesNothing() {
        val text = "They the surgeons a took my appendix out he again later will knows is definitely it was definitely going to be a good story"
        val phrases = liveTranscriptPhrases(listOf(spoken(text)))
        assertEquals(text, phrases.joinToString(" ") { it.text })
        assertEquals(3, phrases.size)
        assertTrue(phrases.all { it.text.length in 30..65 })
        assertTrue(phrases.zipWithNext().all { (a, b) -> a.endMs <= b.startMs })
    }

    @Test fun breaksAtSentenceEndsPausesAndSpeakers() {
        val phrases = liveTranscriptPhrases(
            listOf(
                spoken("This is the very first sentence. And here is another one"),
                spoken("after a long break", startMs = 10_000L),
                spoken("someone else talks", startMs = 11_300L).copy(speaker = "Ben")
            )
        )
        assertEquals(
            listOf("This is the very first sentence.", "And here is another one", "after a long break", "someone else talks"),
            phrases.map { it.text }
        )
        assertEquals("Ben", phrases.last().speaker)
    }

    @Test fun shortPauseBreaksOnlyOnceAPhraseIsLongEnough() {
        val first = spoken("so the whole thing started in")
        val next = spoken("a garage", startMs = first.endMs + 400L)
        val last = spoken("in california", startMs = next.endMs + 400L)
        assertEquals(
            listOf("so the whole thing started in", "a garage in california"),
            liveTranscriptPhrases(listOf(first, next, last)).map { it.text }
        )
    }

    @Test fun shortPublisherCuesJoinIntoOneSentence() {
        val phrases = liveTranscriptPhrases(
            listOf(
                TranscriptCue(1_000L, 2_000L, text = "Welcome back to"),
                TranscriptCue(2_000L, 3_000L, text = "the podcast everyone.")
            )
        )
        assertEquals(listOf("Welcome back to the podcast everyone."), phrases.map { it.text })
        assertEquals(1_000L, phrases[0].startMs)
        assertEquals(2_000L, phrases[0].words[3].startMs)
    }

    @Test fun estimatedWordsNeverRunPastTheNextCue() {
        val phrases = liveTranscriptPhrases(
            listOf(
                TranscriptCue(0L, 5_000L, text = "A long paragraph that the publisher timed badly ".repeat(6).trim()),
                TranscriptCue(4_000L, 9_000L, text = "Next paragraph.")
            )
        )
        assertTrue(phrases.zipWithNext().all { (a, b) -> a.startMs <= b.startMs })
        assertTrue(phrases.flatMap { it.words }.zipWithNext().all { (a, b) -> a.endMs <= b.startMs })
    }

    @Test fun nothingInNothingOut() = assertTrue(liveTranscriptPhrases(emptyList()).isEmpty())
}
