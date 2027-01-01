package app.podiumpodcasts.podium.ui.route.search

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.podiumpodcasts.podium.api.apple.ApplePodcastClient
import app.podiumpodcasts.podium.api.directory.MultiSourceDirectoryRepository
import app.podiumpodcasts.podium.api.directory.P20SubFilter
import app.podiumpodcasts.podium.api.model.PodcastPreviewModel
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.component.media.FloatingMediaPlayerSpacer
import app.podiumpodcasts.podium.ui.component.model.PodcastPreviewCard
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.utils.getCountryCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val PREFS_NAME = "cadence_search_history"
private const val KEY_RECENT = "recent_queries_v1"

private fun loadRecentSearches(context: Context): List<String> {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_RECENT, "") ?: ""
    if (raw.isBlank()) return emptyList()
    return raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.take(10)
}

private fun saveRecentSearch(context: Context, query: String): List<String> {
    val clean = query.trim()
    if (clean.length < 2) return loadRecentSearches(context)
    val updated = (listOf(clean) + loadRecentSearches(context).filterNot { it.equals(clean, ignoreCase = true) }).take(10)
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_RECENT, updated.joinToString("\n"))
        .apply()
    return updated
}

private fun removeRecentSearch(context: Context, query: String): List<String> {
    val updated = loadRecentSearches(context).filterNot { it.equals(query, ignoreCase = true) }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_RECENT, updated.joinToString("\n"))
        .apply()
    return updated
}

private fun clearRecentSearches(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .remove(KEY_RECENT)
        .apply()
}

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchRoute(
    focusTrigger: Int,
    onClickPodcast: (origin: String) -> Unit
) {
    val context = LocalContext.current
    val settingsRepository = LocalSettingsRepository.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    val disableApple by settingsRepository.privacy.disableApplePodcastsApi.collectAsState(false)
    val defaultCc = remember { getCountryCode(context) }
    val countryCode by settingsRepository.behavior.getDiscoverCountryCode(defaultCc).collectAsState(defaultCc)

    var query by rememberSaveable { mutableStateOf("") }
    var recentSearches by remember { mutableStateOf(loadRecentSearches(context)) }
    var searchResults by remember { mutableStateOf<List<PodcastPreviewModel>>(emptyList()) }
    var recommendedShows by remember { mutableStateOf<List<PodcastPreviewModel>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    // Re-tapping the Search bottom tab icon opens the keyboard & focuses the search bar
    LaunchedEffect(focusTrigger) {
        if (focusTrigger > 0) {
            delay(40)
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    // Load popular podcasts to display under Recent Searches
    LaunchedEffect(countryCode, disableApple) {
        val loaded: List<PodcastPreviewModel> = withContext(Dispatchers.IO) {
            if (!disableApple) {
                runCatching {
                    ApplePodcastClient().topPodcasts.load(
                        countryCode = countryCode,
                        genre = app.podiumpodcasts.podium.ui.vm.discover.Topics.ALL.genre
                    ).take(15)
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
        }
        recommendedShows = if (loaded.isNotEmpty()) {
            loaded
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    MultiSourceDirectoryRepository.loadChaptersAndCcSpotlight(P20SubFilter.ALL).take(15)
                }.getOrDefault(emptyList())
            }
        }
    }

    // Debounced multi-source search
    LaunchedEffect(query, countryCode, disableApple) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(280)
        val results = withContext(Dispatchers.IO) {
            runCatching {
                MultiSourceDirectoryRepository.searchAllSources(
                    query = trimmed,
                    countryCode = countryCode,
                    includeApple = !disableApple,
                    appleClient = ApplePodcastClient()
                )
            }.getOrDefault(emptyList())
        }
        searchResults = results
        isSearching = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Expressive Pill Search Bar
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .focusRequester(focusRequester),
            placeholder = {
                Text(
                    text = "Search podcasts or paste RSS URL…",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .size(30.dp)
                            .bouncyClickable { query = "" },
                        shape = CircleShape,
                        color = Color.Transparent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    if (query.isNotBlank()) {
                        recentSearches = saveRecentSearch(context, query)
                    }
                    keyboardController?.hide()
                }
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )

        if (query.isNotBlank()) {
            if (isSearching) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                }
            } else if (searchResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No podcasts found for “${query.trim()}”",
                        style = Typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        count = searchResults.size,
                        key = { idx -> "SR_${searchResults[idx].fetchUrl.ifBlank { idx.toString() }}" }
                    ) { idx ->
                        val item = searchResults[idx]
                        PodcastPreviewCard(
                            podcast = item,
                            onClick = {
                                recentSearches = saveRecentSearch(context, query)
                                keyboardController?.hide()
                                onClickPodcast(item.fetchUrl)
                            }
                        )
                    }

                    item(span = { GridItemSpan(maxLineSpan) }) {
                        FloatingMediaPlayerSpacer()
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (recentSearches.isNotEmpty()) {
                    item(key = "RECENT_HEADER", span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Recent searches",
                                style = Typography.titleSmallEmphasized.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Clear",
                                style = Typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .bouncyClickable {
                                        clearRecentSearches(context)
                                        recentSearches = emptyList()
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }

                    item(key = "RECENT_CHIPS", span = { GridItemSpan(maxLineSpan) }) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            recentSearches.forEach { term ->
                                Surface(
                                    modifier = Modifier.bouncyClickable(pressedScale = 0.94f) {
                                        query = term
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = term,
                                            style = Typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove",
                                            modifier = Modifier
                                                .size(14.dp)
                                                .bouncyClickable {
                                                    recentSearches = removeRecentSearch(context, term)
                                                },
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (recommendedShows.isNotEmpty()) {
                    item(key = "POPULAR_HEADER", span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            if (recentSearches.isNotEmpty()) Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Popular podcasts",
                                style = Typography.titleSmallEmphasized.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    items(
                        count = recommendedShows.size,
                        key = { idx -> "POP_${recommendedShows[idx].fetchUrl.ifBlank { idx.toString() }}" }
                    ) { idx ->
                        val show = recommendedShows[idx]
                        PodcastPreviewCard(
                            podcast = show,
                            onClick = { onClickPodcast(show.fetchUrl) }
                        )
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    FloatingMediaPlayerSpacer()
                }
            }
        }
    }
}
