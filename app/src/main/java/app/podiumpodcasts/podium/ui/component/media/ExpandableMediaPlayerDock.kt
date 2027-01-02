package app.podiumpodcasts.podium.ui.component.media

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.podiumpodcasts.podium.PlayerButton
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.SystemLists
import app.podiumpodcasts.podium.api.directory.DiscoverSource
import app.podiumpodcasts.podium.api.directory.P20SubFilter
import app.podiumpodcasts.podium.api.rss.EpisodeExtras
import app.podiumpodcasts.podium.api.rss.EpisodeExtrasRepository
import app.podiumpodcasts.podium.api.rss.PodcastChapter
import app.podiumpodcasts.podium.ui.component.common.AnimatedEqualizerBars
import app.podiumpodcasts.podium.ui.component.common.SwitchableDynamicMaterialExpressiveTheme
import app.podiumpodcasts.podium.ui.component.common.VibrantShowPalette
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.component.common.buildVibrantShowPalette
import app.podiumpodcasts.podium.ui.custom.icons.Forward
import app.podiumpodcasts.podium.ui.dialog.ShimmerAsyncImage
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.SaveToListBottomSheet
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.media.MediaPlayerChaptersBottomSheet
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.media.MediaPlayerQueueBottomSheet
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.media.MediaPlayerSleepTimerBottomSheet
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.media.MediaPlayerSpeedBottomSheet
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.media.MediaPlayerTranscriptBottomSheet
import app.podiumpodcasts.podium.ui.formatPlayerTime
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.theme.googleSansCode
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel
import app.podiumpodcasts.podium.ui.vm.SourceTypeState
import app.podiumpodcasts.podium.utils.sha256
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

val BottomPlayingDockHeight = 76.dp

private val ExpressiveSheetSpring = spring<Float>(
    dampingRatio = 0.68f,
    stiffness = 360f
)

