package app.podiumpodcasts.podium.ui.view.model

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.podiumpodcasts.podium.api.db.model.MomentModel
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeBundle
import app.podiumpodcasts.podium.api.rss.EpisodeExtras
import app.podiumpodcasts.podium.api.transcription.LocalTranscriptionWorker
import app.podiumpodcasts.podium.ui.component.common.BackButton
import app.podiumpodcasts.podium.ui.component.media.LocalFloatingMediaPlayerHeight
import app.podiumpodcasts.podium.ui.component.media.momentText
import app.podiumpodcasts.podium.ui.component.media.rememberMomentSaver
import app.podiumpodcasts.podium.ui.component.media.savedMomentStarts
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.media.TranscriptSearchField
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.media.TranscriptWordSyncedList
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel

/** A whole transcript as a page, opened at the line [startAtCue] if given. Nothing plays until the user taps a line. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranscriptReader(
    bundle: PodcastEpisodeBundle,
    imageUrl: String?,
    extras: EpisodeExtras,
    backgroundColor: Color = MaterialTheme.colorScheme.background,
    startAtCue: Int? = null,
    onBack: () -> Unit
) {
    val episode = bundle.episode
    val cues = extras.transcriptCues

    val context = LocalContext.current
    val vm = viewModel<MediaPlayerViewModel>()
    val isCurrentEpisode = vm.isPlayerVisible && vm.metadataEpisodeId == episode.id
    val progressState = vm.getProgressState()

    val listState = rememberLazyListState(startAtCue ?: 0)
    val toggleMoment = rememberMomentSaver(removeIfSaved = true)
    var query by rememberSaveable { mutableStateOf("") }
    // Following the audio would scroll away from the line that was asked for
    var autoFollow by rememberSaveable { mutableStateOf(startAtCue == null) }
    var showMenu by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { BackButton { onBack() } },
                title = {
                    Column {
                        Text("Transcript", style = Typography.titleLarge)
                        Text(
                            text = episode.title,
                            style = Typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    if (!extras.isLocalTranscript) {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Transcribe on this phone instead") },
                                onClick = {
                                    LocalTranscriptionWorker.enqueue(
                                        context = context.applicationContext,
                                        episodeId = episode.id,
                                        episodeTitle = episode.title
                                    )
                                    onBack()
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = backgroundColor)
            )
        },
        containerColor = backgroundColor
    ) { insets ->
        Column(Modifier.padding(top = insets.calculateTopPadding())) {
            TranscriptSearchField(
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp),
                cues = cues,
                query = query,
                onQueryChange = { query = it },
                listState = listState,
                onJump = { autoFollow = false }
            )
            TranscriptWordSyncedList(
                cues = cues,
                isSynced = extras.isTranscriptSynced,
                positionMs = {
                    if (isCurrentEpisode) (progressState.value.coerceIn(0f, 1f) * vm.currentDuration).toLong() else -1L
                },
                durationMs = episode.duration * 1000L,
                savedStarts = savedMomentStarts(episode.id),
                onSeek = { vm.playFrom(context, bundle, it) },
                onToggleMoment = { index ->
                    toggleMoment(
                        MomentModel(
                            episodeId = episode.id,
                            episodeTitle = episode.title,
                            podcastTitle = episode.podcastTitle,
                            imageUrl = imageUrl,
                            startMs = cues[index].startMs,
                            text = momentText(cues, index)
                        )
                    )
                },
                searchQuery = query,
                autoFollow = autoFollow,
                listState = listState,
                onPauseAutoFollow = { autoFollow = false },
                onResumeAutoFollow = { autoFollow = true },
                chapters = extras.chapters,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = insets.calculateBottomPadding() + LocalFloatingMediaPlayerHeight.current
                )
            )
        }
    }
}
