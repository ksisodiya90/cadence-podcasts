package app.podiumpodcasts.podium.ui.view.model

import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileDownloadDone
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import app.podiumpodcasts.podium.AppActivity
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.dao.PodcastEpisodesFilter
import app.podiumpodcasts.podium.api.db.dao.PodcastEpisodesOrder
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeBundle
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeModel
import app.podiumpodcasts.podium.api.db.model.PodcastModel
import app.podiumpodcasts.podium.api.db.model.SystemLists
import app.podiumpodcasts.podium.ui.component.DetailsList
import app.podiumpodcasts.podium.ui.component.DetailsListItemModel
import app.podiumpodcasts.podium.ui.component.PodiumSnackbarHost
import app.podiumpodcasts.podium.ui.component.common.VibrantShowPalette
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.component.common.buildVibrantShowPalette
import app.podiumpodcasts.podium.ui.component.common.swipeable.SwipeableItem
import app.podiumpodcasts.podium.ui.component.common.swipeable.SwipeableItemActionResult
import app.podiumpodcasts.podium.ui.component.common.swipeable.SwipeableItemActions
import app.podiumpodcasts.podium.ui.component.layout.InfoLayout
import app.podiumpodcasts.podium.ui.component.media.FloatingMediaPlayerSpacer
import app.podiumpodcasts.podium.ui.component.model.podcast.PodcastSearchFilterOrderBar
import app.podiumpodcasts.podium.ui.dialog.DeleteConfirmationDialog
import app.podiumpodcasts.podium.ui.dialog.ShimmerAsyncImage
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.PodcastSettingsBottomSheet
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.SaveToListBottomSheet
import app.podiumpodcasts.podium.ui.formatEpisodePlayTime
import app.podiumpodcasts.podium.ui.formatFileSize
import app.podiumpodcasts.podium.ui.formatPubDate
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel
import app.podiumpodcasts.podium.ui.vm.PodcastDetailViewModel
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

