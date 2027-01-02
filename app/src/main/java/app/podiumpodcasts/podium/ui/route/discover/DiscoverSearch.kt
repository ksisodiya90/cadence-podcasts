package app.podiumpodcasts.podium.ui.route.discover

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.TextButton
import app.podiumpodcasts.podium.ui.vm.discover.Topics
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.ExpandedFullScreenContainedSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import app.podiumpodcasts.podium.ui.component.common.CommonSearchInputField
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.component.layout.ErrorLayout
import app.podiumpodcasts.podium.ui.component.layout.InfoLayout
import app.podiumpodcasts.podium.ui.component.layout.LoadingLayout
import app.podiumpodcasts.podium.ui.component.model.PodcastPreviewCard
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.PodcastPreviewBottomSheet
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.vm.discover.DiscoverSearchState
import app.podiumpodcasts.podium.ui.vm.discover.DiscoverSearchViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DiscoverSearch(
    countryCode: String,
    includeApple: Boolean = true,

    searchBarState: SearchBarState = rememberSearchBarState(),
    textFieldState: TextFieldState = rememberTextFieldState(),
    navigationIcon: @Composable (() -> Unit)? = null,
    actions: @Composable (RowScope.() -> Unit)? = null,

    onClickPodcast: (origin: String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val db = LocalDatabase.current

    val vm = viewModel(key = countryCode) { DiscoverSearchViewModel(countryCode, db) }

    val context = LocalContext.current
    var recent by remember { mutableStateOf(loadSearchHistory(context)) }
    fun submit(input: String) {
        val term = input.trim()
        recent = cleanSearchHistory(listOf(term) + recent)
        saveSearchHistory(context, recent)
        vm.search(term, includeApple = includeApple)
    }

    val appBarWithSearchColors = SearchBarDefaults.appBarWithSearchColors(
        searchBarColors = SearchBarDefaults.containedColors(state = searchBarState)
    )

    AppBarWithSearch(
        modifier = Modifier.padding(start = 8.dp),
        state = searchBarState,
        colors = appBarWithSearchColors,
        inputField = {
            CommonSearchInputField(
                modifier = Modifier.fillMaxWidth(),
                enabled = searchBarState.currentValue == SearchBarValue.Expanded,
                textFieldState = textFieldState,
                searchBarState = searchBarState,
                onSearch = ::submit
            )
        },
        navigationIcon = navigationIcon,
        actions = actions
    )

    ExpandedFullScreenContainedSearchBar(
        state = searchBarState,
        inputField = {
            CommonSearchInputField(
                enabled = searchBarState.currentValue == SearchBarValue.Expanded,
                textFieldState = textFieldState,
                searchBarState = searchBarState,
                onSearch = ::submit
            )
        },
        colors = appBarWithSearchColors.searchBarColors,
    ) {
        Box(Modifier.fillMaxSize()) {
            if (textFieldState.text.isBlank() || vm.state.value is DiscoverSearchState.Idle) {
                val terms = recent.filter { it.contains(textFieldState.text.toString(), ignoreCase = true) }
                fun choose(term: String) {
                    textFieldState.setTextAndPlaceCursorAtEnd(term)
                    submit(term)
                }
                LazyColumn(contentPadding = PaddingValues(20.dp)) {
                    if (terms.isNotEmpty()) {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.discover_recent_terms), style = MaterialTheme.typography.titleMedium)
                                TextButton(onClick = {
                                    recent = emptyList()
                                    saveSearchHistory(context, recent)
                                }) {
                                    Text(stringResource(R.string.discover_clear_terms))
                                }
                            }
                        }
                        items(terms) { term ->
                            TextButton(onClick = { choose(term) }) { Text(term) }
                        }
                    }
                    item {
                        Text(stringResource(R.string.discover_try_topic), style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.discover_search_hint), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(Topics.entries.drop(1)) { topic ->
                                val label = stringResource(topic.label)
                                SuggestionChip(onClick = { choose(label) }, label = { Text(label) })
                            }
                        }
                    }
                }
            } else SearchContent(vm = vm)
        }
    }

    PodcastPreviewBottomSheet(
        state = vm.podcastPreviewBottomSheetState,
        onOpenPodcast = {
            scope.launch {
                searchBarState.animateToCollapsed()
                onClickPodcast(it.origin)
            }
        }
    )
}

@Composable
private fun SearchContent(
    vm: DiscoverSearchViewModel
) {
    AnimatedContent(
        targetState = vm.state.value,
        label = "searchState"
    ) { state ->
        when (state) {
            is DiscoverSearchState.Idle -> Unit

            is DiscoverSearchState.Loading -> LoadingLayout()

            is DiscoverSearchState.Empty -> {
                InfoLayout(
                    icon = Icons.Rounded.SearchOff,
                    title = { stringResource(R.string.route_discover_search_empty_title) }
                ) {
                    Text(
                        text = stringResource(R.string.route_discover_search_empty_text),
                        textAlign = TextAlign.Center
                    )
                }
            }

            is DiscoverSearchState.Done -> {
                val sources = remember(state.result) {
                    state.result.map { it.sourceLabel }.distinct()
                }
                val selectedSource = vm.selectedSourceFilter.value
                val filtered = remember(state.result, selectedSource) {
                    if (selectedSource == null) state.result else state.result.filter { it.sourceLabel == selectedSource }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (sources.size > 1) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                SearchSourceChip(
                                    label = "All (${state.result.size})",
                                    selected = selectedSource == null,
                                    onClick = { vm.selectedSourceFilter.value = null }
                                )
                            }
                            items(sources) { src ->
                                val count = state.result.count { it.sourceLabel == src }
                                SearchSourceChip(
                                    label = "$src ($count)",
                                    selected = selectedSource == src,
                                    onClick = { vm.selectedSourceFilter.value = src }
                                )
                            }
                        }
                    }

                    LazyVerticalGrid(
                        state = vm.gridState,
                        modifier = Modifier.weight(1f),
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(
                            count = filtered.size,
                            key = { idx -> "${filtered[idx].fetchUrl}_$idx" }
                        ) { idx ->
                            val podcast = filtered[idx]
                            PodcastPreviewCard(
                                modifier = Modifier.fillMaxWidth(),
                                podcast = podcast,
                                showSourceChip = true,
                                onClick = {
                                    vm.podcastPreviewBottomSheetState.show(podcast)
                                }
                            )
                        }

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 32.dp),
                                text = "Results aggregated from Apple Podcasts · Podverse · fyyd.de",
                                style = Typography.labelSmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            is DiscoverSearchState.Error -> {
                ErrorLayout {
                    Text(
                        text = stringResource(R.string.layout_error_load_podcasts),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchSourceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "searchSrcBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "searchSrcFg"
    )
    Surface(
        modifier = Modifier
            .height(32.dp)
            .bouncyClickable(pressedScale = 0.92f, onClick = onClick),
        shape = CircleShape,
        color = bg,
        contentColor = fg
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = Typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = fg
            )
        }
    }
}