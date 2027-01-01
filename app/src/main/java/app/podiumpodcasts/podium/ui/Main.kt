package app.podiumpodcasts.podium.ui

import android.annotation.SuppressLint
import android.os.Parcelable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDragHandle
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.layout.PaneExpansionAnchor
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldPaneScope
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldRole
import androidx.compose.material3.adaptive.layout.rememberPaneExpansionState
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.ThreePaneScaffoldNavigator
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.material3.adaptive.navigationsuite.rememberNavigationSuiteScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import app.podiumpodcasts.podium.api.directory.DiscoverSource
import app.podiumpodcasts.podium.api.directory.P20SubFilter
import app.podiumpodcasts.podium.ui.component.common.SwitchableDynamicMaterialExpressiveTheme
import app.podiumpodcasts.podium.ui.component.media.BottomPlayingDockHeight
import app.podiumpodcasts.podium.ui.component.media.ExpandableMediaPlayerDock
import app.podiumpodcasts.podium.ui.component.media.LocalFloatingMediaPlayerHeight
import app.podiumpodcasts.podium.ui.component.media.LocalFloatingMediaPlayerShown
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.navigation.FloatingNavPillHeight
import app.podiumpodcasts.podium.ui.navigation.FloatingPillNavBar
import app.podiumpodcasts.podium.ui.navigation.Home
import app.podiumpodcasts.podium.ui.navigation.NavBarItems
import app.podiumpodcasts.podium.ui.navigation.NavBarScaffold
import app.podiumpodcasts.podium.ui.navigation.Navigation
import app.podiumpodcasts.podium.ui.navigation.PodiumNavKey
import app.podiumpodcasts.podium.ui.route.settings.SettingsPane
import app.podiumpodcasts.podium.ui.route.settings.SettingsPaneKey
import app.podiumpodcasts.podium.ui.view.model.PodcastDetailView
import app.podiumpodcasts.podium.ui.view.model.PodcastEpisodeDetailView
import app.podiumpodcasts.podium.ui.vm.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Serializable
@Parcelize
open class DetailPaneKey : Parcelable {
    @Serializable
    open class PodcastKey(
        val origin: String
    ) : DetailPaneKey()

    @Serializable
    class PodcastEpisodeKey(
        val episodeOrigin: String,
        val episodeId: String
    ) : PodcastKey(episodeOrigin)

    @Serializable
    class EpisodeKey(
        val episodeOrigin: String,
        val episodeId: String
    ) : DetailPaneKey()
}

