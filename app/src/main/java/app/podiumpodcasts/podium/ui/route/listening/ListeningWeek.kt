package app.podiumpodcasts.podium.ui.route.listening

import app.podiumpodcasts.podium.api.db.model.ListeningModel
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/** [days] has seven entries; [shows] has one row per show with its time for the whole week, longest first. */
internal class ListeningWeek(val days: List<Long>, val shows: List<ListeningModel>) {
    val total = days.sum()
}

internal fun startOfWeek(day: LocalDate, locale: Locale): LocalDate =
    day.with(TemporalAdjusters.previousOrSame(WeekFields.of(locale).firstDayOfWeek))

/** [rows] are ordered by day, so the newest title and cover of a show win. */
internal fun listeningWeek(rows: List<ListeningModel>, start: LocalDate): ListeningWeek {
    val firstDay = start.toEpochDay()
    val inWeek = rows.filter { it.day in firstDay until firstDay + 7 }
    return ListeningWeek(
        days = List(7) { i -> inWeek.filter { it.day == firstDay + i }.sumOf { it.ms } },
        shows = inWeek.groupBy { it.origin }.values
            .map { days -> days.last().copy(ms = days.sumOf { it.ms }) }
            .sortedByDescending { it.ms }
    )
}

/** Whole minutes; anything above zero is at least one. */
internal fun listeningMinutes(ms: Long): Long = if (ms == 0L) 0L else (ms / 60_000L).coerceAtLeast(1L)
