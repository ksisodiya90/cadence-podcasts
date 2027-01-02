package app.podiumpodcasts.podium.ui.route.discover

import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.directory.DiscoverSource
import app.podiumpodcasts.podium.api.directory.P20SubFilter
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.component.layout.ErrorLayout
import app.podiumpodcasts.podium.ui.component.layout.LoadingLayout
import app.podiumpodcasts.podium.ui.component.media.LocalFloatingMediaPlayerHeight
import app.podiumpodcasts.podium.ui.component.model.PodcastPreviewCard
import app.podiumpodcasts.podium.ui.dialog.CountryCodeSelectorDialog
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.PodcastPreviewBottomSheet
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.vm.discover.DiscoverViewModel
import app.podiumpodcasts.podium.ui.vm.discover.State
import app.podiumpodcasts.podium.ui.vm.discover.Topics
import app.podiumpodcasts.podium.utils.getCountryCode
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DiscoverRoute(
    initialSource: DiscoverSource? = null,
    initialSubFilter: P20SubFilter? = null,
    onClickPodcast: (origin: String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val settingsRepository = LocalSettingsRepository.current
    val disableApplePodcastsApi by settingsRepository.privacy.disableApplePodcastsApi
        .collectAsState(false)

    val defaultCountryCode = remember { getCountryCode(context) }
    val discoverCountryCode by settingsRepository.behavior.getDiscoverCountryCode(defaultCountryCode)
        .collectAsState(defaultCountryCode)

    val vm = viewModel<DiscoverViewModel>()

    // Apply deep-link source selection (e.g. from "Browse Transcript Shows" CTA in Transcript sheet!)
    LaunchedEffect(initialSource, initialSubFilter) {
        if (initialSource != null) {
            vm.selectedSource = initialSource
        }
        if (initialSubFilter != null) {
            vm.selectedP20SubFilter = initialSubFilter
        }
    }

    // Privacy resilience: if Apple Podcasts is disabled, switch cleanly to open sources instead of killing Discover
    val availableSources = remember(disableApplePodcastsApi) {
        if (disableApplePodcastsApi) {
            DiscoverSource.entries.filter { it != DiscoverSource.APPLE_CHARTS }
        } else {
            DiscoverSource.entries
        }
    }

    LaunchedEffect(disableApplePodcastsApi) {
        if (disableApplePodcastsApi && vm.selectedSource == DiscoverSource.APPLE_CHARTS) {
            vm.selectedSource = DiscoverSource.CHAPTERS_AND_CC
        }
    }

    val textFieldState = rememberTextFieldState()
    val searchBarState = rememberSearchBarState()
    val showCountryCodeSelector = remember { mutableStateOf(false) }

    LaunchedEffect(
        vm.selectedSource,
        vm.selectedTopic,
        vm.selectedP20SubFilter,
        discoverCountryCode
    ) {
        vm.loadCurrent(countryCode = discoverCountryCode)
    }

    val activeKey = vm.stateKey(
        source = vm.selectedSource,
        topic = vm.selectedTopic,
        subFilter = vm.selectedP20SubFilter,
        countryCode = discoverCountryCode
    )
    val activeState = vm.states[activeKey] ?: State.Loading()

    Scaffold(
        // The bottom space is the grid's own padding, so items scroll behind the floating bar.
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        topBar = {
            DiscoverSearch(
                countryCode = discoverCountryCode,
                includeApple = !disableApplePodcastsApi,
                textFieldState = textFieldState,
                searchBarState = searchBarState,
                actions = {
                    if (vm.selectedSource == DiscoverSource.APPLE_CHARTS) {
                        Surface(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .height(36.dp)
                                .bouncyClickable { showCountryCodeSelector.value = true },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Language,
                                    contentDescription = stringResource(R.string.common_action_select_country_code),
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = discoverCountryCode.uppercase(Locale.US),
                                    style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                },
                onClickPodcast = onClickPodcast
            )
        }
    ) { inset ->
        Column(
            modifier = Modifier
                .padding(inset)
                .fillMaxSize()
        ) {
            // Row 1: Concise 34dp Multi-Source Switcher Pills (Chapters & CC · Apple Charts · Podverse · fyyd)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(availableSources, key = { it.name }) { source ->
                    val isSelected = vm.selectedSource == source
                    DiscoverFilterPill(
                        label = source.shortLabel,
                        selected = isSelected,
                        highEmphasis = true,
                        leadingIcon = if (source == DiscoverSource.CHAPTERS_AND_CC) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null,
                        onClick = { vm.selectedSource = source }
                    )
                }
            }

            // Adaptive Row 2: Sub-filter pills for Chapters & CC, or modern M3 Topic pills (zero dated divider line!)
            if (vm.selectedSource == DiscoverSource.CHAPTERS_AND_CC) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(P20SubFilter.entries, key = { it.name }) { filter ->
                        DiscoverFilterPill(
                            label = filter.label,
                            selected = vm.selectedP20SubFilter == filter,
                            highEmphasis = false,
                            onClick = { vm.selectedP20SubFilter = filter }
                        )
                    }
                }
            } else {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(Topics.entries, key = { it.name }) { topic ->
                        DiscoverFilterPill(
                            label = stringResource(topic.label),
                            selected = vm.selectedTopic == topic,
                            highEmphasis = false,
                            onClick = { vm.selectedTopic = topic }
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Keep chart order readable across rows and screen widths.
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = activeState,
                    label = "discoverGridState"
                ) { state ->
                    when (state) {
                        is State.Loading -> LoadingLayout()

                        is State.Done -> {
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val columnCount = if (maxWidth < 600.dp) 2 else 3

                                LazyVerticalGrid(
                                    modifier = Modifier.fillMaxSize(),
                                    columns = GridCells.Fixed(columnCount),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 10.dp,
                                        bottom = 10.dp + LocalFloatingMediaPlayerHeight.current
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    items(
                                        count = state.result.size,
                                        key = { idx -> "${state.result[idx].fetchUrl}_$idx" }
                                    ) { idx ->
                                        val item = state.result[idx]

                                        Box {
                                            PodcastPreviewCard(
                                                podcast = item,
                                                titleMaxLines = 2,
                                                onClick = { vm.clickPodcastPreview(item) }
                                            )
                                            if (vm.selectedSource == DiscoverSource.APPLE_CHARTS) {
                                                Surface(
                                                    modifier = Modifier.padding(6.dp),
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    shadowElevation = 2.dp
                                                ) {
                                                    Text(
                                                        text = "#${idx + 1}",
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Subtle, non-obstructive inline source attribution footer
                                    item(
                                        key = "ATTRIBUTION_FOOTER",
                                        span = { GridItemSpan(maxLineSpan) }
                                    ) {
                                        Text(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 12.dp, bottom = 6.dp),
                                            text = vm.selectedSource.attribution,
                                            style = Typography.labelSmall.copy(fontSize = 11.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        is State.Error -> {
                            ErrorLayout {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.layout_error_load_podcasts),
                                        textAlign = TextAlign.Center,
                                        style = Typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(
                                        modifier = Modifier
                                            .height(40.dp)
                                            .bouncyClickable {
                                                vm.loadCurrent(discoverCountryCode, forceRefresh = true)
                                            },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text("Retry", style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold))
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

    PodcastPreviewBottomSheet(
        state = vm.previewBottomSheetState,
        onOpenPodcast = { onClickPodcast(it.origin) }
    )

    if (showCountryCodeSelector.value) CountryCodeSelectorDialog(
        value = discoverCountryCode,
        onValueChange = {
            scope.launch {
                settingsRepository.behavior.setDiscoverCountryCode(it)
            }
        },
        onDismiss = { showCountryCodeSelector.value = false }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiscoverFilterPill(
    label: String,
    selected: Boolean,
    highEmphasis: Boolean,
    leadingIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = when {
            selected && highEmphasis -> MaterialTheme.colorScheme.primary
            selected -> MaterialTheme.colorScheme.primaryContainer
            else -> if (highEmphasis) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "discPillBg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            selected && highEmphasis -> MaterialTheme.colorScheme.onPrimary
            selected -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "discPillFg"
    )

    val corner by animateDpAsState(
        if (selected) 12.dp else 24.dp,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "filterCorner"
    )
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.height(if (highEmphasis) 48.dp else 44.dp),
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier.widthIn(min = 48.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
        ) {
            if (leadingIcon != null) leadingIcon()
            Text(
                text = label,
                style = Typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 13.sp
                ),
                color = fg,
                maxLines = 1
            )
        }
    }
}