val enterSpec = fadeIn(animationSpec = tween(160))
val exitSpec = fadeOut(animationSpec = tween(110))

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@OptIn(
    ExperimentalMaterial3AdaptiveApi::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class
)
@Composable
fun Main(
    deepLink: DeepLink?
) {
    val scope = rememberCoroutineScope()

    val db = LocalDatabase.current
    val vm = viewModel(key = "MAIN") {
        MainViewModel(
            db = db,
            defaultShowMediaPlayerBottomSheet = false
        )
    }

    val backStack = rememberNavBackStack(deepLink?.route ?: Home)
    val listDetailNavigator = rememberListDetailPaneScaffoldNavigator<DetailPaneKey>()

    val navigationScaffoldState = rememberNavigationSuiteScaffoldState()
    val navigationScaffoldLayoutType =
        NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfo())
    val isCompactBottomNav = navigationScaffoldLayoutType == NavigationSuiteType.NavigationBar

    // Continuous 0f (collapsed bottom playing pill dock) -> 1f (full-bleed Now Playing screen)
    val playerExpandProgress = remember { Animatable(0f) }
    val isPlayerDockVisible = remember { mutableStateOf(false) }

    // Deep-link filter when jumping from Chapters/Transcript empty states -> Discover
    var pendingDiscoverSource by remember { mutableStateOf<DiscoverSource?>(null) }
    var pendingDiscoverSubFilter by remember { mutableStateOf<P20SubFilter?>(null) }

    fun listDetailBack() {
        scope.launch {
            if (!listDetailNavigator.canNavigateBack(BackNavigationBehavior.PopUntilScaffoldValueChange)) return@launch
            listDetailNavigator.navigateBack(
                BackNavigationBehavior.PopUntilScaffoldValueChange
            )
        }
    }

    var searchFocusTrigger by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    fun selectTopLevelTab(item: NavBarItems) {
        val current = backStack.lastOrNull()
        if (current == item.navKey && item == NavBarItems.SEARCH) {
            searchFocusTrigger++
        } else if (current != item.navKey) {
            val existingIdx = backStack.indexOfLast { it == item.navKey }
            if (existingIdx >= 0) {
                while (backStack.size > existingIdx + 1) {
                    backStack.removeLastOrNull()
                }
            } else {
                while (backStack.size > 1) {
                    backStack.removeLastOrNull()
                }
                if (backStack.isEmpty()) {
                    backStack.add(Home)
                }
                if (backStack.lastOrNull() != item.navKey) {
                    backStack.add(item.navKey)
                }
            }
        }
        listDetailBack()
    }

    LaunchedEffect(Unit) {
        if (deepLink?.detailPaneKey != null)
            listDetailNavigator.navigateTo(ThreePaneScaffoldRole.Primary, deepLink.detailPaneKey)

        if (deepLink?.showMediaPlayerBottomSheet == true) {
            delay(450)
            playerExpandProgress.animateTo(
                1f,
                spring(dampingRatio = 0.78f, stiffness = 340f)
            )
        }
    }

    // Sync any legacy trigger on vm.showMediaPlayerBottomSheet into our continuous spring progress
    LaunchedEffect(vm.showMediaPlayerBottomSheet.value) {
        if (vm.showMediaPlayerBottomSheet.value) {
            vm.showMediaPlayerBottomSheet.value = false
            playerExpandProgress.animateTo(
                1f,
                spring(dampingRatio = 0.78f, stiffness = 340f)
            )
        }
    }

    val currentEntry = backStack.lastOrNull()
    val isDetailOpen = listDetailNavigator.scaffoldValue.primary != PaneAdaptedValue.Hidden

    LaunchedEffect(currentEntry) {
        if (currentEntry is PodiumNavKey) {
            vm.hideFloatingMediaPlayer.value = !currentEntry.showMediaPlayer
        }
    }

    val showFloatingNavPill = isCompactBottomNav &&
        (currentEntry as? PodiumNavKey)?.showNavBar == true &&
        !isDetailOpen

    val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // Main screen gracefully curves into the pitch-black bottom playing shelf when audio is active.
    // Critically damped (NoBouncy) + coerceAtLeast(0.dp) prevents negative padding / corner crash on Settings transition!
    val dockBottomReserve by animateDpAsState(
        targetValue = if (isPlayerDockVisible.value) {
            BottomPlayingDockHeight + navBarInsetBottom
        } else {
            0.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "dockBottomReserve"
    )

    val viewportBottomCorner by animateDpAsState(
        targetValue = if (isPlayerDockVisible.value) 34.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "viewportBottomCorner"
    )

    // Scroll clearance inside the viewport for the floating capsule nav pill (plus system bar when dock hidden)
    val contentBottomClearance by animateDpAsState(
        targetValue = when {
            showFloatingNavPill && isPlayerDockVisible.value -> FloatingNavPillHeight + 28.dp
            showFloatingNavPill -> FloatingNavPillHeight + navBarInsetBottom + 28.dp
            isPlayerDockVisible.value -> 16.dp
            else -> navBarInsetBottom + 16.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "contentBottomClearance"
    )

    val expand = playerExpandProgress.value.coerceIn(0f, 1f)
    val topCorner = (28f * expand).dp.coerceAtLeast(0.dp)
    val safeBottomCorner = viewportBottomCorner.coerceAtLeast(0.dp)
    val safeDockReserve = dockBottomReserve.coerceAtLeast(0.dp)
    val viewportShape = RoundedCornerShape(
        topStart = topCorner,
        topEnd = topCorner,
        bottomStart = safeBottomCorner,
        bottomEnd = safeBottomCorner
    )

    val stageBg by androidx.compose.animation.animateColorAsState(
        targetValue = if (isPlayerDockVisible.value) {
            Color(0xFF050508)
        } else {
            MaterialTheme.colorScheme.background
        },
        animationSpec = tween(260),
        label = "stageBackground"
    )

    NavBarScaffold(
        layoutType = navigationScaffoldLayoutType,
        state = navigationScaffoldState,
        onClickItem = ::selectTopLevelTab,
        currentNavKey = { backStack.last() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(stageBg)
        ) {
            // Main App Content Viewport (smoothly scales back as you swipe up into the Playing page!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = safeDockReserve)
                    .graphicsLayer {
                        val scale = 1f - (0.055f * expand)
                        scaleX = scale
                        scaleY = scale
                        translationY = 10.dp.toPx() * expand
                    }
                    .clip(viewportShape)
            ) {
                CompositionLocalProvider(
                    LocalFloatingMediaPlayerHeight provides contentBottomClearance,
                    LocalFloatingMediaPlayerShown provides (showFloatingNavPill || isPlayerDockVisible.value)
                ) {
                    NavigableListDetailPaneScaffold(
                        defaultBackBehavior = BackNavigationBehavior.PopLatest,
                        navigator = listDetailNavigator,
                        listPane = {
                            AnimatedPane(
                                enterTransition = enterSpec,
                                exitTransition = exitSpec
                            ) {
                                Navigation(
                                    backStack = backStack,

                                    onOpenPane = {
                                        scope.launch {
                                            listDetailNavigator.navigateTo(
                                                pane = ThreePaneScaffoldRole.Primary,
                                                contentKey = it
                                            )
                                        }
                                    },
                                    onClosePane = {
                                        if (listDetailNavigator.canNavigateBack(BackNavigationBehavior.PopUntilScaffoldValueChange)) {
                                            scope.launch {
                                                listDetailNavigator.navigateBack(
                                                    BackNavigationBehavior.PopUntilScaffoldValueChange
                                                )
                                            }
                                        }
                                    },

                                    onBack = {
                                        if (listDetailNavigator.canNavigateBack(BackNavigationBehavior.PopUntilScaffoldValueChange)) {
                                            listDetailBack()
                                        } else {
                                            backStack.removeLastOrNull()
                                        }
                                    },

                                    discoverInitialSource = pendingDiscoverSource,
                                    discoverInitialSubFilter = pendingDiscoverSubFilter,
                                    searchFocusTrigger = searchFocusTrigger,

                                    onClickPodcast = { origin ->
                                        scope.launch {
                                            listDetailNavigator.navigateTo(
                                                pane = ThreePaneScaffoldRole.Primary,
                                                contentKey = DetailPaneKey.PodcastKey(
                                                    origin = origin
                                                )
                                            )
                                        }
                                    },
                                    onClickEpisode = { episode ->
                                        scope.launch {
                                            listDetailNavigator.navigateTo(
                                                pane = ThreePaneScaffoldRole.Primary,
                                                contentKey = DetailPaneKey.EpisodeKey(
                                                    episodeOrigin = episode.origin,
                                                    episodeId = episode.id
                                                )
                                            )
                                        }
                                    }
                                )
                            }
                        },
                        detailPane = {
                            DetailPane(
                                vm = vm,
                                scaffoldNavigator = listDetailNavigator,
                                backStack = backStack
                            )
                        },
                        paneExpansionState = rememberPaneExpansionState(
                            keyProvider = listDetailNavigator.scaffoldValue,
                            anchors = listOf(
                                PaneExpansionAnchor.Proportion(0f),
                                PaneExpansionAnchor.Proportion(0.3f),
                                PaneExpansionAnchor.Proportion(0.5f),
                                PaneExpansionAnchor.Proportion(0.7f),
                            )
                        ),
                        paneExpansionDragHandle = { state ->
                            val interactionSource = remember { MutableInteractionSource() }
                            VerticalDragHandle(
                                modifier = Modifier.paneExpansionDraggable(
                                    state,
                                    LocalMinimumInteractiveComponentSize.current,
                                    interactionSource
                                ),
                                interactionSource = interactionSource
                            )
                        }
                    )
                }

                // Soft bottom fade scrim behind FloatingPillNavBar so scrolled cards never ghost through
                if (showFloatingNavPill) {
                    val scrimBg = MaterialTheme.colorScheme.background
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(if (isPlayerDockVisible.value) 92.dp else 92.dp + navBarInsetBottom)
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Transparent,
                                        0.55f to scrimBg.copy(alpha = 0.84f),
                                        1.0f to scrimBg
                                    )
                                )
                            )
                    )
                }

                // Floating Bouncy Capsule Nav Pill perched cleanly above the bottom fade scrim
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = if (isPlayerDockVisible.value) 10.dp else navBarInsetBottom + 10.dp
                        )
                ) {
                    AnimatedVisibility(
                        visible = showFloatingNavPill,
                        enter = fadeIn(tween(180)) + slideInVertically(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) { it / 2 },
                        exit = fadeOut(tween(130)) + slideOutVertically { it / 2 }
                    ) {
                        FloatingPillNavBar(
                            currentNavKey = backStack.last(),
                            onClickItem = ::selectTopLevelTab
                        )
                    }
                }
            }

            // Continuous Gesture-Driven Bottom Playing Pill Dock <-> Full-Screen Playing Page
            ExpandableMediaPlayerDock(
                expandProgress = playerExpandProgress,
                hide = vm.hideFloatingMediaPlayer.value,
                onVisibleChanged = { visible ->
                    isPlayerDockVisible.value = visible
                },
                onOpenEpisode = { origin, id ->
                    scope.launch {
                        listDetailNavigator.navigateTo(
                            pane = ThreePaneScaffoldRole.Primary,
                            contentKey = DetailPaneKey.EpisodeKey(
                                episodeOrigin = origin,
                                episodeId = id
                            )
                        )
                    }
                },
                onBrowseDiscover = { source, subFilter ->
                    pendingDiscoverSource = source
                    pendingDiscoverSubFilter = subFilter
                    selectTopLevelTab(NavBarItems.DISCOVER)
                }
            )
        }
    }
}

