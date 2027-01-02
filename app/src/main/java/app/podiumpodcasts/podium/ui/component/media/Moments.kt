package app.podiumpodcasts.podium.ui.component.media

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.MomentModel
import app.podiumpodcasts.podium.api.rss.TranscriptCue
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private const val REACTION_MS = 3_000L
private const val MAX_SILENCE_MS = 10_000L
private const val ENOUGH_TEXT = 120

private fun TranscriptCue.endsSentence() = text.trimEnd().lastOrNull()?.let { it in ".?!…" } == true

/** The text from line [index] to the end of its sentence; transcript lines are often only a few words. */
internal fun momentText(cues: List<TranscriptCue>, index: Int): String {
    var end = index
    var length = cues[index].text.length
    while (end < cues.lastIndex && length < ENOUGH_TEXT && !cues[end].endsSentence()) length += cues[++end].text.length
    return cues.subList(index, end + 1).joinToString(" ") { it.text.trim() }
}

/**
 * Where the sentence that was just heard starts, or null if nobody is speaking. People react a
 * moment late, so right after a line starts this is still the one before it.
 */
internal fun heardLine(cues: List<TranscriptCue>, positionMs: Long): Int? {
    var index = cues.indexOfLast { it.startMs <= (positionMs - REACTION_MS).coerceAtLeast(0L) }
    if (index < 0 || positionMs - cues[index].endMs > MAX_SILENCE_MS) return null
    var length = cues[index].text.length
    while (index > 0 && length < ENOUGH_TEXT && !cues[index - 1].endsSentence()) length += cues[--index].text.length
    return index
}

/** The start times of the lines saved from one episode. */
@Composable
internal fun savedMomentStarts(episodeId: String?): Set<Long> {
    val db = LocalDatabase.current
    val starts by remember(episodeId) {
        episodeId?.let { db.moments().startsIn(it) } ?: flowOf(emptyList())
    }.collectAsState(emptyList())
    return remember(starts) { starts.toSet() }
}

/** Saves a moment. If it is already saved, [removeIfSaved] takes it out again. */
@Composable
internal fun rememberMomentSaver(removeIfSaved: Boolean): (MomentModel) -> Unit {
    val db = LocalDatabase.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return { moment ->
        scope.launch {
            val message = when {
                db.moments().add(moment) != -1L -> R.string.moment_saved
                !removeIfSaved -> R.string.moment_already_saved
                db.moments().deleteWithoutNote(moment.episodeId, moment.startMs) > 0 -> R.string.moment_removed
                else -> R.string.moment_has_note
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
}