enum class Destinations(
    val index: Int,
    @StringRes val label: Int,
    val icon: ImageVector
) {
    EPISODES(0, R.string.common_episodes, Icons.AutoMirrored.Filled.QueueMusic),
    INFO(1, R.string.common_info, Icons.Default.Info)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PodcastDetailView(
    podcast: PodcastModel,
    onBack: () -> Unit,
    onClickEpisode: (episode: PodcastEpisodeModel) -> Unit
) {
    val scope = rememberCoroutineScope()
    val db = LocalDatabase.current
    val settingsRepository = LocalSettingsRepository.current
    val activity = LocalActivity.current as AppActivity

    val enableArtworkColors by settingsRepository.appearance.enableArtworkColors.collectAsState(true)
    val palette = remember(podcast.imageSeedColor, enableArtworkColors) {
        buildVibrantShowPalette(podcast.imageSeedColor, enableArtworkColors)
    }

    val vm = viewModel(key = podcast.origin) {
        PodcastDetailViewModel(db, podcast)
    }

    val subscription = vm.subscription.collectAsState(null)
    val episodePager = vm.episodePager.collectAsLazyPagingItems()
    val isFavorite by db.listItems().isFavorite(podcast.origin).collectAsState(false)

    val isSubscribed = subscription.value != null
    val enableNotifications = subscription.value?.enableNotifications == true
    val enableAutoDownload = subscription.value?.enableAutoDownload == true

    var showSearchBar by remember { mutableStateOf(false) }
    var showSaveToListSheet by remember { mutableStateOf(false) }

    val showScrollUpButton by remember {
        derivedStateOf { vm.lazyListState.firstVisibleItemIndex > 7 && vm.selectedDestination == Destinations.EPISODES }
    }

    val parsedShortDescription = remember(podcast.description) {
        val cleaned = podcast.description.trim()
        if (cleaned.isEmpty()) "" else runCatching {
            AnnotatedString.fromHtml(cleaned.replace("\n", "<br>")).text
        }.getOrElse { cleaned }
    }

    fun togglePodcastFavorite() {
        scope.launch {
            if (isFavorite) {
                runCatching {
                    val item = db.listItems().get(
                        listId = SystemLists.FAVORITES.id,
                        contentId = podcast.origin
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
                    contentId = podcast.origin,
                    isPodcast = true,
                    position = position
                )
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = vm.isRefreshing,
        onRefresh = { vm.updatePodcast(activity, podcast) }
    ) {
        BoxWithConstraints {
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { PodiumSnackbarHost(vm.snackbarHostState) },
                floatingActionButton = {
                    AnimatedVisibility(
                        visible = showScrollUpButton,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        FloatingActionButton(
                            containerColor = palette.pillContainer,
                            contentColor = palette.pillContent,
                            onClick = {
                                scope.launch { vm.lazyListState.animateScrollToItem(0) }
                            }
                        ) {
                            Icon(
                                Icons.Rounded.KeyboardArrowUp,
                                stringResource(R.string.common_action_scroll_to_top)
                            )
                        }
                    }
                },
                containerColor = palette.backdrop,
                contentColor = palette.onBackdrop
            ) { inset ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inset)
                        .background(palette.backdrop)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = if (episodePager.itemCount != 0) vm.lazyListState else rememberLazyListState()
                    ) {
                        // 1. Full-bleed Edge-to-Edge Hero Show Artwork blending seamlessly into show backdrop
                        item(key = "HERO_ART") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.96f)
                            ) {
                                ShimmerAsyncImage(
                                    modifier = Modifier.fillMaxSize(),
                                    model = podcast.imageUrl,
                                    contentDescription = podcast.fetchTitle(),
                                    onState = {
                                        if (podcast.imageSeedColor != 0) return@ShimmerAsyncImage
                                        if (it is AsyncImagePainter.State.Success) {
                                            vm.updateImageSeedColor(activity, it.result.image)
                                        }
                                    },
                                    contentScale = ContentScale.Crop
                                )

                                // Top subtle readability gradient for overlay pills
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(104.dp)
                                        .align(Alignment.TopCenter)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color.Black.copy(alpha = 0.28f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )

                                // Seamless vertical blend into vibrant show color
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(0.52f)
                                        .align(Alignment.BottomCenter)
                                        .background(
                                            Brush.verticalGradient(
                                                colorStops = arrayOf(
                                                    0.0f to Color.Transparent,
                                                    0.48f to palette.backdrop.copy(alpha = 0.65f),
                                                    0.82f to palette.backdrop.copy(alpha = 0.95f),
                                                    1.0f to palette.backdrop
                                                )
                                            )
                                        )
                                )

                                // Centered Show Title & Author anchored gently at the bottom of the artwork fade
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 24.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = podcast.fetchTitle(),
                                        style = Typography.headlineMedium.copy(
                                            color = palette.onBackdrop,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 26.sp,
                                            lineHeight = 30.sp
                                        ),
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (podcast.author.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = podcast.author,
                                            style = Typography.titleSmall.copy(
                                                color = palette.onBackdropMuted,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Signature Connected 4-Button Show Action Bar ([✓] [🔔] [⚙] [♥]) matching Scamtown screenshot!
                        item(key = "CONNECTED_ACTIONS") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ConnectedShowActionButton(
                                        icon = if (isSubscribed) Icons.Rounded.Check else Icons.Rounded.Add,
                                        contentDescription = stringResource(
                                            if (isSubscribed) R.string.common_action_unsubscribe else R.string.common_action_subscribe
                                        ),
                                        shape = RoundedCornerShape(
                                            topStart = 24.dp, bottomStart = 24.dp,
                                            topEnd = 6.dp, bottomEnd = 6.dp
                                        ),
                                        active = isSubscribed,
                                        palette = palette,
                                        onClick = {
                                            if (isSubscribed) vm.unsubscribe() else vm.subscribe()
                                        }
                                    )

                                    ConnectedShowActionButton(
                                        icon = if (enableNotifications) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                        contentDescription = "Notifications",
                                        shape = RoundedCornerShape(6.dp),
                                        active = enableNotifications,
                                        palette = palette,
                                        onClick = {
                                            if (!isSubscribed) {
                                                vm.subscribe()
                                            } else if (enableNotifications) {
                                                vm.disableNotifications()
                                            } else {
                                                vm.enableNotifications()
                                            }
                                        }
                                    )

                                    ConnectedShowActionButton(
                                        icon = if (enableAutoDownload) Icons.Rounded.FileDownloadDone else Icons.Rounded.Settings,
                                        contentDescription = stringResource(R.string.route_podcast_settings),
                                        shape = RoundedCornerShape(6.dp),
                                        active = enableAutoDownload,
                                        palette = palette,
                                        onClick = { vm.showSettingsBottomSheet.value = true }
                                    )

                                    ConnectedShowActionButton(
                                        icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = stringResource(R.string.common_action_add_to_favorites),
                                        shape = RoundedCornerShape(
                                            topStart = 6.dp, bottomStart = 6.dp,
                                            topEnd = 24.dp, bottomEnd = 24.dp
                                        ),
                                        active = isFavorite,
                                        palette = palette,
                                        onClick = ::togglePodcastFavorite
                                    )
                                }

                                if (parsedShortDescription.isNotBlank()) {
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = parsedShortDescription,
                                        style = Typography.bodySmall.copy(
                                            color = palette.onBackdrop.copy(alpha = 0.88f),
                                            lineHeight = 19.sp
                                        ),
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .padding(horizontal = 8.dp)
                                            .bouncyClickable(pressedScale = 0.98f) {
                                                vm.selectedDestination = if (vm.selectedDestination == Destinations.EPISODES) {
                                                    Destinations.INFO
                                                } else {
                                                    Destinations.EPISODES
                                                }
                                            }
                                    )
                                }

                                val metaLine = buildList {
                                    if (podcast.languageCode.isNotBlank()) add(podcast.languageCode.uppercase())
                                    if (episodePager.itemCount > 0) add("${episodePager.itemCount} episodes")
                                }.joinToString(" · ")

                                if (metaLine.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = metaLine,
                                        style = Typography.labelSmall.copy(
                                            color = palette.onBackdropMuted,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        // 3. Signature Pill Filter Chips Row: [Search] [Episodes] [In progress] [Liked] [Completed] [Info]
                        item(key = "FILTER_PILLS") {
                            val activeFilters = vm.searchFilterOrderBarState.filter
                            val isEpisodesAll = vm.selectedDestination == Destinations.EPISODES && activeFilters.isEmpty()

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Search Toggle Circle
                                Surface(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .bouncyClickable {
                                            vm.selectedDestination = Destinations.EPISODES
                                            showSearchBar = !showSearchBar
                                        },
                                    shape = CircleShape,
                                    color = if (showSearchBar) palette.darkChipContainer else palette.darkChipContainer.copy(alpha = 0.35f),
                                    contentColor = palette.onBackdrop
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = stringResource(R.string.common_search),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }

                                ShowFilterPill(
                                    label = "Episodes",
                                    selected = isEpisodesAll,
                                    palette = palette,
                                    onClick = {
                                        vm.selectedDestination = Destinations.EPISODES
                                        vm.searchFilterOrderBarState.filter.clear()
                                        vm.searchFilterOrderBarState.negativeFilter.clear()
                                    }
                                )

                                ShowFilterPill(
                                    label = "In progress",
                                    selected = vm.selectedDestination == Destinations.EPISODES && PodcastEpisodesFilter.PAUSED in activeFilters,
                                    palette = palette,
                                    onClick = {
                                        vm.selectedDestination = Destinations.EPISODES
                                        vm.searchFilterOrderBarState.filter.clear()
                                        vm.searchFilterOrderBarState.filter.add(PodcastEpisodesFilter.PAUSED)
                                    }
                                )

                                ShowFilterPill(
                                    label = "Liked",
                                    selected = vm.selectedDestination == Destinations.EPISODES && PodcastEpisodesFilter.FAVORITE in activeFilters,
                                    palette = palette,
                                    onClick = {
                                        vm.selectedDestination = Destinations.EPISODES
                                        vm.searchFilterOrderBarState.filter.clear()
                                        vm.searchFilterOrderBarState.filter.add(PodcastEpisodesFilter.FAVORITE)
                                    }
                                )

                                ShowFilterPill(
                                    label = "Completed",
                                    selected = vm.selectedDestination == Destinations.EPISODES && PodcastEpisodesFilter.PLAYED in activeFilters,
                                    palette = palette,
                                    onClick = {
                                        vm.selectedDestination = Destinations.EPISODES
                                        vm.searchFilterOrderBarState.filter.clear()
                                        vm.searchFilterOrderBarState.filter.add(PodcastEpisodesFilter.PLAYED)
                                    }
                                )

                                ShowFilterPill(
                                    label = "Downloaded",
                                    selected = vm.selectedDestination == Destinations.EPISODES && PodcastEpisodesFilter.DOWNLOADED in activeFilters,
                                    palette = palette,
                                    onClick = {
                                        vm.selectedDestination = Destinations.EPISODES
                                        vm.searchFilterOrderBarState.filter.clear()
                                        vm.searchFilterOrderBarState.filter.add(PodcastEpisodesFilter.DOWNLOADED)
                                    }
                                )

                                ShowFilterPill(
                                    label = "Info",
                                    selected = vm.selectedDestination == Destinations.INFO,
                                    palette = palette,
                                    onClick = { vm.selectedDestination = Destinations.INFO }
                                )
                            }
                        }

                        // Optional Collapsible Search / Advanced Filter Bar
                        item(key = "SEARCH_BAR") {
                            AnimatedVisibility(
                                visible = showSearchBar && vm.selectedDestination == Destinations.EPISODES,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                PodcastSearchFilterOrderBar(
                                    Modifier
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                        .fillMaxWidth(),
                                    state = vm.searchFilterOrderBarState
                                )
                            }
                        }

                        if (vm.selectedDestination == Destinations.INFO) {
                            podcastDetailViewInfoDestination(
                                podcast = podcast,
                                palette = palette,
                                onSaveToFolder = { showSaveToListSheet = true },
                                onDelete = { vm.showDeleteDialog.value = true }
                            )
                        } else {
                            podcastDetailViewEpisodesDestination(
                                vm = vm,
                                scope = scope,
                                palette = palette,
                                episodePager = episodePager,
                                onClickEpisode = onClickEpisode
                            )
                        }

                        item(key = "DETAIL_BOTTOM_SPACER") {
                            FloatingMediaPlayerSpacer(16.dp)
                        }
                    }

                    // Fixed Top Overlaid Pill Bar matching Scamtown screenshot: [<] ... [Folder | Sort] [⋯]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(40.dp)
                                .bouncyClickable(onClick = onBack),
                            shape = CircleShape,
                            color = palette.pillContainer.copy(alpha = 0.90f),
                            contentColor = palette.pillContent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.common_action_back),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Connected pill cluster for Folder + Sort toggle
                            Surface(
                                shape = CircleShape,
                                color = palette.pillContainer.copy(alpha = 0.90f),
                                contentColor = palette.pillContent
                            ) {
                                Row(
                                    modifier = Modifier.height(40.dp).padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .bouncyClickable { showSaveToListSheet = true },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.BookmarkAdd,
                                            contentDescription = stringResource(R.string.common_action_save),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .bouncyClickable {
                                                vm.searchFilterOrderBarState.order.value =
                                                    if (vm.searchFilterOrderBarState.order.value == PodcastEpisodesOrder.DESCENDING) {
                                                        PodcastEpisodesOrder.ASCENDING
                                                    } else {
                                                        PodcastEpisodesOrder.DESCENDING
                                                    }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                                            contentDescription = stringResource(R.string.common_order_by),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .size(40.dp)
                                    .bouncyClickable { vm.showSettingsBottomSheet.value = true },
                                shape = CircleShape,
                                color = palette.pillContainer.copy(alpha = 0.90f),
                                contentColor = palette.pillContent
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreHoriz,
                                        contentDescription = stringResource(R.string.route_podcast_settings),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (vm.showSettingsBottomSheet.value) PodcastSettingsBottomSheet(
        onDismiss = { vm.showSettingsBottomSheet.value = false },
        podcast = podcast
    )

    if (showSaveToListSheet) SaveToListBottomSheet(
        contentId = podcast.origin,
        isPodcast = true,
        onDismiss = { showSaveToListSheet = false }
    )

    if (vm.showDeleteDialog.value) DeleteConfirmationDialog(
        onDismiss = { vm.showDeleteDialog.value = false },
        itemName = podcast.fetchTitle(),
        additionalText = stringResource(R.string.dialog_delete_confirmation_podcast),
        onConfirm = {
            vm.deletePodcast()
            onBack()
        }
    )
}

@Composable
private fun ConnectedShowActionButton(
    icon: ImageVector,
    contentDescription: String,
    shape: Shape,
    active: Boolean,
    palette: VibrantShowPalette,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (active) palette.pillActiveContainer else palette.pillContainer.copy(alpha = 0.88f),
        label = "showActionBg"
    )
    val fg by animateColorAsState(
        targetValue = if (active) palette.pillActiveContent else palette.pillContent,
        label = "showActionFg"
    )

    Surface(
        modifier = Modifier
            .size(width = 58.dp, height = 48.dp)
            .bouncyClickable(onClick = onClick),
        shape = shape,
        color = bg,
        contentColor = fg
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun ShowFilterPill(
    label: String,
    selected: Boolean,
    palette: VibrantShowPalette,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) palette.darkChipContainer else palette.pillContainer,
        label = "filterChipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) palette.darkChipContent else palette.pillContent,
        label = "filterChipFg"
    )

    Surface(
        modifier = Modifier
            .height(40.dp)
            .bouncyClickable(onClick = onClick),
        shape = CircleShape,
        color = bg,
        contentColor = fg
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = Typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                ),
                color = fg,
                maxLines = 1
            )
        }
    }
}

/**
 * Compact episode row matching the Scamtown screenshot (`What the Puck? | 11`):
 * Left rounded art · Middle title + duration/date · Right connected 2-piece pill (`[ ▶ ] [ ⋮ ]`)
 */
@Composable
private fun ImmersiveShowEpisodeRow(
    bundle: PodcastEpisodeBundle,
    palette: VibrantShowPalette,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val playerVm = viewModel<MediaPlayerViewModel>()
    val episode = bundle.episode
    val isCurrent = playerVm.metadataEpisodeId == episode.id
    val isPlayingThis = isCurrent && playerVm.isPlaying

    val meta = remember(episode.duration, episode.pubDate, bundle.playState?.state) {
        val dur = formatEpisodePlayTime(context, episode.duration, bundle.playState?.state ?: 0)
        val date = formatPubDate(context, episode.pubDate)
        "$dur · $date"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .bouncyClickable(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AsyncImage(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp)),
            model = episode.imageUrl,
            contentScale = ContentScale.Crop,
            contentDescription = episode.title
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = episode.title,
                style = Typography.titleSmall.copy(
                    color = palette.onBackdrop,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    lineHeight = 20.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = meta,
                style = Typography.labelSmall.copy(
                    color = palette.onBackdropMuted,
                    fontSize = 12.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Connected 2-Piece Pill: Dark [ ▶ ] + Light Pastel [ ⋮ ] matching Screenshot 4!
        Row(
            modifier = Modifier.height(40.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val playShape = RoundedCornerShape(
                topStart = 20.dp, bottomStart = 20.dp,
                topEnd = 6.dp, bottomEnd = 6.dp
            )
            Surface(
                modifier = Modifier
                    .width(44.dp)
                    .fillMaxHeight()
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
                shape = playShape,
                color = palette.darkChipContainer,
                contentColor = palette.darkChipContent
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlayingThis) R.string.common_action_pause else R.string.common_action_play
                        ),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            val moreShape = RoundedCornerShape(
                topStart = 6.dp, bottomStart = 6.dp,
                topEnd = 20.dp, bottomEnd = 20.dp
            )
            Surface(
                modifier = Modifier
                    .width(42.dp)
                    .fillMaxHeight()
                    .bouncyClickable(onClick = onClick),
                shape = moreShape,
                color = palette.pillContainer,
                contentColor = palette.pillContent
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.common_info),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun LazyListScope.podcastDetailViewEpisodesDestination(
    vm: PodcastDetailViewModel,
    scope: CoroutineScope,
    palette: VibrantShowPalette,
    episodePager: LazyPagingItems<PodcastEpisodeBundle>,
    onClickEpisode: (episode: PodcastEpisodeModel) -> Unit
) {
    item(key = "EPISODE_COUNT_HEADER") {
        if (episodePager.itemCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${episodePager.itemCount} episodes",
                    style = Typography.titleSmall.copy(
                        color = palette.onBackdrop,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }

    item(key = "EMPTY_EPISODES") {
        val isSearchFilterOrderBarStateDefault by vm.searchFilterOrderBarState.isDefault()

        if (episodePager.itemCount == 0 && episodePager.loadState.isIdle) InfoLayout(
            modifier = Modifier
                .heightIn(min = 200.dp)
                .animateItem(),
            icon = if (isSearchFilterOrderBarStateDefault) Icons.Rounded.Inbox else Icons.Rounded.SearchOff,
            title = {
                if (isSearchFilterOrderBarStateDefault) {
                    stringResource(R.string.route_podcast_empty_title)
                } else {
                    stringResource(R.string.route_podcast_search_empty_title)
                }
            },
        ) {
            Text(
                text = if (isSearchFilterOrderBarStateDefault) {
                    stringResource(R.string.route_podcast_empty_text)
                } else {
                    stringResource(R.string.route_podcast_search_empty_text)
                },
                textAlign = TextAlign.Center,
                color = palette.onBackdropMuted
            )
        }
    }

    items(
        count = episodePager.itemCount,
        key = episodePager.itemKey { "EPISODE:${it.episode.id}" }
    ) {
        episodePager[it]?.let { episodeBundle ->
            val markedAsPlayed = stringResource(R.string.snackbar_marked_as_played)

            SwipeableItem(
                modifier = Modifier.animateItem(),
                snackbarHostState = vm.snackbarHostState,
                scope = scope,
                startAction = SwipeableItemActions.HearLaterAction(
                    episodeId = episodeBundle.episode.id
                ),
                endAction = SwipeableItemActions.CheckAction(
                    onAction = {
                        vm.markAsPlayed(episodeBundle)

                        SwipeableItemActionResult(
                            isDismissed = false,
                            message = markedAsPlayed,
                            onUndo = { vm.markAsUnplayed(episodeBundle) }
                        )
                    }
                ),
                content = {
                    ImmersiveShowEpisodeRow(
                        bundle = episodeBundle,
                        palette = palette,
                        onClick = { onClickEpisode(episodeBundle.episode) }
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun LazyListScope.podcastDetailViewInfoDestination(
    podcast: PodcastModel,
    palette: VibrantShowPalette,
    onSaveToFolder: () -> Unit,
    onDelete: () -> Unit
) {
    item(key = "INFO") {
        val uriHandler = LocalUriHandler.current
        val parsedPodcastDescription = remember(podcast.description) {
            runCatching {
                AnnotatedString.fromHtml(
                    htmlString = podcast.description.replace("\n", "<br>")
                )
            }.getOrElse { AnnotatedString(podcast.description) }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .animateItem(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.clip(RoundedCornerShape(24.dp)),
                color = palette.pillContainer.copy(alpha = 0.92f),
                contentColor = palette.pillContent
            ) {
                SelectionContainer {
                    Text(
                        modifier = Modifier.padding(18.dp),
                        text = parsedPodcastDescription
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .bouncyClickable(onClick = onSaveToFolder),
                    shape = CircleShape,
                    color = palette.pillContainer,
                    contentColor = palette.pillContent
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add to Folder", style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }

                Surface(
                    modifier = Modifier
                        .height(46.dp)
                        .bouncyClickable(onClick = onDelete),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.common_action_delete), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.common_action_delete), style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }

            DetailsList(
                items = listOf(
                    DetailsListItemModel(
                        icon = Icons.Rounded.Link,
                        label = R.string.common_source,
                        value = podcast.link,
                        onClick = { uriHandler.openUri(podcast.link) }
                    ),
                    DetailsListItemModel(
                        icon = Icons.Rounded.RssFeed,
                        label = R.string.common_rss_feed,
                        value = podcast.origin
                    ),
                    DetailsListItemModel(
                        icon = Icons.Rounded.Language,
                        label = R.string.common_language_code,
                        value = podcast.languageCode
                    ),
                    DetailsListItemModel(
                        icon = Icons.Rounded.DataUsage,
                        label = R.string.common_data_usage_per_update,
                        value = formatFileSize(podcast.fileSize)
                    )
                )
            )
        }
    }
}