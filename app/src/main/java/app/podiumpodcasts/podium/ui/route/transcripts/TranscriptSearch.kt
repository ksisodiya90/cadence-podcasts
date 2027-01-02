package app.podiumpodcasts.podium.ui.route.transcripts

import android.content.Context
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeBundle
import app.podiumpodcasts.podium.api.transcription.LocalTranscriptStore
import app.podiumpodcasts.podium.api.transcription.SavedTranscript
import app.podiumpodcasts.podium.api.transcription.StoredTranscriptCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

internal const val MAX_HITS_PER_EPISODE = 5
internal const val MAX_HITS = 100

/** [bundle] is null when the episode is no longer in the library. */
internal data class TranscriptEntry(
    val saved: SavedTranscript,
    val bundle: PodcastEpisodeBundle?
)

internal data class TranscriptHit(
    val cueIndex: Int,
    val startMs: Long,
    val text: String
)

/** The first [hits] in one episode, out of [total]. */
internal data class TranscriptMatches(
    val bundle: PodcastEpisodeBundle,
    val hits: List<TranscriptHit>,
    val total: Int
)

internal data class TranscriptSearchResults(
    val query: String,
    val matches: List<TranscriptMatches>,
    val done: Boolean = false,
    val capped: Boolean = false
)

internal suspend fun loadTranscripts(
    context: Context,
    db: AppDatabase
): List<TranscriptEntry> = withContext(Dispatchers.IO) {
    val saved = LocalTranscriptStore.savedTranscripts(context)
    val bundles = saved.map { it.episodeId }
        .chunked(500) // older phones allow 999 values in one query
        .flatMap { db.podcastEpisodes().getQueueEpisodes(it) }
        .associateBy { it.episode.id }
    saved.map { TranscriptEntry(it, bundles[it.episodeId]) }
}

/**
 * Searches one file at a time, so only one transcript is ever in memory, and emits what was found so far after each.
 * Transcripts without an episode are left out: there is nothing to open.
 */
internal fun searchTranscripts(
    context: Context,
    entries: List<TranscriptEntry>,
    query: String
): Flow<TranscriptSearchResults> = flow {
    val found = mutableListOf<TranscriptMatches>()
    var shown = 0
    var capped = false

    for (entry in entries) {
        val bundle = entry.bundle ?: continue
        if (shown >= MAX_HITS) {
            capped = true
            break
        }
        val hits = LocalTranscriptStore.loadLocalTranscript(context, entry.saved.episodeId)
            ?.let { findHits(it.cues, query) }
            .orEmpty()
        if (hits.isNotEmpty()) {
            val first = hits.take(MAX_HITS_PER_EPISODE)
            shown += first.size
            found += TranscriptMatches(bundle, first, hits.size)
        }
        emit(TranscriptSearchResults(query, found.toList()))
    }
    emit(TranscriptSearchResults(query, found.toList(), done = true, capped = capped))
}.flowOn(Dispatchers.IO)

/** One hit for each line in which a match begins. A match that runs on into the next line shows both. */
internal fun findHits(
    cues: List<StoredTranscriptCue>,
    query: String
): List<TranscriptHit> = cues.mapIndexedNotNull { index, cue ->
    val joined = cues.getOrNull(index + 1)?.let { "${cue.text} ${it.text}" } ?: cue.text
    val at = joined.indexOf(query, ignoreCase = true)
    when {
        at < 0 || at >= cue.text.length -> null
        at + query.length <= cue.text.length -> TranscriptHit(index, cue.startMs, cue.text)
        else -> TranscriptHit(index, cue.startMs, joined)
    }
}