/**
 * Continuous gesture-driven player surface:
 * - Collapsed ([expandProgress] == 0f): Pitch-black bottom playing pill dock with connected 3-piece
 *   transport + live circular progress ring.
 * - Expanded ([expandProgress] == 1f): Full-bleed color-immersed Now Playing screen with bottom-aligned
 *   controls, 4-tier podcast Chapters + real synced Transcripts, waveform scrubber with chapter ticks, and
 *   direct 1:1 swipe-down from the album artwork or anywhere on the sheet back into the bottom pill.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpandableMediaPlayerDock(
    expandProgress: Animatable<Float, *>,
    hide: Boolean,
    onOpenEpisode: (origin: String, id: String) -> Unit,
    onBrowseDiscover: (DiscoverSource, P20SubFilter) -> Unit = { _, _ -> },
    onVisibleChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val db = LocalDatabase.current
    val settingsRepository = LocalSettingsRepository.current
    val vm = viewModel<MediaPlayerViewModel>()

    val enableArtworkColors by settingsRepository.appearance.enableArtworkColors.collectAsState(true)
    val rawPalette = remember(vm.metadataImageSeedColor, enableArtworkColors) {
        buildVibrantShowPalette(vm.metadataImageSeedColor, enableArtworkColors)
    }

    // Smoothly animate backdrop color when switching between podcasts
    val animatedBackdrop by animateColorAsState(
        targetValue = rawPalette.backdrop,
        animationSpec = tween(420),
        label = "playerBackdropColor"
    )
    val palette = rawPalette.copy(backdrop = animatedBackdrop)

    val isVisible = vm.isPlayerVisible && !hide
    LaunchedEffect(isVisible) {
        onVisibleChanged(isVisible)
        if (!isVisible && expandProgress.value > 0f) {
            expandProgress.animateTo(0f, ExpressiveSheetSpring)
        }
    }

    // Dynamic status bar icon legibility when Now Playing sheet is expanded over dark/vibrant artwork
    val view = androidx.compose.ui.platform.LocalView.current
    val isDarkTheme = app.podiumpodcasts.podium.ui.theme.LocalIsDarkTheme.current
    val isPlayerExpanded = isVisible && expandProgress.value > 0.5f
    val playerBackdropIsLight = remember(rawPalette.backdrop) {
        val c = rawPalette.backdrop
        (0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue) > 0.46f
    }
    androidx.compose.runtime.DisposableEffect(isPlayerExpanded, playerBackdropIsLight, isDarkTheme) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        if (controller != null && isPlayerExpanded) {
            controller.isAppearanceLightStatusBars = playerBackdropIsLight
        }
        onDispose {
            if (controller != null && isPlayerExpanded) {
                controller.isAppearanceLightStatusBars = !isDarkTheme
            }
        }
    }

    val episodeId = vm.metadataEpisodeId
    val isFavorite by remember(episodeId) {
        if (episodeId != null) db.listItems().isFavorite(episodeId) else flowOf(false)
    }.collectAsState(false)

    // Reactive Podcast Chapters (5-tier incl. live ID3 + local auto-chapters) + Real & Local Transcript loader
    var episodeExtras by remember { mutableStateOf(EpisodeExtras()) }
    var isLoadingExtras by remember { mutableStateOf(false) }
    var extrasRefreshNonce by remember { mutableIntStateOf(0) }

    val localTranscriptionMap by app.podiumpodcasts.podium.api.transcription.LocalTranscriptStore.states.collectAsState()
    val localStoreVersion by app.podiumpodcasts.podium.api.transcription.LocalTranscriptStore.storeVersion.collectAsState()
    val currentTranscriptionState = remember(localTranscriptionMap, episodeId) {
        episodeId?.let { localTranscriptionMap[it] }
            ?: app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState.Idle
    }

    val liveId3Map by EpisodeExtrasRepository.playerId3Chapters.collectAsState()
    val liveId3ForCurrent = remember(liveId3Map, episodeId) {
        episodeId?.let { liveId3Map[it] }.orEmpty()
    }

    // Upgrade chapters immediately when ExoPlayer's onTracksChanged detects embedded ID3 CHAP frames
    LaunchedEffect(liveId3ForCurrent, episodeId) {
        if (liveId3ForCurrent.isNotEmpty() &&
            (episodeExtras.chapters.isEmpty() || episodeExtras.chaptersSource == "Show notes" || episodeExtras.isLocalChapters)
        ) {
            episodeExtras = episodeExtras.copy(
                chapters = liveId3ForCurrent,
                chaptersSource = "Embedded audio chapters",
                isLocalChapters = false
            )
        }
    }

    LaunchedEffect(episodeId, vm.metadataOrigin, vm.metadataAudioUrl, extrasRefreshNonce, localStoreVersion) {
        val id = episodeId
        val origin = vm.metadataOrigin
        val audioUrl = vm.metadataAudioUrl
        if (id.isNullOrBlank()) {
            episodeExtras = EpisodeExtras()
            isLoadingExtras = false
            return@LaunchedEffect
        }

        val description = vm.mediaMetadata?.description?.toString().orEmpty()
        // Instant offline extraction from show notes + any live ID3 chapters (< 5ms)
        if (episodeExtras.transcriptCues.isEmpty() && episodeExtras.chapters.isEmpty()) {
            episodeExtras = EpisodeExtrasRepository.extractInstantFromDescription(
                episodeId = id,
                description = description
            )
        }

        val localFile = if (!origin.isNullOrBlank() && !audioUrl.isNullOrBlank()) {
            File(
                File(File(context.noBackupFilesDir, "downloads"), origin.sha256()),
                audioUrl.sha256()
            )
        } else {
            null
        }

        if (!origin.isNullOrBlank()) {
            isLoadingExtras = true
            val fetched = EpisodeExtrasRepository.loadEpisodeExtras(
                episodeId = id,
                originUrl = origin,
                audioUrl = audioUrl,
                episodeTitle = vm.mediaMetadata?.title?.toString(),
                description = description,
                localAudioFile = localFile,
                appContext = context.applicationContext,
                forceRefresh = extrasRefreshNonce > 0
            )
            episodeExtras = fetched
            isLoadingExtras = false
        }
    }

    val sleepTimerState = vm.getSleepTimerState()

    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSaveToListSheet by remember { mutableStateOf(false) }
    var showChaptersSheet by remember { mutableStateOf(false) }
    var showTranscriptSheet by remember { mutableStateOf(false) }
    val showInlineTranscript by settingsRepository.player.showLiveTranscript.collectAsState(false)
    val liveSentences by settingsRepository.player.liveSentences.collectAsState(1)
    val hiddenButtons by settingsRepository.player.hiddenButtons.collectAsState(emptySet())

    fun animateExpand() {
        scope.launch {
            expandProgress.animateTo(1f, ExpressiveSheetSpring)
        }
    }

    fun animateCollapse(after: (() -> Unit)? = null) {
        scope.launch {
            expandProgress.animateTo(0f, ExpressiveSheetSpring)
            after?.invoke()
        }
    }

    fun toggleFavorite() {
        val currentEpisodeId = vm.metadataEpisodeId ?: return
        scope.launch {
            if (isFavorite) {
                runCatching {
                    val item = db.listItems().get(
                        listId = SystemLists.FAVORITES.id,
                        contentId = currentEpisodeId
                    )
                    db.listItems().deleteAndReindex(
                        listId = item.listId,
                        itemId = item.id,
                        deletedPosition = item.position
                    )
                }
            } else {
                val position = db.listItems().getNextPosition(SystemLists.FAVORITES.id) ?: 0
                db.listItems().addListItemAndRefreshItemCount(
                    listId = SystemLists.FAVORITES.id,
                    contentId = currentEpisodeId,
                    isPodcast = false,
                    position = position
                )
            }
        }
    }

    BackHandler(enabled = isVisible && expandProgress.value > 0.35f) {
        animateCollapse()
    }

    if (!isVisible) return

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val totalHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val dockHeightPx = with(density) { BottomPlayingDockHeight.toPx() }
        val dragTravelPx = (totalHeightPx - dockHeightPx).coerceAtLeast(240f)
        val progress = expandProgress.value.coerceIn(0f, 1f)

        // Backdrop dimming scrim behind the rising sheet
        if (progress > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f * progress))
                    .pointerInput(Unit) {
                        detectTapGestures { animateCollapse() }
                    }
            )
        }

        // 1) Collapsed Bottom Playing Pill Dock
        val dockAlpha = (1f - progress * 2.4f).coerceIn(0f, 1f)
        var isDraggingUp by remember { mutableStateOf(false) }
        if (dockAlpha > 0.01f || isDraggingUp) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(BottomPlayingDockHeight)
                    .graphicsLayer {
                        alpha = dockAlpha
                        translationY = -progress * 44f
                    }
                    .pointerInput(dragTravelPx) {
                        val velocityTracker = VelocityTracker()
                        var crossedThreshold = false
                        var totalDragY = 0f
                        detectVerticalDragGestures(
                            onDragStart = {
                                isDraggingUp = true
                                velocityTracker.resetTracking()
                                crossedThreshold = false
                                totalDragY = 0f
                                view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                totalDragY += dragAmount
                                velocityTracker.addPosition(
                                    change.uptimeMillis,
                                    androidx.compose.ui.geometry.Offset(0f, totalDragY)
                                )
                                val deltaProgress = -dragAmount / dragTravelPx
                                val next = (expandProgress.value + deltaProgress).coerceIn(0f, 1f)
                                if (!crossedThreshold && next > 0.12f) {
                                    crossedThreshold = true
                                    view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                }
                                scope.launch {
                                    expandProgress.snapTo(next)
                                }
                            },
                            onDragEnd = {
                                isDraggingUp = false
                                val velocityY = velocityTracker.calculateVelocity().y
                                val shouldExpand = velocityY < -350f || expandProgress.value > 0.12f
                                if (shouldExpand) {
                                    val code = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                        android.view.HapticFeedbackConstants.CONFIRM
                                    } else {
                                        android.view.HapticFeedbackConstants.KEYBOARD_TAP
                                    }
                                    view.performHapticFeedback(code)
                                }
                                scope.launch {
                                    expandProgress.animateTo(
                                        targetValue = if (shouldExpand) 1f else 0f,
                                        animationSpec = ExpressiveSheetSpring
                                    )
                                }
                            },
                            onDragCancel = {
                                isDraggingUp = false
                                val shouldExpand = expandProgress.value > 0.12f
                                scope.launch {
                                    expandProgress.animateTo(
                                        targetValue = if (shouldExpand) 1f else 0f,
                                        animationSpec = ExpressiveSheetSpring
                                    )
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTapGestures {
                            view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                            animateExpand()
                        }
                    }
            ) {
                CollapsedBottomPlayingPillDock(
                    vm = vm,
                    palette = palette,
                    sleepTimerActive = sleepTimerState.value != null,
                    onExpand = ::animateExpand,
                    onSleepClick = { showSleepTimerSheet = true }
                )
            }
        }

        // 2) Full-Screen Color-Immersed Now Playing Sheet with 1:1 Swipe-Down from Album Artwork!
        if (progress > 0.005f) {
            val sheetCorner = lerp(36.dp, 0.dp, ((progress - 0.88f) / 0.12f).coerceIn(0f, 1f))
            val sheetShape = RoundedCornerShape(topStart = sheetCorner, topEnd = sheetCorner)
            val isVeryShortScreen = maxHeight < 580.dp

            // Reusable swipe-down drag modifier attached both to the sheet AND directly to the album artwork
            val swipeDownModifier = Modifier.pointerInput(dragTravelPx) {
                val velocityTracker = VelocityTracker()
                var crossedCollapse = false
                detectVerticalDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        crossedCollapse = false
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if (dragAmount > 0f || expandProgress.value < 1f) {
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val deltaProgress = -dragAmount / dragTravelPx
                            val next = (expandProgress.value + deltaProgress).coerceIn(0f, 1f)
                            if (!crossedCollapse && next < 0.80f) {
                                crossedCollapse = true
                                view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                            }
                            scope.launch {
                                expandProgress.snapTo(next)
                            }
                        }
                    },
                    onDragEnd = {
                        if (expandProgress.value < 0.999f) {
                            val velocityY = velocityTracker.calculateVelocity().y
                            val shouldCollapse = velocityY > 450f || expandProgress.value < 0.80f
                            if (shouldCollapse) {
                                val code = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                    android.view.HapticFeedbackConstants.GESTURE_END
                                } else {
                                    android.view.HapticFeedbackConstants.CLOCK_TICK
                                }
                                view.performHapticFeedback(code)
                            }
                            scope.launch {
                                expandProgress.animateTo(
                                    targetValue = if (shouldCollapse) 0f else 1f,
                                    animationSpec = ExpressiveSheetSpring
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            expandProgress.animateTo(1f, ExpressiveSheetSpring)
                        }
                    }
                )
            }

            SwitchableDynamicMaterialExpressiveTheme(
                enable = enableArtworkColors,
                seedColor = Color(vm.metadataImageSeedColor ?: 1)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = (1f - progress) * dragTravelPx
                            alpha = (progress * 3.5f).coerceIn(0f, 1f)
                        }
                        .clip(sheetShape)
                        .then(swipeDownModifier),
                    shape = sheetShape,
                    color = palette.backdrop,
                    contentColor = palette.onBackdrop
                ) {
                    ExpandedNowPlayingContent(
                        vm = vm,
                        palette = palette,
                        extras = episodeExtras,
                        isLoadingExtras = isLoadingExtras,
                        isFavorite = isFavorite,
                        sleepTimerMinutes = sleepTimerState.value,
                        expandProgress = progress,
                        compactHeight = isVeryShortScreen,
                        showInlineTranscript = showInlineTranscript,
                        liveSentences = liveSentences,
                        hiddenButtons = hiddenButtons,
                        albumSwipeModifier = swipeDownModifier,
                        onCollapse = { animateCollapse() },
                        onOpenInfo = {
                            val origin = vm.metadataOrigin
                            val id = vm.metadataEpisodeId
                            if (origin != null && id != null) {
                                animateCollapse { onOpenEpisode(origin, id) }
                            }
                        },
                        onToggleFavorite = ::toggleFavorite,
                        onOpenQueue = { showQueueSheet = true },
                        onOpenSpeed = { showSpeedSheet = true },
                        onOpenChapters = { showChaptersSheet = true },
                        onOpenTranscript = { showTranscriptSheet = true },
                        onToggleInlineTranscript = {
                            scope.launch { settingsRepository.player.setShowLiveTranscript(!showInlineTranscript) }
                        },
                        onOpenFolders = {
                            if (vm.metadataEpisodeId != null) showSaveToListSheet = true
                        },
                        onOpenSleepTimer = { showSleepTimerSheet = true }
                    )
                }
            }
        }
    }

    if (showSleepTimerSheet) {
        MediaPlayerSleepTimerBottomSheet { showSleepTimerSheet = false }
    }

    if (showSpeedSheet) {
        MediaPlayerSpeedBottomSheet { showSpeedSheet = false }
    }

    if (showQueueSheet) {
        MediaPlayerQueueBottomSheet(
            onOpenEpisode = { origin, id ->
                showQueueSheet = false
                animateCollapse { onOpenEpisode(origin, id) }
            }
        ) {
            showQueueSheet = false
        }
    }

    if (showChaptersSheet) {
        MediaPlayerChaptersBottomSheet(
            chapters = episodeExtras.chapters,
            sourceLabel = episodeExtras.chaptersSource,
            isLocalChapters = episodeExtras.isLocalChapters,
            isLoading = isLoadingExtras,
            transcriptionState = currentTranscriptionState,
            onGenerateLocalChapters = {
                val id = vm.metadataEpisodeId ?: return@MediaPlayerChaptersBottomSheet
                val title = vm.mediaMetadata?.title?.toString().orEmpty().ifBlank { "Episode" }
                app.podiumpodcasts.podium.api.transcription.LocalTranscriptionWorker.enqueue(
                    context = context.applicationContext,
                    episodeId = id,
                    episodeTitle = title
                )
            },
            onCancelLocalTranscription = {
                val id = vm.metadataEpisodeId ?: return@MediaPlayerChaptersBottomSheet
                app.podiumpodcasts.podium.api.transcription.LocalTranscriptionWorker.cancel(
                    context = context.applicationContext,
                    episodeId = id
                )
            },
            onRefresh = { extrasRefreshNonce++ },
            onOpenShowNotes = {
                showChaptersSheet = false
                val origin = vm.metadataOrigin
                val id = vm.metadataEpisodeId
                if (origin != null && id != null) {
                    animateCollapse { onOpenEpisode(origin, id) }
                }
            },
            onBrowseChaptersShows = {
                showChaptersSheet = false
                animateCollapse {
                    onBrowseDiscover(DiscoverSource.CHAPTERS_AND_CC, P20SubFilter.HAS_CHAPTERS)
                }
            },
            onDismiss = { showChaptersSheet = false }
        )
    }

    if (showTranscriptSheet) {
        MediaPlayerTranscriptBottomSheet(
            cues = episodeExtras.transcriptCues,
            isSynced = episodeExtras.isTranscriptSynced,
            isLocalTranscript = episodeExtras.isLocalTranscript,
            sourceLabel = episodeExtras.transcriptSource,
            webTranscriptUrl = episodeExtras.webTranscriptUrl,
            isLoading = isLoadingExtras,
            isEpisodeDownloaded = vm.mediaSourceType is SourceTypeState.Downloaded,
            transcriptionState = currentTranscriptionState,
            onStartLocalTranscription = {
                val id = vm.metadataEpisodeId ?: return@MediaPlayerTranscriptBottomSheet
                val title = vm.mediaMetadata?.title?.toString().orEmpty().ifBlank { "Episode" }
                app.podiumpodcasts.podium.api.transcription.LocalTranscriptionWorker.enqueue(
                    context = context.applicationContext,
                    episodeId = id,
                    episodeTitle = title
                )
            },
            onCancelLocalTranscription = {
                val id = vm.metadataEpisodeId ?: return@MediaPlayerTranscriptBottomSheet
                app.podiumpodcasts.podium.api.transcription.LocalTranscriptionWorker.cancel(
                    context = context.applicationContext,
                    episodeId = id
                )
            },
            onDeleteLocalTranscript = {
                val id = vm.metadataEpisodeId ?: return@MediaPlayerTranscriptBottomSheet
                app.podiumpodcasts.podium.api.transcription.LocalTranscriptStore.deleteLocalTranscript(
                    context = context.applicationContext,
                    episodeId = id
                )
            },
            onRefresh = { extrasRefreshNonce++ },
            onOpenShowNotes = {
                showTranscriptSheet = false
                val origin = vm.metadataOrigin
                val id = vm.metadataEpisodeId
                if (origin != null && id != null) {
                    animateCollapse { onOpenEpisode(origin, id) }
                }
            },
            onBrowseTranscriptShows = {
                showTranscriptSheet = false
                animateCollapse {
                    onBrowseDiscover(DiscoverSource.CHAPTERS_AND_CC, P20SubFilter.HAS_TRANSCRIPTS)
                }
            },
            onDismiss = { showTranscriptSheet = false }
        )
    }

    if (showSaveToListSheet && vm.metadataEpisodeId != null) {
        SaveToListBottomSheet(
            contentId = vm.metadataEpisodeId!!,
            isPodcast = false,
            onDismiss = { showSaveToListSheet = false }
        )
    }
}

/**
 * Collapsed pitch-black bottom playing pill dock:
 * Left rounded-square artwork (+ subtle playing equalizer badge) |
 * Center connected 3-piece M3 transport ([↺30] [▶ + ring] [↻30]) |
 * Right circular Sleep button
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CollapsedBottomPlayingPillDock(
    vm: MediaPlayerViewModel,
    palette: VibrantShowPalette,
    sleepTimerActive: Boolean,
    onExpand: () -> Unit,
    onSleepClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val charcoalButton = Color(0xFF272733)
    val centerCorner by animateDpAsState(
        targetValue = if (vm.isPlaying) 22.dp else 10.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "miniPlayCornerMorph"
    )

    val backKick = remember { Animatable(0f) }
    val fwdKick = remember { Animatable(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.24f))
        )

        Spacer(Modifier.height(7.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Rounded-Square Cover Thumbnail with subtle live equalizer dot when playing
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .bouncyClickable(onClick = onExpand),
                contentAlignment = Alignment.Center
            ) {
                ShimmerAsyncImage(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp)),
                    model = vm.mediaMetadata?.artworkUri,
                    contentDescription = stringResource(R.string.common_cover_image),
                    contentScale = ContentScale.Crop
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = vm.isPlaying,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 4.dp, vertical = 3.dp)
                    ) {
                        AnimatedEqualizerBars(
                            isPlaying = true,
                            color = Color.White,
                            height = 8.dp,
                            barWidth = 2.dp
                        )
                    }
                }
            }

            // Center: Connected 3-Piece Expressive Transport Pill Group
            Row(
                modifier = Modifier.height(44.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val leftShape = RoundedCornerShape(
                    topStart = 22.dp, bottomStart = 22.dp,
                    topEnd = 6.dp, bottomEnd = 6.dp
                )
                Surface(
                    modifier = Modifier
                        .width(50.dp)
                        .fillMaxHeight()
                        .bouncyClickable {
                            vm.seekBack()
                            scope.launch {
                                backKick.snapTo(-24f)
                                backKick.animateTo(
                                    0f,
                                    spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
                                )
                            }
                        },
                    shape = leftShape,
                    color = charcoalButton,
                    contentColor = Color.White.copy(alpha = 0.92f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when (vm.seekBackIncrement) {
                                5000L -> Icons.Rounded.Replay5
                                10000L -> Icons.Rounded.Replay10
                                30000L -> Icons.Rounded.Replay30
                                else -> Icons.Rounded.Replay
                            },
                            contentDescription = stringResource(R.string.common_action_seek_back),
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { rotationZ = backKick.value }
                        )
                    }
                }

                // Center Play/Pause pill with isolated circular progress ring
                Surface(
                    modifier = Modifier
                        .width(54.dp)
                        .fillMaxHeight()
                        .bouncyClickable {
                            if (vm.isPlaying) vm.pause() else vm.play()
                        },
                    shape = RoundedCornerShape(centerCorner),
                    color = palette.miniPlayAccent,
                    contentColor = palette.miniPlayOnAccent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MiniPlayProgressRing(
                            vm = vm,
                            ringColor = palette.miniPlayOnAccent,
                            modifier = Modifier.size(36.dp)
                        )

                        if (vm.isLoading && !vm.isPlaying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = palette.miniPlayOnAccent
                            )
                        } else {
                            AnimatedContent(
                                targetState = vm.isPlaying,
                                label = "dockPlayPause"
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(
                                        if (playing) R.string.common_action_pause else R.string.common_action_play
                                    ),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                val rightShape = RoundedCornerShape(
                    topStart = 6.dp, bottomStart = 6.dp,
                    topEnd = 22.dp, bottomEnd = 22.dp
                )
                Surface(
                    modifier = Modifier
                        .width(50.dp)
                        .fillMaxHeight()
                        .bouncyClickable {
                            vm.seekForward()
                            scope.launch {
                                fwdKick.snapTo(24f)
                                fwdKick.animateTo(
                                    0f,
                                    spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
                                )
                            }
                        },
                    shape = rightShape,
                    color = charcoalButton,
                    contentColor = Color.White.copy(alpha = 0.92f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when (vm.seekForwardIncrement) {
                                5000L -> Icons.Rounded.Forward5
                                10000L -> Icons.Rounded.Forward10
                                30000L -> Icons.Rounded.Forward30
                                else -> Icons.Rounded.Forward
                            },
                            contentDescription = stringResource(R.string.common_action_seek_forward),
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { rotationZ = fwdKick.value }
                        )
                    }
                }
            }

            // Right: Circular Sleep Timer Button
            Surface(
                modifier = Modifier
                    .size(44.dp)
                    .bouncyClickable(onClick = onSleepClick),
                shape = CircleShape,
                color = if (sleepTimerActive) palette.miniPlayAccent else charcoalButton,
                contentColor = if (sleepTimerActive) palette.miniPlayOnAccent else Color.White.copy(alpha = 0.90f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = stringResource(R.string.common_sleep_timer),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayProgressRing(
    vm: MediaPlayerViewModel,
    ringColor: Color,
    modifier: Modifier = Modifier
) {
    val progressState = vm.getProgressState()
    val progress = progressState.value.coerceIn(0f, 1f)

    Canvas(modifier = modifier) {
        val strokePx = 2.2.dp.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(size.width - strokePx, size.height - strokePx)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = ringColor.copy(alpha = 0.28f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )

        if (progress > 0f) {
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpandedNowPlayingContent(
    vm: MediaPlayerViewModel,
    palette: VibrantShowPalette,
    extras: EpisodeExtras,
    isLoadingExtras: Boolean,
    isFavorite: Boolean,
    sleepTimerMinutes: Int?,
    expandProgress: Float,
    compactHeight: Boolean,
    showInlineTranscript: Boolean,
    liveSentences: Int,
    hiddenButtons: Set<PlayerButton>,
    albumSwipeModifier: Modifier,
    onCollapse: () -> Unit,
    onOpenInfo: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenTranscript: () -> Unit,
    onToggleInlineTranscript: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenSleepTimer: () -> Unit
) {
    // Only a timed transcript can follow the audio; any other opens in the full sheet.
    val hasLiveTranscript = extras.isTranscriptSynced && extras.transcriptCues.isNotEmpty()
    val showLiveSentence = showInlineTranscript && hasLiveTranscript
    val liveShade by animateFloatAsState(if (showLiveSentence) 0.94f else 0f, label = "liveSentenceShade")

    val containerModifier = if (compactHeight) {
        Modifier
            .fillMaxSize()
            .background(palette.backdrop)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    } else {
        Modifier
            .fillMaxSize()
            .background(palette.backdrop)
            .navigationBarsPadding()
    }

    Column(
        modifier = containerModifier
    ) {
        // Upper Full-Bleed Hero Artwork: takes flexible weight(1f) so controls sit comfortably low & balanced on every screen!
        // Directly accepts swipe-down gestures so dragging down on the album art immediately minimizes to the bottom pill.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (compactHeight) {
                        // Large system text needs more room below the top buttons; this layout scrolls
                        Modifier.height(if (LocalDensity.current.fontScale > 1.3f) 320.dp else 250.dp)
                    } else {
                        Modifier.weight(1f)
                    }
                )
                .then(albumSwipeModifier)
        ) {
            // Subtle breathing parallax on artwork during swipe-down drag
            val artScale = 0.94f + (0.06f * expandProgress)
            AnimatedContent(
                targetState = vm.mediaMetadata?.artworkUri,
                label = "expandedArtwork"
            ) { artworkUri ->
                ShimmerAsyncImage(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = artScale
                            scaleY = artScale
                        },
                    model = artworkUri,
                    contentDescription = stringResource(R.string.common_cover_image),
                    contentScale = ContentScale.Crop
                )
            }

            // Stronger top gradient for crisp floating top bar legibility over bright artwork
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.48f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Seamless bottom vertical fade into show backdrop color
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.56f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.40f to palette.backdrop.copy(alpha = 0.56f),
                                0.76f to palette.backdrop.copy(alpha = 0.94f),
                                1.0f to palette.backdrop
                            )
                        )
                    )
            )

            // Top Grabber Handle + Clean 4-Pill Floating Bar: [v] · [Up Next · N] · [i] · [⋯]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 8.dp, start = 16.dp, end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.62f))
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerOverlayIconPill(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.common_action_back),
                        containerColor = palette.pillContainer.copy(alpha = 0.92f),
                        contentColor = palette.pillContent,
                        onClick = onCollapse
                    )

                    if (PlayerButton.UP_NEXT !in hiddenButtons) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .bouncyClickable(onClick = onOpenQueue),
                            shape = CircleShape,
                            color = palette.pillContainer.copy(alpha = 0.92f),
                            contentColor = palette.pillContent
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                    contentDescription = "Up Next",
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (vm.queue.isNotEmpty()) "Up Next · ${vm.queue.size}" else "Up Next",
                                    style = Typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }

                    if (PlayerButton.MOMENT !in hiddenButtons) {
                        val saveMoment = rememberMomentSaver(removeIfSaved = false)
                        PlayerOverlayIconPill(
                            icon = Icons.Rounded.BookmarkAdd,
                            contentDescription = stringResource(R.string.moment_save),
                            containerColor = palette.pillContainer.copy(alpha = 0.92f),
                            contentColor = palette.pillContent,
                            onClick = {
                                val cues = if (extras.isTranscriptSynced) extras.transcriptCues else emptyList()
                                vm.createMoment(cues, vm.positionNow())?.let(saveMoment)
                            }
                        )
                    }

                    if (PlayerButton.INFO !in hiddenButtons) {
                        PlayerOverlayIconPill(
                            icon = Icons.Rounded.Info,
                            contentDescription = stringResource(R.string.common_info),
                            containerColor = palette.pillContainer.copy(alpha = 0.92f),
                            contentColor = palette.pillContent,
                            onClick = onOpenInfo
                        )
                    }

                    if (PlayerButton.SAVE !in hiddenButtons) {
                        PlayerOverlayIconPill(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = stringResource(R.string.common_action_save),
                            containerColor = palette.pillContainer.copy(alpha = 0.92f),
                            contentColor = palette.pillContent,
                            onClick = onOpenFolders
                        )
                    }
                }
            }

            // Centered Show Subtitle (+ tiny Downloaded check if offline) + Bold Episode Title anchored at the bottom of the hero art
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    // Stay below the top buttons
                    .statusBarsPadding()
                    .padding(top = 72.dp)
                    .drawBehind {
                        // Fades the artwork out behind the live sentence so it stays readable on any cover
                        val fade = (if (compactHeight) 16.dp else 48.dp).toPx()
                        val shadeHeight = size.height + fade
                        val shade = palette.backdrop.copy(alpha = liveShade)
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to palette.backdrop.copy(alpha = 0f),
                                fade / shadeHeight to shade,
                                1f to shade,
                                startY = -fade,
                                endY = size.height
                            ),
                            topLeft = Offset(0f, -fade),
                            size = Size(size.width, shadeHeight)
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedVisibility(
                    // The title takes its space first, the sentences get what is left
                    modifier = Modifier.weight(1f, fill = false),
                    visible = showLiveSentence,
                    enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
                    label = "liveTranscriptSentence"
                ) {
                    LiveTranscriptSentence(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        vm = vm,
                        cues = extras.transcriptCues,
                        palette = palette,
                        compactHeight = compactHeight,
                        sentences = liveSentences,
                        onExpand = onOpenTranscript
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                        .bouncyClickable(pressedScale = 0.97f, onClick = onOpenInfo),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val subtitle = vm.mediaMetadata?.subtitle?.toString().orEmpty()
                    if (subtitle.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = subtitle,
                                style = Typography.labelLarge.copy(
                                    color = palette.onBackdropMuted,
                                    fontWeight = FontWeight.Medium
                                ),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (vm.mediaSourceType is SourceTypeState.Downloaded) {
                                Icon(
                                    imageVector = Icons.Rounded.DownloadDone,
                                    contentDescription = "Downloaded",
                                    modifier = Modifier.size(13.dp),
                                    tint = palette.onBackdropMuted
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                    }

                    Text(
                        text = vm.mediaMetadata?.title?.toString().orEmpty(),
                        style = Typography.titleLarge.copy(
                            color = palette.onBackdrop,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            lineHeight = 28.sp
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = if (compactHeight && showLiveSentence) 1 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Bottom-Anchored Control Deck:
        // 1) Active Chapter Banner (if available) -> 2) Waveform Scrubber -> 3) 3-Piece Play/Skip Transport -> 4) 5-Item Utility Pill Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1) Live Current Chapter Banner (if this episode has chapters or show-note timestamps)
            if (extras.chapters.isNotEmpty()) {
                ActiveChapterPillBanner(
                    vm = vm,
                    chapters = extras.chapters,
                    palette = palette,
                    onClick = onOpenChapters,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(12.dp))
            } else {
                Spacer(Modifier.height(4.dp))
            }

            // 2) Isolated Waveform Scrubber + Chapter Tick Dots + Tall Vertical Pill Thumb
            ExpandedWaveformScrubber(
                vm = vm,
                chapters = extras.chapters,
                palette = palette,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
            )

            Spacer(Modifier.height(18.dp))

            // 3) Signature 3-Piece Connected Chunky Transport Block — elevated into the natural thumb zone!
            ExpandedConnectedTransport(
                vm = vm,
                palette = palette,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )

            Spacer(Modifier.height(22.dp))

            // 4) Clean 5-item Secondary Utility Pill Row at bottom: [♡] [1.0x] [Chapters] [Transcript] [🌙]
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1) Compact circular Like toggle
                    if (PlayerButton.LIKE !in hiddenButtons) {
                        ExpandedCircleActionPill(
                            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isFavorite) "Liked" else "Like",
                            active = isFavorite,
                            palette = palette,
                            onClick = onToggleFavorite
                        )
                    }

                    // 2) Playback Speed pill (text-only: "1.0x" is self-explanatory and saves ~18dp)
                    if (PlayerButton.SPEED !in hiddenButtons) {
                        val speedText = if (vm.speed % 1f == 0f) {
                            String.format(Locale.US, "%.1fx", vm.speed)
                        } else {
                            String.format(Locale.US, "%.2gx", vm.speed)
                        }
                        ExpandedActionPill(
                            icon = null,
                            label = if (vm.skipSilenceEnabled) "$speedText·T" else speedText,
                            active = vm.speed != 1f || vm.skipSilenceEnabled,
                            dimmed = false,
                            palette = palette,
                            onClick = onOpenSpeed
                        )
                    }

                    // 3) Chapters pill (ActiveChapterPillBanner above already displays live "3/14 · Title")
                    if (PlayerButton.CHAPTERS !in hiddenButtons) {
                        val hasChapters = extras.chapters.isNotEmpty()
                        ExpandedActionPill(
                            icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            label = "Chapters",
                            active = hasChapters,
                            dimmed = !hasChapters && !isLoadingExtras,
                            palette = palette,
                            onClick = onOpenChapters
                        )
                    }

                    // 4) Transcript pill: shows and hides the live sentence; opens the full sheet when there is none
                    if (PlayerButton.TRANSCRIPT !in hiddenButtons) {
                        val hasTranscript = extras.transcriptCues.isNotEmpty()
                        ExpandedActionPill(
                            icon = Icons.Rounded.Subtitles,
                            label = "Transcript",
                            active = showLiveSentence,
                            toggled = showLiveSentence.takeIf { hasLiveTranscript },
                            dimmed = !hasTranscript && !isLoadingExtras,
                            palette = palette,
                            onClick = {
                                if (hasLiveTranscript) onToggleInlineTranscript() else onOpenTranscript()
                            }
                        )
                    }

                    // 5) Sleep Timer — compact circle when off, expands to pill with minutes when active
                    if (PlayerButton.SLEEP_TIMER !in hiddenButtons) {
                        if (sleepTimerMinutes != null) {
                            ExpandedActionPill(
                                icon = Icons.Rounded.Bedtime,
                                label = "${sleepTimerMinutes}m",
                                active = true,
                                dimmed = false,
                                palette = palette,
                                onClick = onOpenSleepTimer
                            )
                        } else {
                            ExpandedCircleActionPill(
                                icon = Icons.Rounded.Bedtime,
                                contentDescription = stringResource(R.string.common_sleep_timer),
                                active = false,
                                palette = palette,
                                onClick = onOpenSleepTimer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveChapterPillBanner(
    vm: MediaPlayerViewModel,
    chapters: List<PodcastChapter>,
    palette: VibrantShowPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progressState = vm.getProgressState()
    val durationMs = vm.currentDuration.coerceAtLeast(1L)
    val posMs = (progressState.value.coerceIn(0f, 1f) * durationMs).toLong()
    val activeIdx = chapters.indexOfLast { it.startMs <= posMs + 500L }.coerceAtLeast(0)
    val activeChapter = chapters.getOrNull(activeIdx) ?: return

    Surface(
        modifier = modifier
            .height(32.dp)
            .bouncyClickable(pressedScale = 0.96f, onClick = onClick),
        shape = CircleShape,
        color = palette.darkChipContainer.copy(alpha = 0.34f),
        contentColor = palette.onBackdrop
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedEqualizerBars(
                isPlaying = vm.isPlaying,
                color = palette.onBackdrop,
                height = 11.dp,
                barWidth = 2.dp
            )
            Text(
                text = "${activeIdx + 1}/${chapters.size} · ${activeChapter.title}",
                style = Typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open chapters",
                modifier = Modifier.size(16.dp),
                tint = palette.onBackdropMuted
            )
        }
    }
}

@Composable
private fun PlayerOverlayIconPill(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(40.dp)
            .bouncyClickable(onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ExpandedCircleActionPill(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    palette: VibrantShowPalette,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (active) palette.pillActiveContainer else palette.onBackdrop.copy(alpha = 0.16f),
        label = "circleActionBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) palette.pillActiveContent else palette.onBackdrop,
        label = "circleActionFg"
    )

    Surface(
        modifier = Modifier
            .size(40.dp)
            .bouncyClickable(onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ExpandedActionPill(
    icon: ImageVector? = null,
    label: String,
    active: Boolean,
    dimmed: Boolean = false,
    toggled: Boolean? = null,
    palette: VibrantShowPalette,
    onClick: () -> Unit
) {
    val targetBg = when {
        active -> palette.pillActiveContainer
        dimmed -> palette.onBackdrop.copy(alpha = 0.14f)
        else -> palette.onBackdrop.copy(alpha = 0.18f)
    }
    val targetFg = when {
        active -> palette.pillActiveContent
        dimmed -> palette.onBackdrop.copy(alpha = 0.78f)
        else -> palette.onBackdrop
    }
    val containerColor by animateColorAsState(
        targetValue = targetBg,
        label = "actionPillBg"
    )
    val contentColor by animateColorAsState(
        targetValue = targetFg,
        label = "actionPillFg"
    )

    Surface(
        modifier = Modifier
            .height(40.dp)
            .semantics { if (toggled != null) toggleableState = ToggleableState(toggled) }
            .bouncyClickable(onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = Typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ExpandedWaveformScrubber(
    vm: MediaPlayerViewModel,
    chapters: List<PodcastChapter>,
    palette: VibrantShowPalette,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val progressState = vm.getProgressState()

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    val displayFraction = if (isDragging) dragFraction else progressState.value.coerceIn(0f, 1f)
    val durationMs = vm.currentDuration.coerceAtLeast(1L)
    val elapsedMs = (displayFraction * durationMs).toLong().coerceIn(0L, durationMs)
    val remainingMs = (durationMs - elapsedMs).coerceAtLeast(0L)

    val phase = if (vm.isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "wavePulse")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        ).value
    } else {
        0f
    }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        val fraction = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        dragFraction = fraction
                        isDragging = true
                        vm.seek((fraction * durationMs).toLong())
                        scope.launch {
                            delay(250)
                            isDragging = false
                        }
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFraction = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            vm.seek((dragFraction * durationMs).toLong())
                            scope.launch {
                                delay(250)
                                isDragging = false
                            }
                        },
                        onDragCancel = { isDragging = false }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            ) {
                val centerY = size.height / 2f
                val strokeWidth = 2.5.dp.toPx()
                val thumbX = (displayFraction * size.width).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())

                drawLine(
                    color = palette.trackInactive,
                    start = Offset(thumbX, centerY),
                    end = Offset(size.width, centerY),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )

                // Subtle chapter marker ticks along the scrubber track
                if (chapters.size >= 2 && durationMs > 1000L) {
                    val dotRadius = 2.2.dp.toPx()
                    for (chapter in chapters) {
                        val frac = (chapter.startMs.toFloat() / durationMs.toFloat()).coerceIn(0.01f, 0.99f)
                        val cx = frac * size.width
                        drawCircle(
                            color = if (cx <= thumbX) palette.trackActive else palette.trackActive.copy(alpha = 0.55f),
                            radius = dotRadius,
                            center = Offset(cx, centerY)
                        )
                    }
                }

                val maxWaveSpan = 42.dp.toPx()
                val waveSpan = maxWaveSpan.coerceAtMost(thumbX)
                val flatEnd = (thumbX - waveSpan).coerceAtLeast(0f)

                if (flatEnd > 0f) {
                    drawLine(
                        color = palette.trackActive,
                        start = Offset(0f, centerY),
                        end = Offset(flatEnd, centerY),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                }

                if (waveSpan > 4.dp.toPx()) {
                    val path = Path()
                    val steps = 28
                    val ampScale = (waveSpan / maxWaveSpan).coerceIn(0.22f, 1f)
                    val maxAmp = (if (vm.isPlaying) 8.5.dp.toPx() else 3.5.dp.toPx()) * ampScale
                    for (i in 0..steps) {
                        val t = i / steps.toFloat()
                        val x = flatEnd + t * waveSpan
                        val envelope = sin(t * PI).toFloat()
                        val oscillation = sin(t * 3.5f * PI + phase).toFloat()
                        val y = centerY + oscillation * envelope * maxAmp
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = palette.trackActive,
                        style = Stroke(
                            width = strokeWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                val thumbWidth = 3.4.dp.toPx()
                val thumbHeight = 23.dp.toPx()
                drawRoundRect(
                    color = palette.trackActive,
                    topLeft = Offset(thumbX - thumbWidth / 2f, centerY - thumbHeight / 2f),
                    size = Size(thumbWidth, thumbHeight),
                    cornerRadius = CornerRadius(thumbWidth / 2f, thumbWidth / 2f)
                )
            }
        }

        Spacer(Modifier.height(3.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatPlayerTime(time = elapsedMs, duration = durationMs),
                style = Typography.labelSmall.copy(
                    fontFamily = googleSansCode(),
                    color = palette.onBackdropMuted,
                    fontSize = 11.sp
                )
            )
            Text(
                text = "-${formatPlayerTime(time = remainingMs, duration = durationMs)}",
                style = Typography.labelSmall.copy(
                    fontFamily = googleSansCode(),
                    color = palette.onBackdropMuted,
                    fontSize = 11.sp
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpandedConnectedTransport(
    vm: MediaPlayerViewModel,
    palette: VibrantShowPalette,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val centerCorner by animateDpAsState(
        targetValue = if (vm.isPlaying) 12.dp else 28.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "expandedPlayCorner"
    )

    val backKick = remember { Animatable(0f) }
    val fwdKick = remember { Animatable(0f) }

    Row(
        modifier = modifier.height(74.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val leftShape = RoundedCornerShape(
            topStart = 37.dp, bottomStart = 37.dp,
            topEnd = 10.dp, bottomEnd = 10.dp
        )
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .bouncyClickable {
                    vm.seekBack()
                    scope.launch {
                        backKick.snapTo(-24f)
                        backKick.animateTo(
                            0f,
                            spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
                        )
                    }
                },
            shape = leftShape,
            color = palette.transportSideContainer,
            contentColor = palette.transportSideContent
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = when (vm.seekBackIncrement) {
                        5000L -> Icons.Rounded.Replay5
                        10000L -> Icons.Rounded.Replay10
                        30000L -> Icons.Rounded.Replay30
                        else -> Icons.Rounded.Replay
                    },
                    contentDescription = stringResource(R.string.common_action_seek_back),
                    modifier = Modifier
                        .size(30.dp)
                        .graphicsLayer { rotationZ = backKick.value }
                )
            }
        }

        Surface(
            modifier = Modifier
                .weight(1.16f)
                .fillMaxHeight()
                .bouncyClickable {
                    if (vm.isPlaying) vm.pause() else vm.play()
                },
            shape = RoundedCornerShape(centerCorner.coerceAtLeast(0.dp)),
            color = palette.transportCenterContainer,
            contentColor = palette.transportCenterContent
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (vm.isLoading && !vm.isPlaying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 3.dp,
                        color = palette.transportCenterContent
                    )
                } else {
                    AnimatedContent(
                        targetState = vm.isPlaying,
                        label = "expandedPlayPause"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(
                                if (playing) R.string.common_action_pause else R.string.common_action_play
                            ),
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
        }

        val rightShape = RoundedCornerShape(
            topStart = 10.dp, bottomStart = 10.dp,
            topEnd = 38.dp, bottomEnd = 38.dp
        )
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .bouncyClickable {
                    vm.seekForward()
                    scope.launch {
                        fwdKick.snapTo(24f)
                        fwdKick.animateTo(
                            0f,
                            spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
                        )
                    }
                },
            shape = rightShape,
            color = palette.transportSideContainer,
            contentColor = palette.transportSideContent
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = when (vm.seekForwardIncrement) {
                        5000L -> Icons.Rounded.Forward5
                        10000L -> Icons.Rounded.Forward10
                        30000L -> Icons.Rounded.Forward30
                        else -> Icons.Rounded.Forward
                    },
                    contentDescription = stringResource(R.string.common_action_seek_forward),
                    modifier = Modifier
                        .size(30.dp)
                        .graphicsLayer { rotationZ = fwdKick.value }
                )
            }
        }
    }
}
