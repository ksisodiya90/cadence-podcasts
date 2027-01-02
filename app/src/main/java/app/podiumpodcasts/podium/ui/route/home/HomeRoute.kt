package app.podiumpodcasts.podium.ui.route.home

import androidx.compose.foundation.background
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import app.podiumpodcasts.podium.AppThemeMode
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeBundle
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeModel
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.component.common.buildVibrantShowPalette
import app.podiumpodcasts.podium.ui.component.layout.InfoLayout
import app.podiumpodcasts.podium.ui.component.layout.Section
import app.podiumpodcasts.podium.ui.component.layout.SectionCarousel
import app.podiumpodcasts.podium.ui.component.media.LocalFloatingMediaPlayerHeight
import app.podiumpodcasts.podium.ui.component.model.PodcastCard
import app.podiumpodcasts.podium.ui.component.model.SubscriptionCard
import app.podiumpodcasts.podium.ui.component.model.episode.PodcastEpisodeListItem
import app.podiumpodcasts.podium.ui.dialog.ShimmerAsyncImage
import app.podiumpodcasts.podium.ui.formatEpisodePlayTime
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.helper.PagerScaffold
import app.podiumpodcasts.podium.ui.theme.LocalIsDarkTheme
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel
import app.podiumpodcasts.podium.ui.vm.home.ContinuePlayingViewModel
import app.podiumpodcasts.podium.ui.vm.home.LocallyAvailableViewModel
import app.podiumpodcasts.podium.ui.vm.home.NewEpisodesViewModel
import app.podiumpodcasts.podium.ui.vm.home.SubscriptionsViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3AdaptiveApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun HomeRoute(
    onSettings: () -> Unit,

    onClickSubscriptions: () -> Unit,
    onClickContinuePlaying: () -> Unit,
    onClickNewEpisodes: () -> Unit,
    onClickLocallyAvailable: () -> Unit,

    onClickAddPodcast: () -> Unit,

    onClickDiscover: () -> Unit,

    onClickPodcast: (origin: String) -> Unit,
    onClickEpisode: (episode: PodcastEpisodeModel) -> Unit
) {
    val db = LocalDatabase.current
    val settingsRepository = LocalSettingsRepository.current
    val scope = rememberCoroutineScope()
    val isDarkTheme = LocalIsDarkTheme.current
    val lastThemeToggleMs = remember { androidx.compose.runtime.mutableLongStateOf(0L) }

    fun toggleLightDark() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastThemeToggleMs.longValue < 220L) return
        lastThemeToggleMs.longValue = now
        val nextMode = if (isDarkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK
        scope.launch {
            settingsRepository.appearance.setThemeMode(nextMode)
        }
    }

    val useAlternativeBranding by settingsRepository.appearance.useAlternativeBranding
        .collectAsState(false)
    val enableArtworkColors by settingsRepository.appearance.enableArtworkColors
        .collectAsState(true)

    val subscriptionsVm = viewModel { SubscriptionsViewModel(db) }
    val continuePlayingVm = viewModel { ContinuePlayingViewModel(db) }
    val newEpisodesVm = viewModel { NewEpisodesViewModel(db) }
    val locallyAvailableVm = viewModel { LocallyAvailableViewModel(db) }

    val subscriptionsPager = subscriptionsVm.subscriptions.collectAsLazyPagingItems()
    val continuePlayingPager = continuePlayingVm.continuePlaying.collectAsLazyPagingItems()
    val newEpisodesPager = newEpisodesVm.newEpisodes.collectAsLazyPagingItems()
    val locallyAvailablePager = locallyAvailableVm.locallyAvailable.collectAsLazyPagingItems()

    val loaded = remember { mutableStateOf(false) }
    LaunchedEffect(
        subscriptionsPager.loadState.isIdle,
        continuePlayingPager.loadState.isIdle,
        newEpisodesPager.loadState.isIdle,
        locallyAvailablePager.loadState.isIdle
    ) {
        if (!subscriptionsPager.loadState.isIdle) return@LaunchedEffect
        if (!continuePlayingPager.loadState.isIdle) return@LaunchedEffect
        if (!newEpisodesPager.loadState.isIdle) return@LaunchedEffect
        if (!locallyAvailablePager.loadState.isIdle) return@LaunchedEffect
        loaded.value = true
    }

    // Build up to 5 featured hero episodes (prioritizing Continue Playing, then New Episodes)
    val heroBundles = buildList<PodcastEpisodeBundle> {
        val seenIds = HashSet<String>()
        for (i in 0 until continuePlayingPager.itemCount.coerceAtMost(3)) {
            continuePlayingPager[i]?.toPodcastEpisodeBundle()?.let { bundle ->
                if (seenIds.add(bundle.episode.id)) add(bundle)
            }
        }
        for (i in 0 until newEpisodesPager.itemCount.coerceAtMost(5)) {
            if (size >= 5) break
            newEpisodesPager[i]?.let { bundle ->
                if (seenIds.add(bundle.episode.id)) add(bundle)
            }
        }
    }

    val hasHero = loaded.value && heroBundles.isNotEmpty()
    val listState = rememberLazyListState()

    // Dynamic status bar icon legibility over full-bleed dark/vibrant Hero artwork even in Light mode
    val view = androidx.compose.ui.platform.LocalView.current
    val leadHeroSeed = heroBundles.firstOrNull()?.episode?.imageSeedColor
    val heroOverlayVisible = hasHero && listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 260
    val leadHeroLightIcons = remember(leadHeroSeed, enableArtworkColors) {
        val palette = buildVibrantShowPalette(leadHeroSeed, enableArtworkColors)
        androidx.compose.ui.graphics.Color(palette.backdrop.value).let {
            // luminance <= 0.46 -> dark backdrop -> needs white status bar icons (isAppearanceLightStatusBars = false)
            (0.2126f * it.red + 0.7152f * it.green + 0.0722f * it.blue) > 0.46f
        }
    }
    androidx.compose.runtime.DisposableEffect(heroOverlayVisible, leadHeroLightIcons, isDarkTheme) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        if (controller != null) {
            controller.isAppearanceLightStatusBars = if (heroOverlayVisible) leadHeroLightIcons else !isDarkTheme
        }
        onDispose {
            if (controller != null) {
                controller.isAppearanceLightStatusBars = !isDarkTheme
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (!hasHero) {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        FilledIconButton(
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .bouncyClickable(onClick = onClickAddPodcast),
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            ),
                            onClick = onClickAddPodcast
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.common_action_add)
                            )
                        }
                    },
                    title = {
                        Text(
                            text = if (useAlternativeBranding) {
                                stringResource(R.string.app_name_alternative)
                            } else {
                                stringResource(R.string.app_name)
                            },
                            style = Typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    actions = {
                        FilledIconButton(
                            modifier = Modifier.bouncyClickable(onClick = ::toggleLightDark),
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            ),
                            onClick = ::toggleLightDark
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Toggle theme"
                            )
                        }
                        FilledIconButton(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .bouncyClickable(onClick = onSettings),
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            ),
                            onClick = onSettings
                        ) {
                            Icon(
                                Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.route_settings)
                            )
                        }
                    }
                )
            }
        }
    ) { inset ->
        Box(
            Modifier
                .padding(inset)
                .fillMaxSize()
        ) {
            PagerScaffold(
                subscriptionsPager,
                continuePlayingPager,
                newEpisodesPager,
                locallyAvailablePager,
                isEmpty = {
                    InfoLayout(
                        icon = Icons.Rounded.Podcasts,
                        title = { stringResource(R.string.route_home_empty_title) },
                        content = {
                            Text(
                                text = stringResource(R.string.route_home_empty_text),
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(28.dp))

                            Button(
                                modifier = Modifier.height(52.dp),
                                onClick = onClickDiscover
                            ) {
                                Icon(
                                    Icons.Rounded.Explore,
                                    contentDescription = stringResource(R.string.route_discover),
                                    modifier = Modifier.size(ButtonDefaults.IconSize),
                                )
                                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                Text(stringResource(R.string.route_discover))
                            }
                            androidx.compose.material3.TextButton(onClick = onClickAddPodcast) {
                                Text(stringResource(R.string.route_add_podcast))
                            }
                        }
                    )
                }
            ) {
                if (loaded.value) LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        bottom = LocalFloatingMediaPlayerHeight.current
                    ),
                    state = listState
                ) {
                    // Full-bleed Featured Hero Episode Carousel (matching Acquired / LEGO screenshot!)
                    if (heroBundles.isNotEmpty()) {
                        item(key = "HERO_CAROUSEL") {
                            HomeHeroEpisodeCarousel(
                                bundles = heroBundles,
                                enableArtworkColors = enableArtworkColors,
                                isDarkTheme = isDarkTheme,
                                onAddPodcast = onClickAddPodcast,
                                onToggleTheme = ::toggleLightDark,
                                onSettings = onSettings,
                                onOpenEpisode = onClickEpisode
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                    }

                    val heroLeadId = heroBundles.firstOrNull()?.episode?.id
                    val inlineContinuePlaying = buildList {
                        for (i in 0 until continuePlayingPager.itemCount) {
                            val item = continuePlayingPager[i] ?: continue
                            if (heroLeadId != null && item.episode.id == heroLeadId) continue
                            add(item)
                            if (size >= 8) break
                        }
                    }

                    if (inlineContinuePlaying.isNotEmpty()) item(
                        key = "CONTINUE_PLAYING"
                    ) {
                        Section(
                            modifier = Modifier.animateItem(),
                            title = stringResource(R.string.route_continue_playing),
                            badge = if (inlineContinuePlaying.size > 1) {
                                {
                                    Badge {
                                        Text(text = inlineContinuePlaying.size.toString())
                                    }
                                }
                            } else null,
                            onClickExpand = onClickContinuePlaying
                        ) {
                            androidx.compose.foundation.lazy.LazyRow(
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(
                                    count = inlineContinuePlaying.size,
                                    key = { idx -> "CP_${inlineContinuePlaying[idx].episode.id}" }
                                ) { idx ->
                                    val item = inlineContinuePlaying[idx]
                                    Box(modifier = Modifier.width(328.dp)) {
                                        PodcastEpisodeListItem(
                                            bundle = item.toPodcastEpisodeBundle(),
                                            index = 0,
                                            count = 1,
                                            onClick = { onClickEpisode(item.episode) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val inlineNewEpisodes = buildList {
                        val total = newEpisodesPager.itemCount.coerceAtMost(8)
                        for (i in 0 until total) {
                            val item = newEpisodesPager[i] ?: continue
                            if (item.episode.id != heroLeadId) {
                                add(item)
                                if (size == 4) break
                            }
                        }
                    }

                    if (inlineNewEpisodes.isNotEmpty()) item(
                        key = "NEW_EPISODES"
                    ) {
                        Section(
                            modifier = Modifier.animateItem(),
                            title = stringResource(R.string.route_new_episodes),
                            badge = {
                                Badge {
                                    Text(text = inlineNewEpisodes.size.toString())
                                }
                            },
                            onClickExpand = onClickNewEpisodes
                        ) {
                            val count = inlineNewEpisodes.size

                            Column(
                                Modifier.padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                inlineNewEpisodes.forEachIndexed { idx, item ->
                                    PodcastEpisodeListItem(
                                        bundle = item,
                                        index = idx,
                                        count = count,
                                        onClick = { onClickEpisode(item.episode) }
                                    )
                                }
                            }
                        }
                    }

                    if (subscriptionsPager.itemCount > 0) item(
                        key = "SUBSCRIPTIONS"
                    ) {
                        SectionCarousel(
                            modifier = Modifier.animateItem(),
                            title = stringResource(R.string.route_subscriptions),
                            onClickExpand = onClickSubscriptions
                        ) {
                            items(subscriptionsPager.itemCount) {
                                val bundle = subscriptionsPager[it] ?: return@items

                                SubscriptionCard(
                                    modifier = Modifier.animateItem().width(112.dp),
                                    bundle = bundle,
                                    onClick = { onClickPodcast(bundle.podcast.origin) }
                                )
                            }
                        }
                    }

                    item(key = "TRENDING_ON_HOME") {
                        val homeContext = LocalContext.current
                        val disableApple by settingsRepository.privacy.disableApplePodcastsApi.collectAsState(false)
                        val defaultCc = remember { app.podiumpodcasts.podium.utils.getCountryCode(homeContext) }
                        val countryCode by settingsRepository.behavior.getDiscoverCountryCode(defaultCc).collectAsState(defaultCc)
                        val trendingShows = remember {
                            mutableStateOf<List<app.podiumpodcasts.podium.api.model.PodcastPreviewModel>>(emptyList())
                        }

                        LaunchedEffect(countryCode, disableApple) {
                            val loaded: List<app.podiumpodcasts.podium.api.model.PodcastPreviewModel> =
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    if (!disableApple) {
                                        runCatching {
                                            app.podiumpodcasts.podium.api.apple.ApplePodcastClient()
                                                .topPodcasts.load(
                                                    countryCode = countryCode,
                                                    genre = app.podiumpodcasts.podium.ui.vm.discover.Topics.ALL.genre
                                                )
                                                .take(12)
                                        }.getOrDefault(emptyList())
                                    } else {
                                        emptyList()
                                    }
                                }
                            trendingShows.value = if (loaded.isNotEmpty()) {
                                loaded
                            } else {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    runCatching {
                                        app.podiumpodcasts.podium.api.directory.MultiSourceDirectoryRepository
                                            .loadChaptersAndCcSpotlight(app.podiumpodcasts.podium.api.directory.P20SubFilter.ALL)
                                            .take(12)
                                    }.getOrDefault(emptyList())
                                }
                            }
                        }

                        if (trendingShows.value.isNotEmpty()) {
                            Section(
                                modifier = Modifier.animateItem(),
                                title = "Trending podcasts",
                                onClickExpand = onClickDiscover
                            ) {
                                androidx.compose.foundation.lazy.LazyRow(
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(
                                        count = trendingShows.value.size,
                                        key = { idx -> "TREND_${trendingShows.value[idx].fetchUrl.ifBlank { idx.toString() }}" }
                                    ) { idx ->
                                        val show = trendingShows.value[idx]
                                        Box(modifier = Modifier.width(126.dp)) {
                                            app.podiumpodcasts.podium.ui.component.model.PodcastPreviewCard(
                                                podcast = show,
                                                onClick = { onClickPodcast(show.fetchUrl) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (locallyAvailablePager.itemCount > 0) item(
                        key = "LOCALLY_AVAILABLE"
                    ) {
                        SectionCarousel(
                            modifier = Modifier.animateItem(),
                            title = stringResource(R.string.route_locally_available),
                            onClickExpand = onClickLocallyAvailable
                        ) {
                            items(locallyAvailablePager.itemCount) {
                                val podcast = locallyAvailablePager[it] ?: return@items

                                PodcastCard(
                                    modifier = Modifier.animateItem().width(112.dp),
                                    podcast = podcast,
                                    onClick = { onClickPodcast(podcast.origin) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Uses the player's progress once it knows the duration (it reports 1 ms until then), else the saved position. */
internal fun heroProgress(live: Float?, playerDurationMs: Long, savedSeconds: Int, episodeSeconds: Int): Float = when {
    live != null && playerDurationMs > 1L -> live
    episodeSeconds > 0 -> savedSeconds.toFloat() / episodeSeconds
    else -> 0f
}.coerceIn(0f, 1f)

@Composable
private fun HeroProgressBar(progress: () -> Float, color: Color, trackColor: Color) {
    Box(Modifier.fillMaxWidth(0.74f).height(5.dp).clip(CircleShape).background(trackColor)) {
        Box(Modifier.fillMaxWidth(progress()).height(5.dp).clip(CircleShape).background(color))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HomeHeroEpisodeCarousel(
    bundles: List<PodcastEpisodeBundle>,
    enableArtworkColors: Boolean,
    isDarkTheme: Boolean,
    onAddPodcast: () -> Unit,
    onToggleTheme: () -> Unit,
    onSettings: () -> Unit,
    onOpenEpisode: (PodcastEpisodeModel) -> Unit
) {
    val context = LocalContext.current
    val playerVm = viewModel<MediaPlayerViewModel>()
    val pagerState = rememberPagerState(pageCount = { bundles.size })

    val heroShape = RoundedCornerShape(
        topStart = 0.dp,
        topEnd = 0.dp,
        bottomStart = 36.dp,
        bottomEnd = 36.dp
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val bundle = bundles[page]
            val episode = bundle.episode
            val palette = remember(episode.imageSeedColor, enableArtworkColors) {
                buildVibrantShowPalette(episode.imageSeedColor, enableArtworkColors)
            }
            val parsedDescription = remember(episode.description) {
                val cleaned = episode.description.trim()
                if (cleaned.isEmpty()) "" else runCatching {
                    AnnotatedString.fromHtml(cleaned.replace("\n", "<br>")).text
                }.getOrElse { cleaned }
            }

            val isCurrent = playerVm.metadataEpisodeId == episode.id
            val isPlayingThis = isCurrent && playerVm.isPlaying

            val savedSeconds = bundle.playState?.state ?: 0
            val liveProgress = if (isCurrent) playerVm.getProgressState() else null
            // Live progress changes 10 times a second: read it only through this lambda, so the
            // card recomposes when a label changes and not on every tick.
            val progress = {
                heroProgress(liveProgress?.value, playerVm.currentDuration, savedSeconds, episode.duration)
            }
            val inProgress by remember(liveProgress, savedSeconds, episode.duration) {
                derivedStateOf { progress().let { it > 0f && it < 1f } }
            }
            val timeLabel by remember(liveProgress, savedSeconds, episode.duration) {
                derivedStateOf {
                    formatEpisodePlayTime(
                        context = context,
                        duration = episode.duration,
                        state = (progress() * episode.duration).roundToInt()
                    )
                }
            }
            val actionLabel = stringResource(when {
                isPlayingThis -> R.string.common_action_pause
                inProgress -> R.string.home_continue_episode
                else -> R.string.common_action_play
            })

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.backdrop)
                    .padding(bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Full-bleed edge-to-edge top cover fading into show backdrop
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.60f)
                ) {
                    ShimmerAsyncImage(
                        modifier = Modifier.fillMaxSize(),
                        model = episode.imageUrl,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop
                    )

                    // Top scrim for clear legibility of overlay buttons over bright artwork
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(108.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.42f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    // Seamless vertical blend into solid show backdrop
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.45f)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Transparent,
                                        0.55f to palette.backdrop.copy(alpha = 0.72f),
                                        1.0f to palette.backdrop
                                    )
                                )
                            )
                    )
                }

                // Centered Show Name + Bold Episode Title + 2-Line Description
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (episode.podcastTitle.isNotBlank()) {
                        Text(
                            text = episode.podcastTitle,
                            style = Typography.labelLarge.copy(
                                color = palette.onBackdropMuted,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                    }

                    Text(
                        text = episode.title,
                        style = Typography.headlineSmall.copy(
                            color = palette.onBackdrop,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            lineHeight = 27.sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )

                    if (parsedDescription.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = parsedDescription,
                            style = Typography.bodySmall.copy(
                                color = palette.onBackdropMuted,
                                lineHeight = 18.sp
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    if (inProgress) {
                        HeroProgressBar(
                            progress = progress,
                            color = palette.transportCenterContainer,
                            trackColor = palette.onBackdrop.copy(alpha = 0.20f)
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .height(52.dp)
                                .bouncyClickable {
                                    if (!isCurrent) {
                                        playerVm.play(context, bundle)
                                    } else if (playerVm.isPlaying) {
                                        playerVm.pause()
                                    } else if (playerVm.canResumeCurrentEpisode) {
                                        playerVm.play()
                                    } else {
                                        playerVm.play(context, bundle)
                                    }
                                },
                            shape = CircleShape,
                            color = palette.transportCenterContainer,
                            contentColor = palette.transportCenterContent
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 22.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "$actionLabel · $timeLabel",
                                    style = Typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(52.dp)
                                .bouncyClickable { onOpenEpisode(episode) },
                            shape = CircleShape,
                            color = palette.darkChipContainer.copy(alpha = 0.28f),
                            contentColor = palette.onBackdrop
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreHoriz,
                                    contentDescription = stringResource(R.string.common_info),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fixed Top Overlaid Chrome with mathematically centered `1/N` pill
        val overlayPillBorder = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(44.dp)
                    .bouncyClickable(onClick = onAddPodcast),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.40f),
                contentColor = Color.White,
                border = overlayPillBorder
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.common_action_add),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            if (bundles.size > 1) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.42f),
                    contentColor = Color.White,
                    border = overlayPillBorder
                ) {
                    val pageLabel = stringResource(R.string.route_home_hero_page_indicator,
                        pagerState.currentPage + 1, bundles.size)
                    Row(
                        modifier = Modifier.semantics { contentDescription = pageLabel }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        repeat(bundles.size) { index ->
                            val active = index == pagerState.currentPage
                            val length by animateDpAsState(
                                if (active) 22.dp else 6.dp,
                                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                label = "featuredPage"
                            )
                            Box(Modifier.width(length.coerceAtLeast(4.dp)).height(6.dp)
                                .clip(CircleShape).background(Color.White.copy(alpha = if (active) 1f else 0.5f)))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .size(44.dp)
                        .bouncyClickable(onClick = onToggleTheme),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.40f),
                    contentColor = Color.White,
                    border = overlayPillBorder
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle Light/Dark theme",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(44.dp)
                        .bouncyClickable(onClick = onSettings),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.40f),
                    contentColor = Color.White,
                    border = overlayPillBorder
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.route_settings),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}