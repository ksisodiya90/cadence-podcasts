package app.podiumpodcasts.podium.ui.vm

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.PodcastHistoryBundle
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

internal data class HistorySections(val week: LocalDate, val month: LocalDate, val year: LocalDate)

/** A week can begin in the previous month or year; sections must never overlap, or an entry is listed twice and the list crashes. */
internal fun historySections(today: LocalDate): HistorySections {
    val week = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val month = minOf(week, today.withDayOfMonth(1))
    return HistorySections(week, month, year = minOf(month, today.withDayOfYear(1)))
}

class HistoryViewModel(
    val db: AppDatabase
) : ViewModel() {

    val lazyListState = LazyListState()
    val snackbarHostState = SnackbarHostState()

    private val now = LocalDate.now()
    private val zone = ZoneId.systemDefault()

    private fun LocalDate.toMillis() = this.atStartOfDay(zone)
        .toInstant()
        .toEpochMilli()

    val startOfToday = now
        .atStartOfDay(zone)
        .toInstant()
        .toEpochMilli()

    private val sections = historySections(now)
    val startOfWeek = sections.week.toMillis()
    val startOfMonth = sections.month.toMillis()
    val startOfYear = sections.year.toMillis()

    val historyElements = Pager(
        PagingConfig(
            pageSize = 30
        )
    ) {
        db.podcastHistory()
            .all()
    }.flow

    val todayPager = Pager(
        PagingConfig(
            pageSize = 30
        )
    ) {
        db.podcastHistory()
            .allAfter(startOfToday)
    }.flow

    val weekPager = Pager(
        PagingConfig(
            pageSize = 30
        )
    ) {
        db.podcastHistory()
            .allIn(startOfToday, startOfWeek)
    }.flow

    val monthPager = Pager(
        PagingConfig(
            pageSize = 30
        )
    ) {
        db.podcastHistory()
            .allIn(startOfWeek, startOfMonth)
    }.flow

    val yearPager = Pager(
        PagingConfig(
            pageSize = 30
        )
    ) {
        db.podcastHistory()
            .allIn(startOfMonth, startOfYear)
    }.flow

    val olderPager = Pager(
        PagingConfig(
            pageSize = 30
        )
    ) {
        db.podcastHistory()
            .allBefore(startOfYear)
    }.flow

    fun insert(element: PodcastHistoryBundle) {
        viewModelScope.launch {
            db.podcastHistory()
                .insert(element.history)
        }
    }

    fun delete(element: PodcastHistoryBundle) {
        viewModelScope.launch {
            db.podcastHistory()
                .delete(element.history)
        }
    }

}