@OptIn(
    ExperimentalMaterial3AdaptiveApi::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class
)
@Composable
private fun ThreePaneScaffoldPaneScope.DetailPane(
    vm: MainViewModel,
    scaffoldNavigator: ThreePaneScaffoldNavigator<DetailPaneKey>,
    backStack: NavBackStack<NavKey>
) {
    val settingsRepository = LocalSettingsRepository.current

    val enableArtworkColors = settingsRepository.appearance.enableArtworkColors
        .collectAsState(true)

    val scope = rememberCoroutineScope()

    scaffoldNavigator.currentDestination?.contentKey?.let { contentKey ->
        when (contentKey) {
            is SettingsPaneKey -> {
                AnimatedPane(
                    enterTransition = enterSpec,
                    exitTransition = exitSpec
                ) {
                    SettingsPane(
                        showBackButton = scaffoldNavigator.scaffoldValue.secondary == PaneAdaptedValue.Hidden,

                        contentKey = contentKey,
                        backStack = backStack,
                        onClose = {
                            scope.launch {
                                scaffoldNavigator.navigateBack(BackNavigationBehavior.PopUntilScaffoldValueChange)
                            }
                        }
                    )
                }
            }

            is DetailPaneKey.PodcastKey -> {
                val podcast = vm.fetchPodcast(contentKey.origin)
                    .collectAsState(null)

                podcast.value?.let { podcast ->
                    AnimatedPane(
                        enterTransition = enterSpec,
                        exitTransition = exitSpec
                    ) {
                        SwitchableDynamicMaterialExpressiveTheme(
                            enable = enableArtworkColors.value,
                            seedColor = Color(podcast.imageSeedColor)
                        ) {
                            val displayBundle = remember { mutableStateOf(false) }
                            val episodeId = remember { mutableStateOf<String?>(null) }

                            val bundle = episodeId.value?.let {
                                vm.fetchEpisode(it)
                                    .collectAsState(null)
                            }

                            LaunchedEffect(contentKey, bundle?.value) {
                                if (contentKey is DetailPaneKey.PodcastEpisodeKey)
                                    episodeId.value = contentKey.episodeId

                                displayBundle.value = bundle?.value != null
                                        && contentKey is DetailPaneKey.PodcastEpisodeKey
                            }

                            AnimatedContent(
                                targetState = displayBundle.value
                            ) { isBundle ->
                                when (isBundle) {
                                    false -> PodcastDetailView(
                                        podcast = podcast,
                                        onBack = {
                                            scope.launch {
                                                scaffoldNavigator.navigateBack(
                                                    backNavigationBehavior = BackNavigationBehavior.PopLatest
                                                )
                                            }
                                        },
                                        onClickEpisode = { episode ->
                                            scope.launch {
                                                scaffoldNavigator.navigateTo(
                                                    pane = ThreePaneScaffoldRole.Primary,
                                                    contentKey = DetailPaneKey.PodcastEpisodeKey(
                                                        episodeOrigin = podcast.origin,
                                                        episodeId = episode.id
                                                    )
                                                )
                                            }
                                        }
                                    )

                                    true -> PodcastEpisodeDetailView(
                                        bundle = bundle!!.value!!,
                                        parent = podcast,
                                        onBack = {
                                            scope.launch {
                                                scaffoldNavigator.navigateBack(
                                                    backNavigationBehavior = BackNavigationBehavior.PopLatest
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            is DetailPaneKey.EpisodeKey -> {
                val bundle = vm.fetchEpisode(contentKey.episodeId)
                    .collectAsState(null)

                val podcast = vm.fetchPodcast(contentKey.episodeOrigin)
                    .collectAsState(null)

                bundle.value?.let { bundle ->
                    AnimatedPane(
                        enterTransition = enterSpec,
                        exitTransition = exitSpec
                    ) {
                        SwitchableDynamicMaterialExpressiveTheme(
                            enable = enableArtworkColors.value,
                            seedColor = Color(bundle.episode.imageSeedColor)
                        ) {
                            PodcastEpisodeDetailView(
                                bundle = bundle,
                                parent = podcast.value,
                                showParentLink = true,
                                onShowParent = {
                                    scope.launch {
                                        scaffoldNavigator.navigateTo(
                                            pane = ThreePaneScaffoldRole.Primary,
                                            contentKey = DetailPaneKey.PodcastKey(
                                                origin = contentKey.episodeOrigin
                                            )
                                        )
                                    }
                                },
                                onBack = {
                                    scope.launch {
                                        scaffoldNavigator.navigateBack(
                                            backNavigationBehavior = BackNavigationBehavior.PopLatest
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}