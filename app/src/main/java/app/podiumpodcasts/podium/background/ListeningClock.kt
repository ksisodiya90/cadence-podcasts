package app.podiumpodcasts.podium.background

import android.os.SystemClock
import android.util.Log
import androidx.media3.common.MediaItem
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.ListeningModel
import app.podiumpodcasts.podium.api.db.model.MediaMetadataExtra
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal data class ListeningShow(val origin: String, val title: String, val imageUrl: String?)

internal fun MediaItem.toListeningShow(): ListeningShow? {
    val origin = mediaMetadata.extras?.getString(MediaMetadataExtra.ORIGIN.name) ?: return null
    return ListeningShow(
        origin = origin,
        title = mediaMetadata.artist?.toString().orEmpty(),
        imageUrl = mediaMetadata.artworkUri?.toString()
    )
}

/** Counts real time while a show plays. Every stretch is handed out exactly once. Use from one thread. */
internal class ListeningClock {
    private var show: ListeningShow? = null
    private var since = 0L

    /** Returns the time since the last call for the show that was playing, then counts for [playing] (null = nothing). */
    fun next(
        playing: ListeningShow?,
        elapsed: Long = SystemClock.elapsedRealtime(),
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<ListeningModel> {
        val rows = show?.let { heard ->
            splitByDay(elapsed - since, now, zone).map { (day, ms) ->
                ListeningModel(day, heard.origin, heard.title, heard.imageUrl, ms)
            }
        }.orEmpty()
        show = playing
        since = elapsed
        return rows
    }
}

/** Divides the [ms] that ended at [end] over the local days they fell on. */
private fun splitByDay(ms: Long, end: Long, zone: ZoneId): List<Pair<Long, Long>> {
    fun dayOf(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate().toEpochDay()
    fun startOf(day: Long) = LocalDate.ofEpochDay(day).atStartOfDay(zone).toInstant().toEpochMilli()

    val start = end - ms
    return (dayOf(start)..dayOf(end))
        .map { day -> day to minOf(end, startOf(day + 1)) - maxOf(start, startOf(day)) }
        .filter { (_, part) -> part > 0 }
}

/** A failed write only loses these seconds; it must never reach playback. */
internal suspend fun AppDatabase.saveListening(rows: List<ListeningModel>) {
    try {
        rows.forEach { row ->
            // The show's own name and cover; an episode can have a different picture.
            val podcast = podcasts().getSync(row.origin)
            listening().add(
                if (podcast == null) row
                else row.copy(podcastTitle = podcast.fetchTitle(), imageUrl = podcast.imageUrl)
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.w("PlaybackService", "Could not save listening time", error)
    }
}
