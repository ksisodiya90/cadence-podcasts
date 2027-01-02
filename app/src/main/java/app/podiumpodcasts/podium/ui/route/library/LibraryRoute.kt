package app.podiumpodcasts.podium.ui.route.library

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.ListModel
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeModel
import app.podiumpodcasts.podium.api.db.model.PodcastSubscriptionBundle
import app.podiumpodcasts.podium.api.db.model.SystemLists
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.component.media.LocalFloatingMediaPlayerHeight
import app.podiumpodcasts.podium.ui.component.model.list.ListLibraryItem
import app.podiumpodcasts.podium.ui.dialog.ShimmerAsyncImage
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.ListCreateBottomSheet
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.theme.LocalIsDarkTheme
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.vm.DownloadsViewModel
import app.podiumpodcasts.podium.ui.vm.HistoryViewModel
import app.podiumpodcasts.podium.ui.vm.home.ContinuePlayingViewModel
import app.podiumpodcasts.podium.ui.vm.home.NewEpisodesViewModel
import app.podiumpodcasts.podium.ui.vm.home.SubscriptionsViewModel
import app.podiumpodcasts.podium.ui.vm.library.LibraryViewModel
import coil3.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryRoute(
    onClickDownloads: () -> Unit,
    onClickHistory: () -> Unit,
    onClickMoments: () -> Unit,
    onClickTranscripts: () -> Unit,
    onClickListening: () -> Unit,
    onClickProblems: () -> Unit,
    onClickContinuePlaying: () -> Unit,
    onClickNewEpisodes: () -> Unit,

    onClickPodcast: (origin: String) -> Unit,
    onClickEpisode: (episode: PodcastEpisodeModel) -> Unit,
    onClickList: (listId: Int) -> Unit
) {
    val db = LocalDatabase.current
    val isDark = LocalIsDarkTheme.current

    val vm = viewModel { LibraryViewModel(db) }
    val subscriptionsVm = viewModel { SubscriptionsViewModel(db) }

    val systemLists = vm.systemLists.collectAsLazyPagingItems()
    val nonSystemLists = vm.nonSystemLists.collectAsLazyPagingItems()
    val subscriptionsPager = subscriptionsVm.subscriptions.collectAsLazyPagingItems()

    val downloadsVm = viewModel { DownloadsViewModel(db) }
    val historyVm = viewModel { HistoryViewModel(db) }
    val momentCount by remember { db.moments().count() }.collectAsState(0)
    val problemCount by remember { db.problems().count() }.collectAsState(0)
    val continuePlayingVm = viewModel { ContinuePlayingViewModel(db) }
    val newEpisodesVm = viewModel { NewEpisodesViewModel(db) }

    val downloadsPager = remember { downloadsVm.downloads }.collectAsLazyPagingItems()
    val historyPager = remember { historyVm.historyElements }.collectAsLazyPagingItems()
    val continuePlayingPager =
        remember { continuePlayingVm.continuePlaying }.collectAsLazyPagingItems()
    val newEpisodesPager = remember { newEpisodesVm.newEpisodes }.collectAsLazyPagingItems()

    // Extract Favorites & Hear Later system list metadata if loaded
    var favoritesList: ListModel? = null
    var hearLaterList: ListModel? = null
    for (i in 0 until systemLists.itemCount) {
        val candidate = systemLists[i]
        if (candidate?.id == SystemLists.FAVORITES.id) favoritesList = candidate
        if (candidate?.id == SystemLists.HEAR_LATER.id) hearLaterList = candidate
    }

    // 0 = Folders, 1 = Shows — smart default opens Shows if user has subscriptions but zero custom folders
    var selectedSegment by rememberSaveable { mutableIntStateOf(0) }
    var hasUserPickedSegment by rememberSaveable { mutableStateOf(false) }
    var didAutoPickSegment by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(
        nonSystemLists.loadState.isIdle,
        subscriptionsPager.loadState.isIdle,
        nonSystemLists.itemCount,
        subscriptionsPager.itemCount
    ) {
        if (!hasUserPickedSegment && !didAutoPickSegment &&
            nonSystemLists.loadState.isIdle && subscriptionsPager.loadState.isIdle
        ) {
            didAutoPickSegment = true
            if (nonSystemLists.itemCount == 0 && subscriptionsPager.itemCount > 0) {
                selectedSegment = 1
            }
        }
    }

    val scrollBehavior = SearchBarDefaults.enterAlwaysSearchBarScrollBehavior()
    val cloverShape = MaterialShapes.Clover4Leaf.toShape()
    val sunnyShape = MaterialShapes.Cookie12Sided.toShape()

    Scaffold(
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        // The bottom space is the grid's own padding, so items scroll behind the floating bar.
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        topBar = {
            LibrarySearch(
                scrollBehavior = scrollBehavior,
                onClickPodcast = onClickPodcast,
                onClickEpisode = onClickEpisode
            )
        }
    ) { inset ->
        LazyVerticalGrid(
            state = if (
                (systemLists.loadState.isIdle || systemLists.itemCount > 0) &&
                (nonSystemLists.loadState.isIdle || nonSystemLists.itemCount > 0)
            ) {
                vm.lazyGridState
            } else {
                rememberLazyGridState()
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(inset),
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = 14.dp + LocalFloatingMediaPlayerHeight.current
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Organic Material 3 Expressive Shape Tiles: Downloads (4-leaf Clover) + Liked (12-lobe Scallop)
            item(key = "ORGANIC_DOWNLOADS") {
                ExpressiveOrganicTile(
                    shape = cloverShape,
                    containerColor = if (isDark) Color(0xFF1F3048) else Color(0xFFDCE8FF),
                    contentColor = if (isDark) Color(0xFFD7E6FF) else Color(0xFF16325C),
                    title = stringResource(R.string.route_downloads),
                    subtitle = downloadsPager.itemCount.let { pluralStringResource(R.plurals.item_count, it, it) },
                    onClick = onClickDownloads,
                    heroVisual = {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = stringResource(R.string.route_downloads),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                )
            }

            item(key = "ORGANIC_LIKED") {
                val favImages = remember(favoritesList?.imageUrls) {
                    favoritesList?.getImageUrls()?.filter { it.isNotBlank() }?.take(3).orEmpty()
                }
                val favCount = favoritesList?.itemCount ?: 0

                ExpressiveOrganicTile(
                    shape = sunnyShape,
                    containerColor = if (isDark) Color(0xFF442232) else Color(0xFFFDE0EC),
                    contentColor = if (isDark) Color(0xFFFFD8E8) else Color(0xFF5D1C3A),
                    title = stringResource(R.string.system_lists_favorites_label),
                    subtitle = pluralStringResource(R.plurals.item_count, favCount, favCount),
                    onClick = { onClickList(SystemLists.FAVORITES.id) },
                    heroVisual = {
                        if (favImages.isEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                modifier = Modifier.size(30.dp)
                            )
                        } else {
                            StackedMiniCovers(urls = favImages)
                        }
                    }
                )
            }

            // Full-bleed edge-to-edge Quick Smart-List Shortcuts Strip
            item(key = "QUICK_PILLS", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val bleedPx = 16.dp.roundToPx()
                            val extraWidth = bleedPx * 2
                            val placeable = measurable.measure(
                                constraints.copy(
                                    minWidth = constraints.minWidth + extraWidth,
                                    maxWidth = if (constraints.maxWidth == androidx.compose.ui.unit.Constraints.Infinity) {
                                        constraints.maxWidth
                                    } else {
                                        constraints.maxWidth + extraWidth
                                    }
                                )
                            )
                            layout(constraints.maxWidth, placeable.height) {
                                placeable.place(-bleedPx, 0)
                            }
                        }
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (problemCount > 0) LibraryQuickChip(
                        icon = Icons.Rounded.ErrorOutline,
                        label = stringResource(R.string.route_problems),
                        count = problemCount,
                        onClick = onClickProblems
                    )
                    LibraryQuickChip(
                        icon = Icons.Rounded.PlayCircleOutline,
                        label = stringResource(R.string.route_continue_playing),
                        count = continuePlayingPager.itemCount,
                        onClick = onClickContinuePlaying
                    )
                    LibraryQuickChip(
                        icon = Icons.Rounded.NewReleases,
                        label = stringResource(R.string.route_new_episodes),
                        count = newEpisodesPager.itemCount,
                        onClick = onClickNewEpisodes
                    )
                    LibraryQuickChip(
                        icon = Icons.Rounded.WatchLater,
                        label = stringResource(R.string.system_lists_hear_later_label),
                        count = hearLaterList?.itemCount ?: 0,
                        onClick = { onClickList(SystemLists.HEAR_LATER.id) }
                    )
                    LibraryQuickChip(
                        icon = Icons.Rounded.History,
                        label = stringResource(R.string.route_history),
                        count = historyPager.itemCount,
                        onClick = onClickHistory
                    )
                    LibraryQuickChip(
                        icon = Icons.Rounded.BookmarkBorder,
                        label = stringResource(R.string.route_moments),
                        count = momentCount,
                        onClick = onClickMoments
                    )
                    LibraryQuickChip(
                        icon = Icons.Rounded.Subtitles,
                        label = stringResource(R.string.route_transcripts),
                        count = 0,
                        onClick = onClickTranscripts
                    )
                    LibraryQuickChip(
                        icon = Icons.Rounded.BarChart,
                        label = stringResource(R.string.route_listening),
                        count = 0,
                        onClick = onClickListening
                    )
                }
            }

            // Theme-harmonized "Folders | Shows" Segmented Pill Toggle
            item(key = "SEGMENT_TOGGLE", span = { GridItemSpan(maxLineSpan) }) {
                FoldersShowsSegmentedToggle(
                    selectedIndex = selectedSegment,
                    onSelect = {
                        hasUserPickedSegment = true
                        selectedSegment = it
                    }
                )
            }

            if (selectedSegment == 0) {
                // Folders tab: Frosted Folder Pockets
                items(
                    count = nonSystemLists.itemCount,
                    key = { idx -> "FOLDER_${nonSystemLists[idx]?.id ?: idx}" }
                ) { index ->
                    nonSystemLists[index]?.let { list ->
                        ListLibraryItem(
                            modifier = Modifier.animateItem(),
                            list = list,
                            onClick = { onClickList(list.id) }
                        )
                    }
                }

                // When no folders exist, span full width as a sleek horizontal CTA card + show subscribed shows below so there is no empty white void
                if (nonSystemLists.itemCount == 0) {
                    item(key = "CREATE_FOLDER_EMPTY", span = { GridItemSpan(maxLineSpan) }) {
                        CreateFirstFolderBanner(
                            modifier = Modifier.animateItem(),
                            onClick = { vm.showListCreateBottomSheet.value = true }
                        )
                    }

                    if (subscriptionsPager.itemCount > 0) {
                        item(key = "YOUR_SHOWS_HEADER", span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Your shows",
                                    style = Typography.titleSmallEmphasized.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${subscriptionsPager.itemCount} followed",
                                    style = Typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(
                            count = subscriptionsPager.itemCount.coerceAtMost(6),
                            key = { idx -> "FOLDER_PREVIEW_SHOW_${subscriptionsPager[idx]?.podcast?.origin ?: idx}" }
                        ) { index ->
                            subscriptionsPager[index]?.let { bundle ->
                                SubscribedShowGridCard(
                                    modifier = Modifier.animateItem(),
                                    bundle = bundle,
                                    onClick = { onClickPodcast(bundle.podcast.origin) }
                                )
                            }
                        }
                    }
                } else {
                    item(key = "CREATE_FOLDER") {
                        CreateFolderPocketTile(
                            modifier = Modifier.animateItem(),
                            onClick = { vm.showListCreateBottomSheet.value = true }
                        )
                    }
                }
            } else {
                // Shows tab: Subscribed Podcasts Grid
                if (subscriptionsPager.itemCount == 0 && subscriptionsPager.loadState.isIdle) {
                    item(key = "NO_SHOWS", span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "No subscribed shows yet",
                                    style = Typography.titleMediumEmphasized.copy(fontWeight = FontWeight.Bold)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Browse Discover to follow shows and see them neatly organized here.",
                                    style = Typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        count = subscriptionsPager.itemCount,
                        key = { idx -> "SHOW_${subscriptionsPager[idx]?.podcast?.origin ?: idx}" }
                    ) { index ->
                        subscriptionsPager[index]?.let { bundle ->
                            SubscribedShowGridCard(
                                modifier = Modifier.animateItem(),
                                bundle = bundle,
                                onClick = { onClickPodcast(bundle.podcast.origin) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (vm.showListCreateBottomSheet.value) {
        ListCreateBottomSheet {
            vm.showListCreateBottomSheet.value = false
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveOrganicTile(
    shape: Shape,
    containerColor: Color,
    contentColor: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    heroVisual: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .bouncyClickable(pressedScale = 0.93f, onClick = onClick),
        shape = shape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            heroVisual()
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = Typography.titleMediumEmphasized.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = Typography.labelSmall.copy(fontSize = 12.sp),
                color = contentColor.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StackedMiniCovers(urls: List<String>) {
    Box(
        modifier = Modifier
            .height(42.dp)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        if (urls.size >= 2) {
            AsyncImage(
                modifier = Modifier
                    .offset(x = (-16).dp, y = 2.dp)
                    .rotate(-10f)
                    .size(34.dp)
                    .shadow(3.dp, RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp)),
                model = urls[1],
                contentScale = ContentScale.Crop,
                contentDescription = null
            )
        }
        if (urls.size >= 3) {
            AsyncImage(
                modifier = Modifier
                    .offset(x = 16.dp, y = 2.dp)
                    .rotate(10f)
                    .size(34.dp)
                    .shadow(3.dp, RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp)),
                model = urls[2],
                contentScale = ContentScale.Crop,
                contentDescription = null
            )
        }
        AsyncImage(
            modifier = Modifier
                .size(38.dp)
                .shadow(4.dp, RoundedCornerShape(8.dp))
                .clip(RoundedCornerShape(8.dp)),
            model = urls[0],
            contentScale = ContentScale.Crop,
            contentDescription = null
        )
    }
}

@Composable
private fun LibraryQuickChip(
    icon: ImageVector,
    label: String,
    count: Int,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .height(38.dp)
            .bouncyClickable(pressedScale = 0.92f, onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = if (count > 0) "$label · $count" else label,
                style = Typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FoldersShowsSegmentedToggle(
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val trackColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val activePillBg = if (isDark) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }
    val activePillFg = if (isDark) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimary
    }
    val inactiveFg = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = CircleShape,
        color = trackColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("Folders", "Shows").forEachIndexed { index, label ->
                val isSelected = selectedIndex == index
                val bg by animateColorAsState(
                    targetValue = if (isSelected) activePillBg else Color.Transparent,
                    label = "segBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) activePillFg else inactiveFg,
                    label = "segFg"
                )

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .bouncyClickable(pressedScale = 0.94f) { onSelect(index) },
                    shape = CircleShape,
                    color = bg,
                    contentColor = fg
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = Typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            ),
                            color = fg
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CreateFirstFolderBanner(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .bouncyClickable(pressedScale = 0.97f, onClick = onClick)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = shape
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.common_action_create),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Create your first folder",
                    style = Typography.titleMediumEmphasized.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Group your favorite shows and episodes by topic, commute, or mood.",
                    style = Typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CreateFolderPocketTile(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .bouncyClickable(pressedScale = 0.95f, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.06f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(
                    width = 1.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.common_action_create),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = "New folder",
                style = Typography.titleMediumEmphasized.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                maxLines = 1
            )
            Text(
                text = "Organize shows & episodes",
                style = Typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SubscribedShowGridCard(
    modifier: Modifier = Modifier,
    bundle: PodcastSubscriptionBundle,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            ShimmerAsyncImage(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape),
                model = bundle.podcast.imageUrl,
                contentDescription = bundle.podcast.fetchTitle(),
                contentScale = ContentScale.Crop
            )
            if (bundle.subscription.newEpisodes > 0) {
                Badge(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(bundle.subscription.newEpisodes.toString())
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = bundle.podcast.fetchTitle(),
                style = Typography.titleSmallEmphasized.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = bundle.podcast.author,
                style = Typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}