package app.podiumpodcasts.podium.ui.route.listening

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.ListeningModel
import app.podiumpodcasts.podium.ui.component.common.BackButton
import app.podiumpodcasts.podium.ui.component.layout.InfoLayout
import app.podiumpodcasts.podium.ui.component.media.FloatingMediaPlayerSpacer
import app.podiumpodcasts.podium.ui.dialog.ShimmerAsyncImage
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.theme.Typography
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListeningRoute(
    onClickPodcast: (origin: String) -> Unit,
    onBack: () -> Unit
) {
    val db = LocalDatabase.current
    val locale = LocalConfiguration.current.locales[0]

    val rows by remember { db.listening().since(0L) }.collectAsState(null)
    val knownOrigins by produceState(emptySet<String>()) { value = db.podcasts().allOrigins().toSet() }
    var weeksBack by rememberSaveable { mutableIntStateOf(0) }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            CenterAlignedTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = { BackButton { onBack() } },
                title = { Text(stringResource(R.string.route_listening)) }
            )
        }
    ) { inset ->
        val recorded = rows
        if (recorded?.isEmpty() == true) InfoLayout(
            modifier = Modifier.padding(inset),
            icon = Icons.Rounded.BarChart,
            title = { stringResource(R.string.listening_empty_title) }
        ) {
            Text(
                text = stringResource(R.string.listening_empty_text) + " " + stringResource(R.string.listening_private),
                textAlign = TextAlign.Center
            )
        } else if (recorded != null) {
            val today = LocalDate.now()
            val start = startOfWeek(today, locale).minusWeeks(weeksBack.toLong())
            val week = listeningWeek(recorded, start)

            LazyColumn(
                Modifier
                    .padding(inset)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    WeekCard(
                        week = week,
                        before = listeningWeek(recorded, start.minusWeeks(1)),
                        start = start,
                        today = today,
                        isCurrent = weeksBack == 0,
                        hasPrevious = start > startOfWeek(LocalDate.ofEpochDay(recorded.first().day), locale),
                        onPrevious = { weeksBack++ },
                        onNext = { weeksBack-- }
                    )
                }

                if (week.shows.isNotEmpty()) item {
                    Text(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .semantics { heading() },
                        text = stringResource(R.string.listening_top_shows),
                        style = Typography.titleMedium
                    )
                }

                items(week.shows, key = { it.origin }) { show ->
                    ShowCard(
                        modifier = Modifier.animateItem(),
                        show = show,
                        fraction = show.ms.toFloat() / week.shows.first().ms,
                        onClick = if (show.origin in knownOrigins) {
                            { onClickPodcast(show.origin) }
                        } else null
                    )
                }

                item {
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.listening_private),
                        style = Typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                item { FloatingMediaPlayerSpacer() }
            }
        }
    }
}

@Composable
private fun formatMinutes(minutes: Long): String =
    if (minutes < 60) stringResource(R.string.listening_minutes, minutes)
    else stringResource(R.string.listening_hours_minutes, minutes / 60, minutes % 60)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WeekCard(
    week: ListeningWeek,
    before: ListeningWeek,
    start: LocalDate,
    today: LocalDate,
    isCurrent: Boolean,
    hasPrevious: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    val context = LocalContext.current

    fun noon(day: LocalDate) = day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious, enabled = hasPrevious) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.listening_previous_week))
                }
                Text(
                    modifier = Modifier
                        .weight(1f)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    text = if (isCurrent) stringResource(R.string.route_history_this_week)
                    else DateUtils.formatDateRange(
                        context, noon(start), noon(start.plusDays(6)),
                        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
                    ),
                    style = Typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                IconButton(onClick = onNext, enabled = !isCurrent) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.listening_next_week))
                }
            }

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatMinutes(listeningMinutes(week.total)),
                    style = Typography.displaySmallEmphasized,
                    textAlign = TextAlign.Center
                )
                if (before.total > 0) {
                    val minutesBefore = listeningMinutes(before.total)
                    val difference = listeningMinutes(week.total) - minutesBefore
                    Text(
                        text = when {
                            // An unfinished week would nearly always be "less", so just show both.
                            isCurrent || difference == 0L ->
                                stringResource(R.string.listening_week_before, formatMinutes(minutesBefore))
                            difference > 0 -> stringResource(R.string.listening_more, formatMinutes(difference))
                            else -> stringResource(R.string.listening_less, formatMinutes(-difference))
                        },
                        style = Typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            WeekChart(week.days, start, today)
        }
    }
}

@Composable
private fun WeekChart(
    days: List<Long>,
    start: LocalDate,
    today: LocalDate
) {
    val locale = LocalConfiguration.current.locales[0]
    val longest = days.max()

    val todayText = stringResource(R.string.route_history_today)
    val spokenDays = days.mapIndexedNotNull { i, ms ->
        val day = start.plusDays(i.toLong())
        val name = day.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
        if (day > today) null
        else "${if (day == today) "$name ($todayText)" else name}: ${formatMinutes(listeningMinutes(ms))}"
    }
    val description = stringResource(R.string.listening_chart, spokenDays.joinToString(", "))

    Column(
        Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (longest > 0) {
            // The line marks the height of the longest day
            Text(
                text = formatMinutes(listeningMinutes(longest)),
                style = Typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider()
        }

        Row(
            Modifier.height(120.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            days.forEach { ms ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .widthIn(max = 32.dp)
                            .fillMaxWidth()
                            .heightIn(min = 4.dp)
                            .fillMaxHeight(if (longest > 0) ms.toFloat() / longest else 0f)
                            .background(
                                color = if (ms > 0) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                            )
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            days.indices.forEach { i ->
                val day = start.plusDays(i.toLong())
                val isToday = day == today
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        modifier = Modifier
                            .background(
                                if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                                CircleShape
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        text = day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                        style = Typography.labelMedium,
                        color = if (isToday) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ShowCard(
    show: ListeningModel,
    fraction: Float,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(24.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick)
                else Modifier.semantics(mergeDescendants = true) {}
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ShimmerAsyncImage(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp)),
                model = show.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                placeholderColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = show.podcastTitle,
                    style = Typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatMinutes(listeningMinutes(show.ms)),
                    style = Typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                            .height(6.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                }
            }
        }
    }
}
