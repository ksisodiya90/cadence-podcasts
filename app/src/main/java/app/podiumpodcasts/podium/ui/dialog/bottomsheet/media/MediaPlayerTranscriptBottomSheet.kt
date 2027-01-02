package app.podiumpodcasts.podium.ui.dialog.bottomsheet.media

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.rss.PodcastChapter
import app.podiumpodcasts.podium.api.rss.TranscriptCue
import app.podiumpodcasts.podium.api.transcription.LocalTranscriptStore
import app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.component.media.momentText
import app.podiumpodcasts.podium.ui.component.media.rememberMomentSaver
import app.podiumpodcasts.podium.ui.component.media.savedMomentStarts
import app.podiumpodcasts.podium.ui.formatPlayerTime
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.theme.googleSansCode
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel
import kotlinx.coroutines.launch

/**
 * Real-Only & On-Device Word-Synced Transcript Bottom Sheet:
 * - Strictly separates real transcripts (publisher <podcast:transcript> or on-device Vosk ASR) from Show Notes.
 * - True word-by-word real-time karaoke highlighting (zero layout/reflow jitter!) + word-precision tap-to-seek.
 * - Smart auto-scroll that yields to manual scrolling + floating "Jump to current" pill.
 * - Search bar with live match counter + Prev/Next match stepping.
 * - Seamless 1-tap "Download & Transcribe Locally" flow with inline ~41 MB one-time model confirmation & progress.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaPlayerTranscriptBottomSheet(
    cues: List<TranscriptCue>,
    isSynced: Boolean,
    isLocalTranscript: Boolean,
    sourceLabel: String?,
    webTranscriptUrl: String?,
    isLoading: Boolean,
    isEpisodeDownloaded: Boolean,
    transcriptionState: LocalTranscriptionState,
    onStartLocalTranscription: () -> Unit,
    onCancelLocalTranscription: () -> Unit,
    onDeleteLocalTranscript: () -> Unit,
    onOpenShowNotes: () -> Unit,
    onBrowseTranscriptShows: () -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val vm = viewModel<MediaPlayerViewModel>()
    val uriHandler = LocalUriHandler.current

    var searchQuery by remember { mutableStateOf("") }
    var autoFollow by remember { mutableStateOf(true) }
    var showModelConsent by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val modelInstalled = remember(transcriptionState) {
        LocalTranscriptStore.isModelInstalled(context)
    }

    fun triggerLocalTranscribeWithModelCheck() {
        if (LocalTranscriptStore.isModelInstalled(context)) {
            onStartLocalTranscription()
        } else {
            showModelConsent = true
        }
    }

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 650.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // Header + Source badge + Overflow (for local transcripts) + Auto-Follow + Refresh
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Transcript",
                        style = Typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    if (!sourceLabel.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isLocalTranscript) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = sourceLabel,
                                style = Typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (cues.isNotEmpty() && isSynced) {
                        Surface(
                            modifier = Modifier
                                .height(34.dp)
                                .bouncyClickable { autoFollow = !autoFollow },
                            shape = CircleShape,
                            color = if (autoFollow) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (autoFollow) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (autoFollow) "Synced" else "Follow",
                                    style = Typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }

                    if (cues.isNotEmpty()) {
                        Box {
                            Surface(
                                modifier = Modifier
                                    .size(34.dp)
                                    .bouncyClickable { showOverflowMenu = true },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "More options", modifier = Modifier.size(18.dp))
                                }
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Copy transcript") },
                                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showOverflowMenu = false
                                        val fullText = cues.joinToString("\n\n") { it.text }
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Cadence Transcript", fullText))
                                        Toast.makeText(context, "Transcript copied", Toast.LENGTH_SHORT).show()
                                    }
                                )
                                if (isLocalTranscript) {
                                    DropdownMenuItem(
                                        text = { Text("Regenerate locally") },
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            triggerLocalTranscribeWithModelCheck()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete local transcript") },
                                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onDeleteLocalTranscript()
                                        }
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text("Refresh from feed") },
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onRefresh()
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .bouncyClickable(onClick = onRefresh),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh transcript", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Search bar with live match stepper (< / >) when transcript is loaded
            if (cues.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                TranscriptSearchField(
                    cues = cues,
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    listState = listState,
                    onJump = { autoFollow = false }
                )
            }

            Spacer(Modifier.height(12.dp))

            when {
                transcriptionState.isActive -> {
                    LocalTranscriptionProgressCard(
                        state = transcriptionState,
                        onCancel = onCancelLocalTranscription
                    )
                }

                transcriptionState is LocalTranscriptionState.Error && cues.isEmpty() -> {
                    LocalTranscriptionErrorCard(
                        error = transcriptionState,
                        onRetry = { triggerLocalTranscribeWithModelCheck() },
                        onOpenShowNotes = onOpenShowNotes
                    )
                }

                showModelConsent && !modelInstalled -> {
                    val isMetered = remember { LocalTranscriptStore.isOnMeteredNetwork(context) }
                    ModelDownloadConsentCard(
                        isMetered = isMetered,
                        onConfirm = {
                            showModelConsent = false
                            onStartLocalTranscription()
                        },
                        onCancel = { showModelConsent = false }
                    )
                }

                isLoading && cues.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(strokeWidth = 3.dp)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Checking podcast feed for synced transcript…",
                                style = Typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                cues.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Subtitles,
                            contentDescription = null,
                            modifier = Modifier.size(38.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Creator hasn’t published a transcript",
                            style = Typography.titleMediumEmphasized.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Transcribe this episode privately on your phone to get word-by-word live sync and automatic logical chapters.",
                            style = Typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))

                        // Primary 1-Tap Local Transcription CTA
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bouncyClickable(pressedScale = 0.96f) {
                                    triggerLocalTranscribeWithModelCheck()
                                },
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (isEpisodeDownloaded) Icons.Rounded.AutoAwesome else Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isEpisodeDownloaded) "Transcribe Locally" else "Download & Transcribe Locally",
                                        style = Typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = if (isEpisodeDownloaded) {
                                            "Runs offline on your device · Creates logical chapters"
                                        } else {
                                            "Downloads episode audio · 100% on-device & private"
                                        },
                                        style = Typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.84f)
                                    )
                                }
                            }
                        }

                        if (!webTranscriptUrl.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .bouncyClickable { runCatching { uriHandler.openUri(webTranscriptUrl) } },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open Web Transcript", style = Typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier
                                    .height(38.dp)
                                    .bouncyClickable(onClick = onOpenShowNotes),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text("View Show Notes", style = Typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .height(38.dp)
                                    .bouncyClickable(onClick = onBrowseTranscriptShows),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Transcript Shows", style = Typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                                }
                            }
                        }
                    }
                }

                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                    ) {
                        val progressState = vm.getProgressState()
                        val durationMs = vm.currentDuration.coerceAtLeast(1L)
                        val toggleMoment = rememberMomentSaver(removeIfSaved = true)
                        TranscriptWordSyncedList(
                            cues = cues,
                            isSynced = isSynced,
                            positionMs = { (progressState.value.coerceIn(0f, 1f) * durationMs).toLong() },
                            durationMs = durationMs,
                            savedStarts = savedMomentStarts(vm.metadataEpisodeId),
                            onSeek = {
                                vm.seek(it)
                                if (!vm.isPlaying) vm.play()
                            },
                            onToggleMoment = { index ->
                                vm.createMoment(cues[index].startMs, momentText(cues, index))?.let(toggleMoment)
                            },
                            searchQuery = searchQuery,
                            autoFollow = autoFollow,
                            listState = listState,
                            onPauseAutoFollow = { autoFollow = false },
                            onResumeAutoFollow = { autoFollow = true }
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    TranscriptDockedMiniTransport(vm = vm)
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun ModelDownloadConsentCard(
    isMetered: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Download speech model (~41 MB)",
                style = Typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("On-Device", "Private", "Free", "One-Time").forEach { tag ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Text(
                            text = tag,
                            style = Typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Text(
                text = "Audio never leaves your phone. Once downloaded, Cadence transcribes episodes offline with word-level timestamps and divides them into logical chapters automatically.",
                style = Typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isMetered) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = "On mobile data — Wi-Fi recommended (~41 MB).",
                            style = Typography.labelSmall
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .bouncyClickable(onClick = onCancel),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Not now", style = Typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(42.dp)
                        .bouncyClickable(onClick = onConfirm),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Download & Start", style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalTranscriptionProgressCard(
    state: LocalTranscriptionState,
    onCancel: () -> Unit
) {
    val (headline, detail, progress) = when (state) {
        LocalTranscriptionState.Queued -> Triple("Waiting to transcribe", "Another transcription may be running", null)
        is LocalTranscriptionState.DownloadingModel -> Triple(
            "Downloading speech model",
            "${state.downloadedMb.toInt()} / ${state.totalMb.toInt()} MB · One-time setup",
            state.progress
        )
        is LocalTranscriptionState.DownloadingAudio -> Triple(
            "Downloading episode audio",
            "Saving locally for offline transcription…",
            null
        )
        is LocalTranscriptionState.Transcribing -> Triple(
            "Transcribing on device · ${(state.progress * 100).toInt()}%",
            if (state.wordCount > 0) "${state.wordCount} words recognized so far" else "Analyzing speech audio…",
            state.progress
        )
        is LocalTranscriptionState.GeneratingChapters -> Triple(
            "Building logical chapters…",
            "Grouping topics & extracting chapter titles",
            null
        )
        else -> Triple("Working…", "", null)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headline,
                        style = Typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    if (detail.isNotBlank()) {
                        Text(
                            text = detail,
                            style = Typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .height(34.dp)
                        .bouncyClickable(onClick = onCancel),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Cancel", style = Typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
            }

            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            }

            Text(
                text = "Continues in the background — you can close this sheet and keep listening.",
                style = Typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LocalTranscriptionErrorCard(
    error: LocalTranscriptionState.Error,
    onRetry: () -> Unit,
    onOpenShowNotes: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "${error.stage} failed",
                style = Typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = error.message,
                style = Typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier
                        .height(38.dp)
                        .bouncyClickable(onClick = onRetry),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Text("Retry", style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }
                Surface(
                    modifier = Modifier
                        .height(38.dp)
                        .bouncyClickable(onClick = onOpenShowNotes),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        Text("View Show Notes", style = Typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }
    }
}

/** Search box with a match counter and previous/next; typing jumps to the first match. */
@Composable
internal fun TranscriptSearchField(
    cues: List<TranscriptCue>,
    query: String,
    onQueryChange: (String) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onJump: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var activeMatchCursor by remember { mutableIntStateOf(0) }

    val matchingIndices = remember(cues, query) {
        val q = query.trim()
        if (q.isEmpty()) emptyList()
        else cues.indices.filter { idx ->
            val cue = cues[idx]
            cue.text.contains(q, ignoreCase = true) ||
                (cue.speaker?.contains(q, ignoreCase = true) == true)
        }
    }

    LaunchedEffect(matchingIndices) {
        activeMatchCursor = 0
        matchingIndices.firstOrNull()?.let {
            onJump()
            listState.scrollToItem(it)
        }
    }

    OutlinedTextField(
        modifier = modifier.fillMaxWidth(),
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Search transcript…") },
        singleLine = true,
        shape = CircleShape,
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(19.dp)) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Text(
                        text = if (matchingIndices.isEmpty()) {
                            "0"
                        } else {
                            "${(activeMatchCursor % matchingIndices.size) + 1}/${matchingIndices.size}"
                        },
                        style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (matchingIndices.size > 1) {
                        Surface(
                            modifier = Modifier
                                .size(26.dp)
                                .bouncyClickable {
                                    onJump()
                                    val next = (activeMatchCursor - 1 + matchingIndices.size) % matchingIndices.size
                                    activeMatchCursor = next
                                    scope.launch { listState.animateScrollToItem(matchingIndices[next]) }
                                },
                            shape = CircleShape,
                            color = Color.Transparent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match", modifier = Modifier.size(18.dp))
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(26.dp)
                                .bouncyClickable {
                                    onJump()
                                    val next = (activeMatchCursor + 1) % matchingIndices.size
                                    activeMatchCursor = next
                                    scope.launch { listState.animateScrollToItem(matchingIndices[next]) }
                                },
                            shape = CircleShape,
                            color = Color.Transparent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(26.dp)
                            .bouncyClickable { onQueryChange("") },
                        shape = CircleShape,
                        color = Color.Transparent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            unfocusedBorderColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    )
}

/**
 * The transcript as tappable lines. [positionMs] is where the audio is, or negative if this
 * episode isn't the one in the player.
 */
@Composable
internal fun TranscriptWordSyncedList(
    cues: List<TranscriptCue>,
    isSynced: Boolean,
    positionMs: () -> Long,
    durationMs: Long,
    savedStarts: Set<Long>,
    onSeek: (Long) -> Unit,
    onToggleMoment: (index: Int) -> Unit,
    searchQuery: String,
    autoFollow: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onPauseAutoFollow: () -> Unit,
    onResumeAutoFollow: () -> Unit,
    chapters: List<PodcastChapter> = emptyList(),
    contentPadding: PaddingValues = PaddingValues()
) {
    val latestPositionMs by rememberUpdatedState(positionMs)
    val currentPosMs by remember { derivedStateOf { latestPositionMs() } }

    // Chapter titles sit above the first line that is spoken in them
    val chapterTitles = remember(cues, chapters, isSynced) {
        if (!isSynced) emptyMap()
        else chapters.associate { chapter -> cues.indexOfFirst { it.endMs > chapter.startMs } to chapter.title }
    }

    val activeCueIndex by remember(cues, isSynced) {
        derivedStateOf {
            if (!isSynced || currentPosMs < 0L) -1
            else cues.indexOfLast { it.startMs <= currentPosMs + 180L }
        }
    }

    // Pause auto-follow immediately when the user manually scrolls the transcript
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && autoFollow) {
            onPauseAutoFollow()
        }
    }

    LaunchedEffect(activeCueIndex, autoFollow, searchQuery) {
        if (isSynced && autoFollow && searchQuery.isBlank() && activeCueIndex in cues.indices) {
            listState.animateScrollToItem((activeCueIndex - 1).coerceAtLeast(0))
        }
    }

    val isActiveOffScreen by remember(activeCueIndex) {
        derivedStateOf {
            if (activeCueIndex < 0) false
            else listState.layoutInfo.visibleItemsInfo.none { it.index == activeCueIndex }
        }
    }

    val highlightBg = MaterialTheme.colorScheme.tertiaryContainer
    val highlightFg = MaterialTheme.colorScheme.onTertiaryContainer
    val activeWordBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
    val activeWordFg = MaterialTheme.colorScheme.onPrimaryContainer

    Box(modifier = Modifier.fillMaxWidth()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
                end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding() + 52.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = cues,
                key = { idx, cue -> "${cue.startMs}_$idx" }
            ) { idx, cue ->
                val isActiveCue = isSynced && idx == activeCueIndex
                val isPastCue = isSynced && activeCueIndex >= 0 && idx < activeCueIndex

                val bg by animateColorAsState(
                    targetValue = if (isActiveCue) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    label = "cueBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isActiveCue) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else if (isPastCue) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.76f)
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.94f)
                    },
                    label = "cueFg"
                )

                // Word-by-word karaoke styling inside active cue (zero fontSize/padding changes -> zero line-wrap jitter!)
                val annotatedText = if (isActiveCue && cue.words.isNotEmpty()) {
                    buildWordSyncedText(
                        cue = cue,
                        currentPosMs = currentPosMs,
                        query = searchQuery,
                        activeWordBg = activeWordBg,
                        activeWordFg = activeWordFg,
                        spokenFg = fg,
                        upcomingFg = fg.copy(alpha = 0.54f),
                        searchBg = highlightBg,
                        searchFg = highlightFg
                    )
                } else {
                    remember(cue.text, searchQuery, highlightBg, highlightFg) {
                        buildHighlightedText(cue.text, searchQuery, highlightBg, highlightFg)
                    }
                }

                // Track TextLayoutResult for word-precision tap-to-seek
                var textLayout by remember(cue.startMs) { mutableStateOf<TextLayoutResult?>(null) }

                chapterTitles[idx]?.let { title ->
                    Text(
                        modifier = Modifier
                            .padding(start = 4.dp, top = 14.dp, bottom = 8.dp)
                            .semantics { heading() },
                        text = title,
                        style = Typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyClickable(enabled = isSynced, pressedScale = 0.985f) {
                            onSeek(cue.startMs)
                        },
                    shape = RoundedCornerShape(18.dp),
                    color = bg,
                    contentColor = fg
                ) {
                    Row {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 14.dp, top = 11.dp, bottom = 11.dp, end = if (isSynced) 0.dp else 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isSynced || !cue.speaker.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isSynced) {
                                        Text(
                                            text = formatPlayerTime(cue.startMs, durationMs),
                                            style = Typography.labelSmall.copy(
                                                fontFamily = googleSansCode(),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            ),
                                            color = if (isActiveCue) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    if (!cue.speaker.isNullOrBlank()) {
                                        Text(
                                            text = cue.speaker,
                                            style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Text(
                                text = annotatedText,
                                style = Typography.bodyMedium.copy(
                                    lineHeight = 22.sp,
                                    fontWeight = if (isActiveCue && cue.words.isEmpty()) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = fg,
                                onTextLayout = { textLayout = it },
                                modifier = Modifier.pointerInput(cue.words, isSynced) {
                                    if (isSynced) {
                                        detectTapGestures { offset ->
                                            val layout = textLayout
                                            val targetMs = if (layout != null && cue.words.isNotEmpty()) {
                                                val charOffset = layout.getOffsetForPosition(offset)
                                                findWordStartMsForCharOffset(cue, charOffset) ?: cue.startMs
                                            } else {
                                                cue.startMs
                                            }
                                            onSeek(targetMs)
                                        }
                                    }
                                }
                            )
                        }

                        if (isSynced) {
                            val saved = cue.startMs in savedStarts
                            IconToggleButton(checked = saved, onCheckedChange = { onToggleMoment(idx) }) {
                                Icon(
                                    imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = stringResource(if (saved) R.string.moment_remove else R.string.moment_save),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating "Jump to current" pill when user scrolled away from the spoken word
        AnimatedVisibility(
            visible = isSynced && (!autoFollow || isActiveOffScreen) && activeCueIndex >= 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = contentPadding.calculateBottomPadding() + 8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .height(36.dp)
                    .bouncyClickable(onClick = onResumeAutoFollow),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text(
                        text = "Jump to current",
                        style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

internal fun buildWordSyncedText(
    cue: TranscriptCue,
    currentPosMs: Long,
    query: String,
    activeWordBg: Color,
    activeWordFg: Color,
    spokenFg: Color,
    upcomingFg: Color,
    searchBg: Color,
    searchFg: Color
): AnnotatedString {
    val q = query.trim()
    val activeWordIdx = cue.words.indexOfLast { it.startMs <= currentPosMs + 80L }
    return buildAnnotatedString {
        cue.words.forEachIndexed { idx, w ->
            if (idx > 0) append(" ")
            val isSearchHit = q.isNotEmpty() && w.word.contains(q, ignoreCase = true)
            val style = when {
                idx == activeWordIdx -> SpanStyle(
                    color = activeWordFg,
                    background = activeWordBg,
                    fontWeight = FontWeight.Bold
                )
                isSearchHit -> SpanStyle(
                    color = searchFg,
                    background = searchBg,
                    fontWeight = FontWeight.Bold
                )
                idx < activeWordIdx -> SpanStyle(color = spokenFg)
                else -> SpanStyle(color = upcomingFg)
            }
            withStyle(style) {
                append(w.word)
            }
        }
    }
}

private fun findWordStartMsForCharOffset(cue: TranscriptCue, charOffset: Int): Long? {
    var cursor = 0
    for (w in cue.words) {
        val end = cursor + w.word.length
        if (charOffset in cursor..end) return w.startMs
        cursor = end + 1 // +1 for space
    }
    return null
}

@Composable
private fun TranscriptDockedMiniTransport(
    vm: MediaPlayerViewModel
) {
    val progressState = vm.getProgressState()
    val durationMs = vm.currentDuration.coerceAtLeast(1L)
    val elapsedMs = (progressState.value.coerceIn(0f, 1f) * durationMs).toLong()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .size(38.dp)
                        .bouncyClickable {
                            if (vm.isPlaying) vm.pause() else vm.play()
                        },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (vm.isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(38.dp)
                        .bouncyClickable {
                            vm.seek((elapsedMs - 10_000L).coerceAtLeast(0L))
                        },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = "Back 10 seconds",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Text(
                text = "${formatPlayerTime(elapsedMs, durationMs)} / ${formatPlayerTime(durationMs, durationMs)}",
                style = Typography.labelMedium.copy(
                    fontFamily = googleSansCode(),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}

internal fun buildHighlightedText(
    text: String,
    query: String,
    highlightBg: Color,
    highlightFg: Color
): AnnotatedString {
    val q = query.trim()
    if (q.isEmpty()) return AnnotatedString(text)
    val lowerText = text.lowercase()
    val lowerQ = q.lowercase()
    return buildAnnotatedString {
        var cursor = 0
        while (cursor < text.length) {
            val idx = lowerText.indexOf(lowerQ, cursor)
            if (idx < 0) {
                append(text.substring(cursor))
                break
            }
            if (idx > cursor) append(text.substring(cursor, idx))
            withStyle(
                SpanStyle(
                    background = highlightBg,
                    color = highlightFg,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(text.substring(idx, idx + q.length))
            }
            cursor = idx + q.length
        }
    }
}
