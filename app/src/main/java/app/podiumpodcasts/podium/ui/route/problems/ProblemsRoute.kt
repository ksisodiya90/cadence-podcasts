package app.podiumpodcasts.podium.ui.route.problems

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeModel
import app.podiumpodcasts.podium.api.db.model.ProblemKind
import app.podiumpodcasts.podium.api.db.model.ProblemModel
import app.podiumpodcasts.podium.background.isOnline
import app.podiumpodcasts.podium.ui.component.PodiumSnackbarHost
import app.podiumpodcasts.podium.ui.component.common.BackButton
import app.podiumpodcasts.podium.ui.component.common.BubbleButton
import app.podiumpodcasts.podium.ui.component.layout.InfoLayout
import app.podiumpodcasts.podium.ui.component.layout.ListHeading
import app.podiumpodcasts.podium.ui.component.media.FloatingMediaPlayerSpacer
import app.podiumpodcasts.podium.ui.formatPubDate
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.theme.Typography
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProblemsRoute(
    onClickPodcast: (origin: String) -> Unit,
    onClickEpisode: (episode: PodcastEpisodeModel) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val db = LocalDatabase.current
    val settingsRepository = LocalSettingsRepository.current
    val scope = rememberCoroutineScope()

    val vm = viewModel { ProblemsViewModel(db, settingsRepository) }
    val problems by vm.problems.collectAsState(null)

    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val stillFailingText = stringResource(R.string.problems_still_failing)
    val offlineText = stringResource(R.string.problems_offline)

    fun retry(retried: List<ProblemModel>) {
        scope.launch {
            if (vm.retry(context, retried).await()) return@launch
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(if (context.isOnline()) stillFailingText else offlineText)
        }
    }

    fun openEpisode(id: String) {
        scope.launch {
            db.podcastEpisodes().getQueueEpisodes(listOf(id)).firstOrNull()?.let { onClickEpisode(it.episode) }
        }
    }

    Scaffold(
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { PodiumSnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = { BackButton { onBack() } },
                title = { Text(stringResource(R.string.route_problems)) },
                actions = {
                    val all = problems.orEmpty()
                    if (all.size > 1) BubbleButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.problems_retry_all),
                        onClick = { retry(all) }
                    )
                }
            )
        }
    ) { inset ->
        if (problems?.isEmpty() == true) InfoLayout(
            modifier = Modifier.padding(inset),
            icon = Icons.Rounded.Check,
            title = { stringResource(R.string.problems_empty_title) }
        ) {
            Text(
                text = stringResource(R.string.problems_empty_text),
                textAlign = TextAlign.Center
            )
        } else LazyColumn(
            Modifier
                .padding(inset)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for (kind in ProblemKind.entries) {
                val group = problems.orEmpty().filter { it.kind == kind }
                if (group.isEmpty()) continue

                item(key = kind.name) {
                    ListHeading(
                        heading = stringResource(
                            when (kind) {
                                ProblemKind.FEED -> R.string.problems_heading_feeds
                                ProblemKind.DOWNLOAD -> R.string.problems_heading_downloads
                                ProblemKind.SYNC -> R.string.route_settings_synchronization
                            }
                        ),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    )
                }
                items(group, key = { "${it.kind}:${it.subject}" }) { problem ->
                    val workStatus by remember(problem.kind, problem.subject) {
                        vm.workStatus(context, problem.kind, problem.subject)
                    }.collectAsState(null)

                    ProblemCard(
                        modifier = Modifier.animateItem(),
                        problem = problem,
                        status = if (problem.kind == ProblemKind.FEED && problem.subject in vm.refreshing)
                            R.string.problems_retrying else workStatus,
                        onOpen = when (kind) {
                            ProblemKind.FEED -> {
                                { onClickPodcast(problem.subject) }
                            }
                            ProblemKind.DOWNLOAD -> {
                                { openEpisode(problem.subject) }
                            }
                            ProblemKind.SYNC -> null
                        },
                        onRetry = { retry(listOf(problem)) },
                        onDismiss = { vm.dismiss(problem) }
                    )
                }
            }
            item { FloatingMediaPlayerSpacer() }
        }
    }
}

/** [status] says what a retry is doing right now, or is null when nothing is running. */
@Composable
private fun ProblemCard(
    problem: ProblemModel,
    status: Int?,
    onOpen: (() -> Unit)?,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            (if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = problem.title.ifBlank { stringResource(R.string.problems_sync_title) },
                    style = Typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatPubDate(LocalContext.current, problem.timestamp / 1000),
                    style = Typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(stringResource(problemReason(problem.kind, problem.message)), style = Typography.bodyMedium)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FilledTonalButton(
                    modifier = Modifier.weight(1f, fill = false),
                    enabled = status == null,
                    onClick = onRetry
                ) {
                    if (status == null) Icon(Icons.Rounded.Refresh, null, Modifier.size(20.dp))
                    else CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(status ?: R.string.common_action_try_again))
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.problems_dismiss))
                }
            }
        }
    }
}
