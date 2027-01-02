package app.podiumpodcasts.podium.ui.view.model

import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeBundle
import app.podiumpodcasts.podium.api.db.model.PodcastModel
import app.podiumpodcasts.podium.ui.component.DetailsList
import app.podiumpodcasts.podium.ui.component.DetailsListItemModel
import app.podiumpodcasts.podium.ui.component.common.BackButton
import app.podiumpodcasts.podium.ui.component.common.ExpandableText
import app.podiumpodcasts.podium.ui.component.media.FloatingMediaPlayerSpacer
import app.podiumpodcasts.podium.ui.component.model.ContentFavoriteButton
import app.podiumpodcasts.podium.ui.component.model.ContentSaveToListButton
import app.podiumpodcasts.podium.ui.component.model.episode.PodcastEpisodeDownloadButton
import app.podiumpodcasts.podium.ui.component.model.episode.PodcastEpisodeMarkAsPlayedButton
import app.podiumpodcasts.podium.ui.component.model.episode.PodcastEpisodePlayButton
import app.podiumpodcasts.podium.ui.dialog.ShimmerAsyncImage
import app.podiumpodcasts.podium.ui.formatEpisodePlayTime
import app.podiumpodcasts.podium.ui.formatPubDate
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.utils.sha256
import dev.chrisbanes.haze.hazeEffect

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PodcastEpisodeDetailView(
    bundle: PodcastEpisodeBundle,
    parent: PodcastModel?,
    showParentLink: Boolean = false,
    backgroundColor: Color = MaterialTheme.colorScheme.background,
    onShowParent: () -> Unit = { },
    onBack: () -> Unit
) {
    val episode = bundle.episode

    val episodeContext = LocalContext.current
    var episodeExtras by remember(episode.id) {
        mutableStateOf(app.podiumpodcasts.podium.api.rss.EpisodeExtras())
    }
    val localStates by app.podiumpodcasts.podium.api.transcription.LocalTranscriptStore.states.collectAsState()
    val localStoreVersion by app.podiumpodcasts.podium.api.transcription.LocalTranscriptStore.storeVersion.collectAsState()
    val localState = localStates[episode.id]
        ?: app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState.Idle

    androidx.compose.runtime.LaunchedEffect(episode.id, episode.origin, localStoreVersion) {
        if (episode.origin.isNotBlank()) {
            val localFile = java.io.File(
                java.io.File(java.io.File(episodeContext.noBackupFilesDir, "downloads"), episode.origin.sha256()),
                episode.audioUrl.sha256()
            )
            episodeExtras = app.podiumpodcasts.podium.api.rss.EpisodeExtrasRepository.loadEpisodeExtras(
                episodeId = episode.id,
                originUrl = episode.origin,
                audioUrl = episode.audioUrl,
                episodeTitle = episode.title,
                description = episode.description,
                localAudioFile = localFile,
                appContext = episodeContext.applicationContext
            )
        }
    }

    var readTranscript by rememberSaveable(episode.id) { mutableStateOf(false) }
    val pageScroll = rememberScrollState()

    AnimatedContent(readTranscript && episodeExtras.transcriptCues.isNotEmpty()) { reading ->
        if (reading) TranscriptReader(
            bundle = bundle,
            imageUrl = episode.imageUrl ?: parent?.imageUrl,
            extras = episodeExtras,
            backgroundColor = backgroundColor,
            onBack = { readTranscript = false }
        ) else EpisodePage(
            bundle = bundle,
            parent = parent,
            showParentLink = showParentLink,
            backgroundColor = backgroundColor,
            scrollState = pageScroll,
            episodeExtras = episodeExtras,
            localState = localState,
            onReadTranscript = { readTranscript = true },
            onShowParent = onShowParent,
            onBack = onBack
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EpisodePage(
    bundle: PodcastEpisodeBundle,
    parent: PodcastModel?,
    showParentLink: Boolean,
    backgroundColor: Color,
    scrollState: ScrollState,
    episodeExtras: app.podiumpodcasts.podium.api.rss.EpisodeExtras,
    localState: app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState,
    onReadTranscript: () -> Unit,
    onShowParent: () -> Unit,
    onBack: () -> Unit
) {
    val uriHandler = LocalUriHandler.current

    val episode = bundle.episode

    val BACKDROP_SIZE = 200.dp

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    BackButton {
                        onBack()
                    }
                },
                actions = {
                    if(showParentLink) FilledIconButton(
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        onClick = {
                            onShowParent()
                        }
                    ) {
                        ShimmerAsyncImage(
                            modifier = Modifier
                                .size(IconButtonDefaults.mediumIconSize)
                                .clip(CircleShape),

                            model = parent?.imageUrl,
                            contentDescription = stringResource(R.string.common_cover_image)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                ),
                title = { }
            )
        },
        containerColor = backgroundColor
    ) { insets ->
        Box {
            ShimmerAsyncImage(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(insets.calculateTopPadding() + BACKDROP_SIZE)
                    .hazeEffect(),

                model = episode.imageUrl ?: parent?.imageUrl,
                contentDescription = null,

                contentScale = ContentScale.Crop,
                placeholderColor = MaterialTheme.colorScheme.surfaceContainer
            )

            Box(
                Modifier.verticalScroll(
                    state = scrollState
                )
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(insets.calculateTopPadding() + BACKDROP_SIZE)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    backgroundColor
                                )
                            )
                        )
                ) {
                    ShimmerAsyncImage(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(128.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = RoundedCornerShape(16.dp),
                                clip = true
                            ),

                        model = episode.imageUrl ?: parent?.imageUrl,
                        contentDescription = null,

                        contentScale = ContentScale.Crop,
                        placeholderColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }

                Column(
                    Modifier.padding(insets)
                ) {
                    Spacer(Modifier.height(BACKDROP_SIZE))

                    Column(
                        Modifier.background(backgroundColor)
                    ) {
                        Spacer(Modifier.height(12.dp))

                        SelectionContainer(
                            Modifier
                                .padding(horizontal = 16.dp)
                        ) {
                            Column {
                                ExpandableText(
                                    text = episode.title,
                                    autoSize = TextAutoSize.StepBased(
                                        minFontSize = 20.sp,
                                        maxFontSize = 24.sp
                                    ),
                                    minAutoSize = 20.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    style = Typography.headlineSmall.copy(
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        lineHeight = 29.sp
                                    )
                                )

                                Spacer(Modifier.height(8.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                                ) {
                                    AnimatedVisibility(
                                        visible = bundle.episode.new,
                                        enter = fadeIn() + expandIn(
                                            expandFrom = Alignment.CenterStart
                                        ),
                                        exit = fadeOut() + shrinkOut(
                                            shrinkTowards = Alignment.CenterStart
                                        )
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ) {
                                            Text(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                text = stringResource(R.string.common_new_uppercase),
                                                style = Typography.labelSmall.copy(
                                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                                )
                                            )
                                        }
                                    }

                                    Text(
                                        text = formatPubDate(LocalContext.current, episode.pubDate),
                                        style = Typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                        ) {
                            PodcastEpisodePlayButton(
                                modifier = Modifier.weight(1f),
                                bundle = bundle,
                                colors = ToggleButtonDefaults.toggleButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                                    checkedContentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )

                            PodcastEpisodeMarkAsPlayedButton(
                                bundle = bundle,
                                colors = IconButtonDefaults.filledIconToggleButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                                    checkedContentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )

                            PodcastEpisodeDownloadButton(
                                icon = true,
                                bundle = bundle,
                                iconColors = IconButtonDefaults.filledIconToggleButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )

                            ContentSaveToListButton(
                                contentId = episode.id,
                                isPodcast = false,
                                iconOnly = true,
                                iconColors = IconButtonDefaults.filledIconToggleButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )

                            ContentFavoriteButton(
                                contentId = episode.id,
                                isPodcast = false,
                                colors = IconButtonDefaults.filledIconToggleButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }

                        Column(
                            Modifier.padding(16.dp)
                        ) {
                            val episodeContext = LocalContext.current

                            val hasTranscript = episodeExtras.transcriptCues.isNotEmpty()

                            // Compact On-Device Transcription & Logical Chapters Card
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable(enabled = hasTranscript || !localState.isActive) {
                                        if (hasTranscript) onReadTranscript()
                                        else app.podiumpodcasts.podium.api.transcription.LocalTranscriptionWorker.enqueue(
                                            context = episodeContext.applicationContext,
                                            episodeId = episode.id,
                                            episodeTitle = episode.title
                                        )
                                    },
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                androidx.compose.material3.Icon(
                                                    imageVector = androidx.compose.material.icons.Icons.Rounded.AutoAwesome,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = when {
                                                    localState is app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState.DownloadingModel ->
                                                        "Downloading speech model (${localState.downloadedMb.toInt()}/${localState.totalMb.toInt()} MB)"
                                                    localState is app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState.DownloadingAudio ->
                                                        "Downloading episode audio…"
                                                    localState is app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState.Transcribing ->
                                                        "Transcribing locally · ${(localState.progress * 100).toInt()}%"
                                                    localState is app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState.GeneratingChapters ->
                                                        "Building logical chapters…"
                                                    hasTranscript ->
                                                        "Read transcript" + if (episodeExtras.chapters.isNotEmpty()) " · ${episodeExtras.chapters.size} chapters" else ""
                                                    bundle.download != null ->
                                                        "Transcribe Locally (On-Device)"
                                                    else ->
                                                        "Download & Transcribe Locally"
                                                },
                                                style = Typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = when {
                                                    localState is app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState.Error ->
                                                        "${localState.stage}: ${localState.message}" + if (hasTranscript) "" else " (Tap to retry)"
                                                    episodeExtras.isLocalTranscript ->
                                                        "Made on this phone · word-by-word sync"
                                                    hasTranscript ->
                                                        "Provided by podcast feed"
                                                    else ->
                                                        "100% private · Word-by-word sync + logical chapters"
                                                },
                                                style = Typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        if (localState.isActive) {
                                            Surface(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        app.podiumpodcasts.podium.api.transcription.LocalTranscriptionWorker.cancel(
                                                            context = episodeContext.applicationContext,
                                                            episodeId = episode.id
                                                        )
                                                    },
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                                            ) {
                                                Text(
                                                    text = "Cancel",
                                                    style = Typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        } else {
                                            androidx.compose.material3.Icon(
                                                imageVector = androidx.compose.material.icons.Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    if (localState is app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState.Transcribing) {
                                        androidx.compose.material3.LinearProgressIndicator(
                                            progress = { localState.progress.coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else if (localState.isActive) {
                                        androidx.compose.material3.LinearProgressIndicator(
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))

                            if (episodeExtras.people.isNotEmpty()) {
                                Text(
                                    text = "Hosts & Guests",
                                    style = Typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                                ) {
                                    episodeExtras.people.forEach { person ->
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surface,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.clickable(enabled = !person.linkUrl.isNullOrBlank()) {
                                                person.linkUrl?.let { url ->
                                                    runCatching { uriHandler.openUri(url) }
                                                }
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (!person.imageUrl.isNullOrBlank()) {
                                                    ShimmerAsyncImage(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clip(CircleShape),
                                                        model = person.imageUrl,
                                                        contentDescription = person.name,
                                                        contentScale = ContentScale.Crop
                                                    )
                                                }
                                                Text(
                                                    text = if (person.role.isNotBlank()) "${person.name} · ${person.role}" else person.name,
                                                    style = Typography.labelMedium,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                            }

                            if (episodeExtras.funding.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                                ) {
                                    episodeExtras.funding.forEach { fund ->
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.clickable {
                                                runCatching { uriHandler.openUri(fund.url) }
                                            }
                                        ) {
                                            Text(
                                                text = fund.label,
                                                style = Typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                            }

                            var canExpandDescription by remember { mutableStateOf(false) }
                            var expandDescription by remember { mutableStateOf(false) }

                            val parsedEpisodeDescription = remember(episode.description) {
                                runCatching {
                                    AnnotatedString.fromHtml(
                                        htmlString = episode.description.replace("\n", "<br>")
                                    )
                                }.getOrElse { AnnotatedString(episode.description) }
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable(canExpandDescription || expandDescription) {
                                        expandDescription = !expandDescription
                                    },
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                SelectionContainer(
                                    Modifier.padding(16.dp)
                                ) {
                                    AnimatedContent(expandDescription) {
                                        when(it) {
                                            true -> Text(
                                                text = parsedEpisodeDescription
                                            )

                                            false -> Text(
                                                text = parsedEpisodeDescription,
                                                maxLines = 5,
                                                overflow = TextOverflow.Ellipsis,
                                                onTextLayout = { result ->
                                                    canExpandDescription = result.hasVisualOverflow
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            DetailsList(
                                items = listOf(
                                    DetailsListItemModel(
                                        icon = Icons.Rounded.Person,
                                        label = R.string.common_author,
                                        value = episode.author
                                    ),
                                    DetailsListItemModel(
                                        icon = Icons.Rounded.AccessTime,
                                        label = R.string.common_duration,
                                        value = formatEpisodePlayTime(
                                            context = LocalContext.current,
                                            duration = episode.duration
                                        )
                                    ),
                                    DetailsListItemModel(
                                        icon = Icons.Rounded.Link,
                                        label = R.string.common_source,
                                        value = episode.link,
                                        onClick = {
                                            uriHandler.openUri(episode.link)
                                        }
                                    ),
                                    DetailsListItemModel(
                                        icon = Icons.Rounded.RssFeed,
                                        label = R.string.common_rss_feed,
                                        value = episode.origin
                                    ),
                                    DetailsListItemModel(
                                        icon = Icons.Rounded.AudioFile,
                                        label = R.string.common_audio_file,
                                        value = episode.audioUrl,
                                        onClick = {
                                            uriHandler.openUri(episode.audioUrl)
                                        }
                                    ),
                                    DetailsListItemModel(
                                        icon = Icons.AutoMirrored.Rounded.Label,
                                        label = R.string.common_guid,
                                        value = episode.guid
                                    )
                                )
                            )
                        }
                    }

                    FloatingMediaPlayerSpacer()
                }
            }
        }
    }
}