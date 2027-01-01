package app.podiumpodcasts.podium.ui.component.media

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.ui.component.common.SwitchableDynamicMaterialExpressiveTheme
import app.podiumpodcasts.podium.ui.custom.icons.Forward
import app.podiumpodcasts.podium.ui.dialog.ShimmerAsyncImage
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.media.MediaPlayerSleepTimerBottomSheet
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel

val LocalFloatingMediaPlayerShown = compositionLocalOf { false }
val LocalFloatingMediaPlayerHeight = compositionLocalOf { 0.dp }

val FloatingMediaPlayerHeight = 62.dp
val FloatingMediaPlayerMaxWidth = 500.dp
val FloatingMediaPlayerBreakpoint = FloatingMediaPlayerMaxWidth + 200.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingMediaPlayer(
    hide: Boolean = false,
    showMediaPlayerBottomSheet: Boolean = false,
    onMediaPlayerShownChange: (shown: Boolean) -> Unit,
    onClick: () -> Unit
) {
    val settingsRepository = LocalSettingsRepository.current
    val vm = viewModel<MediaPlayerViewModel>()

    val enableArtworkColors by settingsRepository.appearance.enableArtworkColors.collectAsState(true)
    val sleepTimerState = vm.getSleepTimerState()
    var showSleepTimerSheet by remember { mutableStateOf(false) }

    val showMediaPlayer = remember { mutableStateOf(false) }
    LaunchedEffect(vm.isPlayerVisible, showMediaPlayerBottomSheet) {
        showMediaPlayer.value = vm.isPlayerVisible && !showMediaPlayerBottomSheet
        onMediaPlayerShownChange(showMediaPlayer.value)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isWide = maxWidth > FloatingMediaPlayerBreakpoint

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = if (isWide) Alignment.BottomStart else Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = showMediaPlayer.value && !hide,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 }
            ) {
                SwitchableDynamicMaterialExpressiveTheme(
                    enable = enableArtworkColors,
                    seedColor = Color(vm.metadataImageSeedColor ?: 1)
                ) {
                    val darkPillBg = Color(0xFF15161D)
                    val darkButtonBg = Color(0xFF262836)
                    val accentPlayBg = MaterialTheme.colorScheme.primaryContainer
                    val accentPlayFg = MaterialTheme.colorScheme.onPrimaryContainer

                    Surface(
                        modifier = Modifier
                            .then(
                                if (isWide) {
                                    Modifier.widthIn(min = 320.dp, max = FloatingMediaPlayerMaxWidth)
                                } else {
                                    Modifier.fillMaxWidth()
                                }
                            )
                            .height(FloatingMediaPlayerHeight)
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.08f),
                                shape = CircleShape
                            )
                            .clip(CircleShape)
                            .clickable(onClick = onClick),
                        shape = CircleShape,
                        color = darkPillBg,
                        contentColor = Color.White,
                        shadowElevation = 10.dp
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Left: Circular Artwork / Loading Indicator
                                Box(
                                    modifier = Modifier.size(44.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (vm.isLoading && !vm.isPlaying) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(26.dp),
                                            strokeWidth = 2.5.dp,
                                            color = accentPlayBg
                                        )
                                    } else {
                                        ShimmerAsyncImage(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape),
                                            model = vm.mediaMetadata?.artworkUri,
                                            contentDescription = stringResource(R.string.common_cover_image),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                }

                                if (isWide) {
                                    Spacer(Modifier.width(12.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = vm.mediaMetadata?.title?.toString().orEmpty(),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = Typography.titleSmallEmphasized,
                                            color = Color.White
                                        )
                                        Text(
                                            text = vm.mediaMetadata?.subtitle?.toString().orEmpty(),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = Typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.68f)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                }

                                // Center: 3 Compact Transport Circles matching screenshot [↺] [▶/⏸] [↻]
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MiniTransportCircleButton(
                                        icon = when (vm.seekBackIncrement) {
                                            5000L -> Icons.Rounded.Replay5
                                            10000L -> Icons.Rounded.Replay10
                                            30000L -> Icons.Rounded.Replay30
                                            else -> Icons.Rounded.Replay
                                        },
                                        contentDescription = stringResource(R.string.common_action_seek_back),
                                        size = 38.dp,
                                        iconSize = 20.dp,
                                        containerColor = darkButtonBg,
                                        contentColor = Color.White.copy(alpha = 0.90f),
                                        onClick = { vm.seekBack() }
                                    )

                                    Surface(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                if (vm.isPlaying) vm.pause() else vm.play()
                                            },
                                        shape = CircleShape,
                                        color = accentPlayBg,
                                        contentColor = accentPlayFg
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AnimatedContent(
                                                targetState = vm.isPlaying,
                                                label = "miniPlayPause"
                                            ) { playing ->
                                                Icon(
                                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = stringResource(
                                                        if (playing) R.string.common_action_pause else R.string.common_action_play
                                                    ),
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                    }

                                    MiniTransportCircleButton(
                                        icon = when (vm.seekForwardIncrement) {
                                            5000L -> Icons.Rounded.Forward5
                                            10000L -> Icons.Rounded.Forward10
                                            30000L -> Icons.Rounded.Forward30
                                            else -> Icons.Rounded.Forward
                                        },
                                        contentDescription = stringResource(R.string.common_action_seek_forward),
                                        size = 38.dp,
                                        iconSize = 20.dp,
                                        containerColor = darkButtonBg,
                                        contentColor = Color.White.copy(alpha = 0.90f),
                                        onClick = { vm.seekForward() }
                                    )
                                }

                                // Right: Sleep Timer Pill Button
                                val sleepActive = sleepTimerState.value != null
                                MiniTransportCircleButton(
                                    icon = Icons.Rounded.Bedtime,
                                    contentDescription = stringResource(R.string.common_sleep_timer),
                                    size = 40.dp,
                                    iconSize = 19.dp,
                                    containerColor = if (sleepActive) accentPlayBg else darkButtonBg,
                                    contentColor = if (sleepActive) accentPlayFg else Color.White.copy(alpha = 0.85f),
                                    onClick = { showSleepTimerSheet = true }
                                )
                            }

                            // Isolated hairline progress bar along bottom edge (zero parent recomposition)
                            MiniPlayerProgressHairline(
                                vm = vm,
                                activeColor = accentPlayBg,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                                    .height(2.5.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSleepTimerSheet) {
        MediaPlayerSleepTimerBottomSheet {
            showSleepTimerSheet = false
        }
    }
}

@Composable
private fun MiniTransportCircleButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
private fun MiniPlayerProgressHairline(
    vm: MediaPlayerViewModel,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    val progressState = vm.getProgressState()
    val progress = progressState.value.coerceIn(0f, 1f)

    Canvas(modifier = modifier) {
        val y = size.height / 2f
        val stroke = size.height
        drawLine(
            color = Color.White.copy(alpha = 0.10f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        if (progress > 0f) {
            drawLine(
                color = activeColor,
                start = Offset(0f, y),
                end = Offset(size.width * progress, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun FloatingMediaPlayerSpacer(
    additionalHeight: Dp = 0.dp
) {
    Spacer(
        Modifier.height(LocalFloatingMediaPlayerHeight.current + additionalHeight)
    )
}