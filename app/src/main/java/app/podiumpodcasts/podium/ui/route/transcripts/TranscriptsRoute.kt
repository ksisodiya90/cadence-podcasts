package app.podiumpodcasts.podium.ui.route.transcripts

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeBundle
import app.podiumpodcasts.podium.api.rss.EpisodeExtras
import app.podiumpodcasts.podium.api.transcription.LocalTranscriptStore
import app.podiumpodcasts.podium.ui.component.common.BackButton
import app.podiumpodcasts.podium.ui.component.layout.InfoLayout
import app.podiumpodcasts.podium.ui.component.media.FloatingMediaPlayerSpacer
import app.podiumpodcasts.podium.ui.dialog.DeleteConfirmationDialog
import app.podiumpodcasts.podium.ui.dialog.ShimmerAsyncImage
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.media.buildHighlightedText
import app.podiumpodcasts.podium.ui.formatEpisodePlayTime
import app.podiumpodcasts.podium.ui.formatPlayerTime
import app.podiumpodcasts.podium.ui.formatPubDate
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.view.model.TranscriptReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class OpenTranscript(
    val bundle: PodcastEpisodeBundle,
    val extras: EpisodeExtras,
    val cueIndex: Int?
)

@Composable
fun TranscriptsRoute(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val db = LocalDatabase.current
    val scope = rememberCoroutineScope()

    val storeVersion by LocalTranscriptStore.storeVersion.collectAsState()
    val entries by produceState<List<TranscriptEntry>?>(null, storeVersion) {
        value = loadTranscripts(context, db)
    }

    var query by rememberSaveable { mutableStateOf("") }
    val term = query.trim().replace(Regex("\\s+"), " ")
    val results by produceState<TranscriptSearchResults?>(null, term, entries) {
        val searched = entries
        if (term.isEmpty() || searched == null) {
            value = null
            return@produceState
        }
        delay(300)
        searchTranscripts(context, searched, term).collect { value = it }
    }

    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var openCue by rememberSaveable { mutableStateOf<Int?>(null) }
    val opened by produceState<OpenTranscript?>(null, openId, openCue) {
        value = openId?.let { id ->
            withContext(Dispatchers.IO) {
                val bundle = db.podcastEpisodes().getQueueEpisodes(listOf(id)).firstOrNull()
                val stored = LocalTranscriptStore.loadLocalTranscript(context, id)
                if (bundle == null || stored == null) null
                else OpenTranscript(
                    bundle = bundle,
                    // The saved file itself, not the feed's version: search hits count lines in this one
                    extras = EpisodeExtras(
                        chapters = stored.toPodcastChapters(),
                        transcriptCues = stored.toTranscriptCues(),
                        isTranscriptSynced = true,
                        isLocalTranscript = true
                    ),
                    cueIndex = openCue
                )
            }
        }
        if (value == null) openId = null
    }

    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }

    // Kept here so that the lists stay where they were while the reader is open
    val listState = rememberLazyListState()
    val resultsState = remember(results?.query) { LazyListState() }

    AnimatedContent(opened) { transcript ->
        if (transcript != null) TranscriptReader(
            bundle = transcript.bundle,
            imageUrl = transcript.bundle.episode.imageUrl,
            extras = transcript.extras,
            startAtCue = transcript.cueIndex,
            onBack = { openId = null }
        ) else TranscriptsPage(
            entries = entries,
            query = query,
            onQueryChange = { query = it },
            results = results,
            listState = listState,
            resultsState = resultsState,
            onOpen = { id, cueIndex ->
                openId = id
                openCue = cueIndex
            },
            onDelete = { deleteId = it },
            onBack = onBack
        )
    }

    entries?.firstOrNull { it.saved.episodeId == deleteId }?.let { entry ->
        DeleteConfirmationDialog(
            onDismiss = { deleteId = null },
            itemName = stringResource(
                R.string.transcripts_delete_name,
                entry.bundle?.episode?.title ?: formatPubDate(context, entry.saved.createdAtMs / 1000)
            ),
            additionalText = stringResource(R.string.transcripts_delete_text),
            onConfirm = {
                scope.launch(Dispatchers.IO) {
                    LocalTranscriptStore.deleteLocalTranscript(context, entry.saved.episodeId)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TranscriptsPage(
    entries: List<TranscriptEntry>?,
    query: String,
    onQueryChange: (String) -> Unit,
    results: TranscriptSearchResults?,
    listState: LazyListState,
    resultsState: LazyListState,
    onOpen: (episodeId: String, cueIndex: Int?) -> Unit,
    onDelete: (episodeId: String) -> Unit,
    onBack: () -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            CenterAlignedTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = { BackButton { onBack() } },
                title = { Text(stringResource(R.string.route_transcripts)) }
            )
        }
    ) { inset ->
        if (entries?.isEmpty() == true) InfoLayout(
            modifier = Modifier.padding(inset),
            icon = Icons.Rounded.Subtitles,
            title = { stringResource(R.string.transcripts_empty_title) }
        ) {
            Text(
                text = stringResource(R.string.transcripts_empty_text),
                textAlign = TextAlign.Center
            )
        } else Column(
            Modifier
                .padding(inset)
                .fillMaxSize()
        ) {
            SearchField(query, onQueryChange)

            if (query.isBlank()) LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(entries.orEmpty(), key = { it.saved.episodeId }) { entry ->
                    TranscriptCard(
                        modifier = Modifier.animateItem(),
                        entry = entry,
                        onOpen = { onOpen(entry.saved.episodeId, null) },
                        onDelete = { onDelete(entry.saved.episodeId) }
                    )
                }
                item { FloatingMediaPlayerSpacer() }
            } else if (results != null && results.done && results.matches.isEmpty()) InfoLayout(
                icon = Icons.Rounded.SearchOff,
                title = { stringResource(R.string.transcripts_none_title) }
            ) {
                Text(
                    text = stringResource(R.string.transcripts_none_text, results.query),
                    textAlign = TextAlign.Center
                )
            } else LazyColumn(
                Modifier.fillMaxSize(),
                state = resultsState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(results?.matches.orEmpty(), key = { it.bundle.episode.id }) { matches ->
                    MatchesCard(
                        matches = matches,
                        query = results?.query.orEmpty(),
                        onOpen = { cueIndex -> onOpen(matches.bundle.episode.id, cueIndex) }
                    )
                }
                if (results?.done != true) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (results?.capped == true) item {
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.transcripts_capped),
                        style = Typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                item { FloatingMediaPlayerSpacer() }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit
) {
    val focusManager = LocalFocusManager.current

    OutlinedTextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 8.dp, end = 16.dp),
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.transcripts_search_hint)) },
        singleLine = true,
        shape = CircleShape,
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) IconButton(onClick = { onQueryChange("") }) {
                Icon(Icons.Rounded.Close, stringResource(R.string.transcripts_search_clear))
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    )
}

