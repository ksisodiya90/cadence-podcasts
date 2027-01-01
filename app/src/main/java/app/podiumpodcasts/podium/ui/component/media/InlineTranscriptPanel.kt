package app.podiumpodcasts.podium.ui.component.media

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.podiumpodcasts.podium.api.rss.TranscriptCue
import app.podiumpodcasts.podium.ui.component.common.VibrantShowPalette
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.media.buildWordSyncedText
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel

/**
 * Inline live transcript for the Now Playing hero: the active cue plus the cues around it,
 * centred and highlighted, following playback, with tap-to-seek and a button to open the full sheet.
 */
@Composable
internal fun InlineTranscriptPanel(
    vm: MediaPlayerViewModel,
    cues: List<TranscriptCue>,
    palette: VibrantShowPalette,
    isSynced: Boolean,
    compactHeight: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val panelHeight = if (compactHeight) 92.dp else 128.dp
    val panelShape = RoundedCornerShape(22.dp)

    val progressState = vm.getProgressState()
    val durationMs = vm.currentDuration.coerceAtLeast(1L)

    val currentPosMs by remember(durationMs) {
        derivedStateOf { (progressState.value.coerceIn(0f, 1f) * durationMs).toLong() }
    }

    val activeCueIndex by remember(cues, isSynced) {
        derivedStateOf {
            if (!isSynced) -1 else cues.indexOfLast { it.startMs <= currentPosMs + 180L }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeCueIndex) {
        if (activeCueIndex in cues.indices) listState.animateScrollToItem(activeCueIndex)
    }

    val activeWordBg = palette.onBackdrop.copy(alpha = 0.22f)
    val edgePadding = (panelHeight / 2 - 22.dp).coerceAtLeast(0.dp)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = panelShape,
        color = palette.darkChipContainer.copy(alpha = 0.34f),
        contentColor = palette.onBackdrop
    ) {
        Box(modifier = Modifier.height(panelHeight)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(panelShape),
                state = listState,
                contentPadding = PaddingValues(
                    start = 10.dp,
                    end = 10.dp,
                    top = edgePadding,
                    bottom = edgePadding
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(
                    items = cues,
                    key = { idx, cue -> "${cue.startMs}_$idx" }
                ) { idx, cue ->
                    val isActive = idx == activeCueIndex

                    val bg by animateColorAsState(
                        targetValue = if (isActive) {
                            palette.onBackdrop.copy(alpha = 0.16f)
                        } else {
                            Color.Transparent
                        },
                        label = "inlineCueBg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (isActive) {
                            palette.onBackdrop
                        } else {
                            palette.onBackdrop.copy(alpha = 0.58f)
                        },
                        label = "inlineCueFg"
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bouncyClickable(enabled = isSynced, pressedScale = 0.985f) {
                                vm.seek(cue.startMs)
                                if (!vm.isPlaying) vm.play()
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = bg,
                        contentColor = fg
                    ) {
                        Text(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            text = if (isActive && cue.words.isNotEmpty()) {
                                buildWordSyncedText(
                                    cue = cue,
                                    currentPosMs = currentPosMs,
                                    query = "",
                                    activeWordBg = activeWordBg,
                                    activeWordFg = palette.onBackdrop,
                                    spokenFg = fg,
                                    upcomingFg = fg.copy(alpha = 0.74f),
                                    searchBg = Color.Transparent,
                                    searchFg = fg
                                )
                            } else {
                                AnnotatedString(cue.text)
                            },
                            style = Typography.bodyMedium.copy(
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = fg,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Open the full transcript sheet
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(26.dp)
                    .bouncyClickable(pressedScale = 0.92f, onClick = onExpand),
                shape = CircleShape,
                color = palette.darkChipContainer.copy(alpha = 0.72f),
                contentColor = palette.onBackdrop
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = "Open full transcript",
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
