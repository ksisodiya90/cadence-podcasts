package app.podiumpodcasts.podium.ui.dialog.bottomsheet.media

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.podiumpodcasts.podium.api.rss.PodcastChapter
import app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState
import app.podiumpodcasts.podium.ui.component.common.AnimatedEqualizerBars
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.formatPlayerTime
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.theme.googleSansCode
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel
import coil3.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaPlayerChaptersBottomSheet(
    chapters: List<PodcastChapter>,
    sourceLabel: String?,
    isLocalChapters: Boolean = false,
    isLoading: Boolean,
    transcriptionState: LocalTranscriptionState = LocalTranscriptionState.Idle,
    onGenerateLocalChapters: () -> Unit = {},
    onCancelLocalTranscription: () -> Unit = {},
    onOpenShowNotes: () -> Unit,
    onBrowseChaptersShows: () -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val vm = viewModel<MediaPlayerViewModel>()
    val progressState = vm.getProgressState()
    val durationMs = vm.currentDuration.coerceAtLeast(1L)

    // Only trigger list re-highlight when activeIndex actually changes (never 10x/sec!)
    val activeIndex by remember(chapters, durationMs) {
        derivedStateOf {
            val posMs = (progressState.value.coerceIn(0f, 1f) * durationMs).toLong()
            chapters.indexOfLast { it.startMs <= posMs + 500L }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex, chapters.size) {
        if (activeIndex in chapters.indices) {
            listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0))
        }
    }

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // Header + Source badge + Refresh + Prev/Next Chapter pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (chapters.isNotEmpty()) "Chapters · ${chapters.size}" else "Chapters",
                        style = Typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    if (!sourceLabel.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isLocalChapters) {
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

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        modifier = Modifier
                            .size(36.dp)
                            .bouncyClickable(onClick = onRefresh),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh chapters", modifier = Modifier.size(18.dp))
                        }
                    }

                    if (chapters.size >= 2) {
                        Surface(
                            modifier = Modifier
                                .size(36.dp)
                                .bouncyClickable(enabled = activeIndex > 0) {
                                    val prev = chapters.getOrNull(activeIndex - 1) ?: return@bouncyClickable
                                    vm.seek(prev.startMs)
                                },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (activeIndex > 0) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous chapter", modifier = Modifier.size(19.dp))
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(36.dp)
                                .bouncyClickable(enabled = activeIndex + 1 in chapters.indices) {
                                    val next = chapters.getOrNull(activeIndex + 1) ?: return@bouncyClickable
                                    vm.seek(next.startMs)
                                },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (activeIndex + 1 in chapters.indices) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next chapter", modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            when {
                isLoading && chapters.isEmpty() -> {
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
                                text = "Scanning RSS, ID3 audio tags & show notes…",
                                style = Typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                chapters.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(38.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "No creator chapters in this episode",
                            style = Typography.titleMediumEmphasized.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Cadence can transcribe this episode privately on your phone and automatically divide it into logical topic chapters.",
                            style = Typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))

                        if (transcriptionState.isActive) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = when (transcriptionState) {
                                                LocalTranscriptionState.Queued -> "Waiting to transcribe…"
                                                is LocalTranscriptionState.DownloadingModel -> "Downloading speech model…"
                                                is LocalTranscriptionState.DownloadingAudio -> "Downloading episode audio…"
                                                is LocalTranscriptionState.Transcribing -> "Transcribing · ${(transcriptionState.progress * 100).toInt()}%"
                                                is LocalTranscriptionState.GeneratingChapters -> "Building logical chapters…"
                                                else -> "Working…"
                                            },
                                            style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Surface(
                                            modifier = Modifier.bouncyClickable(onClick = onCancelLocalTranscription),
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ) {
                                            Text(
                                                text = "Cancel",
                                                style = Typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                    )
                                }
                            }
                        } else {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .bouncyClickable(onClick = onGenerateLocalChapters),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(8.dp))
                                    Text(
                                        text = "Generate Chapters Locally",
                                        style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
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
                                    .bouncyClickable(onClick = onBrowseChaptersShows),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Find Shows", style = Typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = chapters,
                            key = { idx, ch -> "${ch.startMs}_$idx" }
                        ) { index, chapter ->
                            val isActive = index == activeIndex
                            val nextStart = chapters.getOrNull(index + 1)?.startMs ?: durationMs
                            val chapterDurationMs = (nextStart - chapter.startMs).coerceAtLeast(0L)
                            val durationText = formatChapterDuration(chapterDurationMs)

                            val containerColor by animateColorAsState(
                                targetValue = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                label = "chapterBg"
                            )
                            val contentColor by animateColorAsState(
                                targetValue = if (isActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                label = "chapterFg"
                            )

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bouncyClickable(pressedScale = 0.97f) {
                                        vm.seek(chapter.startMs)
                                        if (!vm.isPlaying) vm.play()
                                    },
                                shape = RoundedCornerShape(20.dp),
                                color = containerColor,
                                contentColor = contentColor
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (!chapter.imageUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(12.dp)),
                                            model = chapter.imageUrl,
                                            contentScale = ContentScale.Crop,
                                            contentDescription = chapter.title
                                        )
                                    } else {
                                        Surface(
                                            modifier = Modifier.size(36.dp),
                                            shape = CircleShape,
                                            color = if (isActive) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            contentColor = if (isActive) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (isActive) {
                                                    AnimatedEqualizerBars(
                                                        isPlaying = vm.isPlaying,
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        height = 14.dp
                                                    )
                                                } else {
                                                    Text(
                                                        text = "${index + 1}",
                                                        style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = chapter.title,
                                            style = Typography.titleSmall.copy(
                                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                                fontSize = 14.sp
                                            ),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = when {
                                            isActive && durationText.isNotBlank() -> "Now playing · $durationText"
                                            isActive -> "Now playing"
                                            durationText.isNotBlank() -> durationText
                                            else -> ""
                                        }
                                        if (sub.isNotBlank()) {
                                            Text(
                                                text = sub,
                                                style = Typography.labelSmall,
                                                color = contentColor.copy(alpha = 0.72f)
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = CircleShape,
                                        color = if (isActive) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        }
                                    ) {
                                        Text(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            text = formatPlayerTime(chapter.startMs, durationMs),
                                            style = Typography.labelSmall.copy(
                                                fontFamily = googleSansCode(),
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp
                                            ),
                                            color = contentColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatChapterDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    if (totalSec <= 0L) return ""
    val hrs = totalSec / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return when {
        hrs > 0 -> "${hrs}h ${mins}m"
        mins > 0 -> "${mins}m ${secs}s"
        else -> "${secs}s"
    }
}