@Composable
private fun TranscriptCard(
    entry: TranscriptEntry,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val made = formatPubDate(context, entry.saved.createdAtMs / 1000).replaceFirstChar { it.titlecase() }
    val length = entry.bundle?.episode?.duration?.takeIf { it > 0 }?.let { formatEpisodePlayTime(context, it) }

    Surface(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        enabled = entry.bundle != null,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            Modifier.padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EpisodeHeader(
                modifier = Modifier.weight(1f),
                bundle = entry.bundle,
                detail = listOfNotNull(made, length).joinToString(" · ")
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.common_action_delete))
            }
        }
    }
}

@Composable
private fun MatchesCard(
    matches: TranscriptMatches,
    query: String,
    onOpen: (cueIndex: Int?) -> Unit
) {
    val highlightBg = MaterialTheme.colorScheme.tertiaryContainer
    val highlightFg = MaterialTheme.colorScheme.onTertiaryContainer
    val hidden = matches.total - matches.hits.size

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(Modifier.padding(bottom = 8.dp)) {
            EpisodeHeader(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(null) }
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
                bundle = matches.bundle
            )
            matches.hits.forEach { hit ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(hit.cueIndex) }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = formatPlayerTime(hit.startMs, matches.bundle.episode.duration * 1000L),
                        style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = remember(hit.text, query, highlightBg, highlightFg) {
                            buildHighlightedText(hit.text, query, highlightBg, highlightFg)
                        },
                        style = Typography.bodyMedium
                    )
                }
            }
            if (hidden > 0) Text(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                text = pluralStringResource(R.plurals.transcripts_more, hidden, hidden),
                style = Typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EpisodeHeader(
    bundle: PodcastEpisodeBundle?,
    modifier: Modifier = Modifier,
    detail: String? = null
) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ShimmerAsyncImage(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp)),
            model = bundle?.episode?.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholderColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = bundle?.episode?.title ?: stringResource(R.string.moment_episode_missing),
                style = Typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (bundle != null) Text(
                text = bundle.episode.podcastTitle,
                style = Typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (detail != null) Text(
                text = detail,
                style = Typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
