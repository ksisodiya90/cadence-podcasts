package app.podiumpodcasts.podium.ui.route.moments

import android.content.Intent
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
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.MomentModel
import app.podiumpodcasts.podium.ui.component.PodiumSnackbarHost
import app.podiumpodcasts.podium.ui.component.common.BackButton
import app.podiumpodcasts.podium.ui.component.layout.InfoLayout
import app.podiumpodcasts.podium.ui.component.media.FloatingMediaPlayerSpacer
import app.podiumpodcasts.podium.ui.dialog.ShimmerAsyncImage
import app.podiumpodcasts.podium.ui.formatPlayerTime
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MomentsRoute(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val db = LocalDatabase.current
    val scope = rememberCoroutineScope()
    val playerVm = viewModel<MediaPlayerViewModel>()

    val moments by remember { db.moments().all() }.collectAsState(null)
    var editedMomentId by rememberSaveable { mutableStateOf<Int?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val removedText = stringResource(R.string.moment_removed)
    val undoText = stringResource(R.string.common_action_undo)
    val missingText = stringResource(R.string.moment_episode_missing)
    val shareText = stringResource(R.string.common_action_share)

    fun play(moment: MomentModel) {
        scope.launch {
            val bundle = db.podcastEpisodes().getQueueEpisodes(listOf(moment.episodeId)).firstOrNull()
            if (bundle != null) playerVm.playFrom(context, bundle, moment.startMs)
            else snackbarHostState.showSnackbar(missingText)
        }
    }

    fun delete(moment: MomentModel) {
        scope.launch {
            db.moments().delete(moment)
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(removedText, undoText, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) db.moments().add(moment)
        }
    }

    Scaffold(
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { PodiumSnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = { BackButton { onBack() } },
                title = { Text(stringResource(R.string.route_moments)) }
            )
        }
    ) { inset ->
        if (moments?.isEmpty() == true) InfoLayout(
            modifier = Modifier.padding(inset),
            icon = Icons.Rounded.BookmarkBorder,
            title = { stringResource(R.string.route_moments_empty_title) }
        ) {
            Text(
                text = stringResource(R.string.route_moments_empty_text),
                textAlign = TextAlign.Center
            )
        } else LazyColumn(
            Modifier
                .padding(inset)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(moments.orEmpty(), key = { it.id }) { moment ->
                MomentCard(
                    modifier = Modifier.animateItem(),
                    moment = moment,
                    onPlay = { play(moment) },
                    onEditNote = { editedMomentId = moment.id },
                    onShare = {
                        val send = Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, momentShareText(moment))
                        context.startActivity(Intent.createChooser(send, shareText))
                    },
                    onDelete = { delete(moment) }
                )
            }
            item { FloatingMediaPlayerSpacer() }
        }
    }

    moments?.firstOrNull { it.id == editedMomentId }?.let { moment ->
        NoteDialog(
            note = moment.note,
            onDismiss = { editedMomentId = null },
            onSave = {
                editedMomentId = null
                scope.launch { db.moments().setNote(moment.id, it) }
            }
        )
    }
}

/** The quote and where it is from. The user's own note stays private. */
internal fun momentShareText(moment: MomentModel): String {
    val source = "${moment.episodeTitle} · ${moment.podcastTitle} · ${formatPlayerTime(moment.startMs)}"
    return if (moment.text.isBlank()) source else "“${moment.text}”\n\n$source"
}

@Composable
private fun MomentCard(
    moment: MomentModel,
    onPlay: () -> Unit,
    onEditNote: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShimmerAsyncImage(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    model = moment.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    placeholderColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = moment.episodeTitle,
                        style = Typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = moment.podcastTitle,
                        style = Typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (moment.text.isNotBlank()) Text(moment.text, style = Typography.bodyLarge)

            if (moment.note.isNotBlank()) Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    modifier = Modifier.padding(12.dp),
                    text = moment.note,
                    style = Typography.bodyMedium
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = onPlay) {
                    Icon(Icons.Rounded.PlayArrow, stringResource(R.string.common_action_play), Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(formatPlayerTime(moment.startMs))
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onEditNote) {
                    Icon(Icons.Rounded.EditNote, stringResource(R.string.moment_note))
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Rounded.Share, stringResource(R.string.common_action_share), Modifier.size(20.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.common_action_delete))
                }
            }
        }
    }
}

@Composable
private fun NoteDialog(
    note: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by rememberSaveable { mutableStateOf(note) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.moment_note)) },
        text = {
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = text,
                onValueChange = { text = it },
                minLines = 3
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_action_abort)) }
        },
        confirmButton = {
            Button(onClick = { onSave(text.trim()) }) { Text(stringResource(R.string.common_action_save)) }
        }
    )
}
