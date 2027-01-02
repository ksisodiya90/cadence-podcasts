package app.podiumpodcasts.podium.ui.component.model.episode

import androidx.compose.foundation.border

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeBundle
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.component.model.ContentFavoriteButton
import app.podiumpodcasts.podium.ui.formatPubDate
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.theme.LocalIsDarkTheme
import app.podiumpodcasts.podium.ui.theme.Typography
import coil3.compose.AsyncImage

private data class EpisodeCardPalette(
    val container: Color,
    val titleColor: Color,
    val bodyColor: Color,
    val playButtonBg: Color,
    val playButtonFg: Color,
    val playButtonPlayedBg: Color,
    val tonalIconBg: Color,
    val tonalIconFg: Color
)

private fun deriveCardPalette(
    seedInt: Int,
    isDark: Boolean,
    fallbackContainer: Color,
    fallbackTitle: Color,
    fallbackBody: Color,
    fallbackPrimary: Color,
    fallbackOnPrimary: Color,
    fallbackTonalBg: Color,
    fallbackTonalFg: Color
): EpisodeCardPalette {
    if (seedInt == 0 || seedInt == 1) {
        return EpisodeCardPalette(
            container = fallbackContainer,
            titleColor = fallbackTitle,
            bodyColor = fallbackBody,
            playButtonBg = fallbackPrimary,
            playButtonFg = fallbackOnPrimary,
            playButtonPlayedBg = fallbackPrimary.copy(alpha = 0.72f),
            tonalIconBg = fallbackTonalBg,
            tonalIconFg = fallbackTonalFg
        )
    }

    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(Color(seedInt).toArgb(), hsv)
    val hue = hsv[0]
    val rawSat = hsv[1]
    val effectiveSat = if (rawSat < 0.08f) 0.08f else rawSat

    return if (isDark) {
        val cardBg = Color(AndroidColor.HSVToColor(floatArrayOf(hue, effectiveSat.coerceIn(0.18f, 0.36f), 0.19f)))
        val playBg = Color(AndroidColor.HSVToColor(floatArrayOf(hue, effectiveSat.coerceIn(0.45f, 0.72f), 0.72f)))
        val playFg = if (playBg.luminance() > 0.28f) Color(0xFF111418) else Color.White
        val tonalBg = Color(AndroidColor.HSVToColor(floatArrayOf(hue, effectiveSat.coerceIn(0.20f, 0.38f), 0.28f)))
        EpisodeCardPalette(
            container = cardBg,
            titleColor = Color(0xFFF5F3F8),
            bodyColor = Color(0xFFD0CDD8),
            playButtonBg = playBg,
            playButtonFg = playFg,
            playButtonPlayedBg = playBg.copy(alpha = 0.70f),
            tonalIconBg = tonalBg,
            tonalIconFg = Color(0xFFECE9F3)
        )
    } else {
        // Soft airy pastel card + rich saturated primary Play pill (matching screenshot Code Switch / Short Wave)
        val cardBg = Color(AndroidColor.HSVToColor(floatArrayOf(hue, effectiveSat.coerceIn(0.12f, 0.22f), 0.96f)))
        val playBg = Color(AndroidColor.HSVToColor(floatArrayOf(hue, effectiveSat.coerceIn(0.50f, 0.78f), 0.50f)))
        val playFg = Color.White
        val tonalBg = Color(AndroidColor.HSVToColor(floatArrayOf(hue, effectiveSat.coerceIn(0.16f, 0.28f), 0.89f)))
        val inkColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, effectiveSat.coerceIn(0.25f, 0.45f), 0.20f)))
        EpisodeCardPalette(
            container = cardBg,
            titleColor = Color(0xFF18161E),
            bodyColor = Color(0xFF474450),
            playButtonBg = playBg,
            playButtonFg = playFg,
            playButtonPlayedBg = Color(AndroidColor.HSVToColor(floatArrayOf(hue, effectiveSat.coerceIn(0.35f, 0.58f), 0.38f))),
            tonalIconBg = tonalBg,
            tonalIconFg = inkColor
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PodcastEpisodeListItem(
    modifier: Modifier = Modifier,
    bundle: PodcastEpisodeBundle,
    overlineText: String = formatPubDate(LocalContext.current, bundle.episode.pubDate),
    titleText: String = bundle.episode.title,
    descriptionText: String = bundle.episode.description,
    leadingContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable () -> Unit = { },
    index: Int = 0,
    count: Int = 0,
    colors: ListItemColors = ListItemDefaults.segmentedColors(),
    onClick: () -> Unit
) {
    val settingsRepository = LocalSettingsRepository.current
    val enableArtworkColors by settingsRepository.appearance.enableArtworkColors.collectAsState(true)
    val isDark = LocalIsDarkTheme.current

    val fallbackContainer = MaterialTheme.colorScheme.surfaceContainerLow
    val fallbackTitle = MaterialTheme.colorScheme.onSurface
    val fallbackBody = MaterialTheme.colorScheme.onSurfaceVariant
    val fallbackPrimary = MaterialTheme.colorScheme.primary
    val fallbackOnPrimary = MaterialTheme.colorScheme.onPrimary
    val fallbackTonalBg = MaterialTheme.colorScheme.secondaryContainer
    val fallbackTonalFg = MaterialTheme.colorScheme.onSecondaryContainer

    val seedColor = if (enableArtworkColors) bundle.episode.imageSeedColor else 0
    val cardPalette = remember(
        seedColor,
        isDark,
        fallbackContainer,
        fallbackPrimary
    ) {
        deriveCardPalette(
            seedInt = seedColor,
            isDark = isDark,
            fallbackContainer = fallbackContainer,
            fallbackTitle = fallbackTitle,
            fallbackBody = fallbackBody,
            fallbackPrimary = fallbackPrimary,
            fallbackOnPrimary = fallbackOnPrimary,
            fallbackTonalBg = fallbackTonalBg,
            fallbackTonalFg = fallbackTonalFg
        )
    }

    // Cache HTML parsing across recompositions so LazyColumn scrolling stays 60/120fps smooth
    val parsedDescription = remember(descriptionText) {
        val cleaned = descriptionText.trim()
        if (cleaned.isEmpty()) {
            AnnotatedString("")
        } else {
            runCatching {
                AnnotatedString.fromHtml(
                    htmlString = cleaned.replace("\n", "<br>")
                )
            }.getOrElse { AnnotatedString(cleaned) }
        }
    }

    val cardShape = RoundedCornerShape(24.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .bouncyClickable(pressedScale = 0.975f, onClick = onClick),
        shape = cardShape,
        color = cardPalette.container,
        contentColor = cardPalette.titleColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Top Row: Leading artwork + Show/Date kicker + Bold Title + Right tonal favorite/trailing button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (leadingContent != null) {
                    leadingContent()
                } else {
                    app.podiumpodcasts.podium.ui.dialog.ShimmerAsyncImage(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                width = 0.75.dp,
                                color = cardPalette.titleColor.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(16.dp)
                            ),
                        model = bundle.episode.imageUrl,
                        contentScale = ContentScale.Crop,
                        contentDescription = stringResource(R.string.common_cover_image),
                        placeholderColor = cardPalette.tonalIconBg
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AnimatedVisibility(
                            visible = bundle.episode.new,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = cardPalette.playButtonBg,
                                contentColor = cardPalette.playButtonFg
                            ) {
                                Text(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    text = stringResource(R.string.common_new_uppercase),
                                    style = Typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp
                                    )
                                )
                            }
                        }

                        val kicker = remember(bundle.episode.podcastTitle, overlineText) {
                            if (bundle.episode.podcastTitle.isNotBlank()) {
                                "${bundle.episode.podcastTitle} · $overlineText"
                            } else {
                                overlineText
                            }
                        }
                        Text(
                            text = kicker,
                            style = Typography.labelMedium.copy(
                                color = cardPalette.bodyColor,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = titleText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = Typography.titleMediumEmphasized.copy(
                            color = cardPalette.titleColor,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 20.sp
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    trailingContent()
                    ContentFavoriteButton(
                        contentId = bundle.episode.id,
                        isPodcast = false,
                        colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                            containerColor = cardPalette.tonalIconBg,
                            contentColor = cardPalette.tonalIconFg,
                            checkedContainerColor = cardPalette.playButtonBg,
                            checkedContentColor = cardPalette.playButtonFg
                        )
                    )
                }
            }

            // Description preview (3 lines, cached AnnotatedString)
            if (parsedDescription.text.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = parsedDescription,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    style = Typography.bodySmall.copy(
                        color = cardPalette.bodyColor,
                        lineHeight = 18.sp
                    )
                )
            }

            if (supportingContent != null) {
                Spacer(Modifier.height(6.dp))
                supportingContent()
            }

            Spacer(Modifier.height(14.dp))

            // Bottom Action Row: Wide Filled Play Pill (weight 1f) + Compact Tonal Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    PodcastEpisodePlayButton(
                        bundle = bundle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        colors = ToggleButtonDefaults.toggleButtonColors(
                            containerColor = cardPalette.playButtonBg,
                            contentColor = cardPalette.playButtonFg,
                            checkedContainerColor = cardPalette.playButtonPlayedBg,
                            checkedContentColor = cardPalette.playButtonFg
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                val harmonizedActionColors = IconButtonDefaults.filledIconToggleButtonColors(
                    containerColor = cardPalette.tonalIconBg,
                    contentColor = cardPalette.tonalIconFg,
                    checkedContainerColor = cardPalette.playButtonBg,
                    checkedContentColor = cardPalette.playButtonFg
                )

                PodcastEpisodeQueueButton(
                    bundle = bundle,
                    colors = harmonizedActionColors
                )

                PodcastEpisodeDownloadButton(
                    icon = true,
                    bundle = bundle,
                    iconColors = harmonizedActionColors
                )

                PodcastEpisodeMarkAsPlayedButton(
                    bundle = bundle,
                    colors = harmonizedActionColors
                )
            }
        }
    }
}