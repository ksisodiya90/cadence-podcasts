package app.podiumpodcasts.podium.ui.component.media

import app.podiumpodcasts.podium.api.rss.TranscriptCue
import app.podiumpodcasts.podium.api.rss.TranscriptWord

private const val MIN_SENTENCE_CHARS = 24
private const val SHORT_PAUSE_MS = 350L
private const val PAUSE_MS = 850L
private const val SPEECH_MS_PER_CHAR = 65L
private val SENTENCE_END = Regex("[.!?…][\"'”’)]*$")

/**
 * Regroups synced cues into phrases short enough to show in full on the player. Breaks at sentence
 * ends, pauses and speaker changes; a longer stretch is split evenly so no word is left on its own.
 */
internal fun liveTranscriptPhrases(cues: List<TranscriptCue>, maxChars: Int = 60): List<TranscriptCue> {
    val phrases = mutableListOf<TranscriptCue>()
    val run = mutableListOf<TranscriptWord>()
    var runChars = 0
    var speaker: String? = null

    fun flush() {
        if (run.isEmpty()) return
        val parts = (runChars + maxChars - 1) / maxChars
        var before = 0
        run.groupBy { word -> (before * parts / runChars).also { before += word.word.length + 1 } }
            .values.forEach { words ->
                phrases += TranscriptCue(
                    startMs = words.first().startMs,
                    endMs = words.last().endMs,
                    speaker = speaker,
                    text = words.joinToString(" ") { it.word },
                    words = words
                )
            }
        run.clear()
        runChars = 0
    }

    cues.forEachIndexed { index, cue ->
        if (cue.speaker != null && cue.speaker != speaker) {
            flush()
            speaker = cue.speaker
        }
        val words = cue.words.ifEmpty { estimateWords(cue, cues.getOrNull(index + 1)?.startMs) }
        words.forEach { word ->
            val pauseMs = if (run.isEmpty()) 0L else word.startMs - run.last().endMs
            if (pauseMs >= PAUSE_MS || (pauseMs >= SHORT_PAUSE_MS && runChars >= MIN_SENTENCE_CHARS)) flush()
            run += word
            runChars += word.word.length + 1
            if (runChars >= MIN_SENTENCE_CHARS && SENTENCE_END.containsMatchIn(word.word)) flush()
        }
    }
    flush()
    return phrases
}

/** Publisher transcripts only time whole cues, so spread the words over the cue by their length. */
private fun estimateWords(cue: TranscriptCue, nextStartMs: Long?): List<TranscriptWord> {
    val words = cue.text.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val chars = words.sumOf { it.length }.coerceAtLeast(1)
    val endMs = maxOf(cue.endMs, cue.startMs + chars * SPEECH_MS_PER_CHAR)
        .coerceAtMost(nextStartMs ?: Long.MAX_VALUE)
        .coerceAtLeast(cue.startMs + 1)
    var before = 0
    fun timeAt(position: Int) = cue.startMs + (endMs - cue.startMs) * position / chars
    return words.map { word ->
        val start = timeAt(before)
        before += word.length
        TranscriptWord(word = word, startMs = start, endMs = timeAt(before))
    }
}
