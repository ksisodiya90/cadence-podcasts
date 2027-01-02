package app.podiumpodcasts.podium.ui.component.media

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.podiumpodcasts.podium.api.rss.TranscriptCue
import app.podiumpodcasts.podium.ui.component.common.VibrantShowPalette
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel

private const val WORD_LEAD_MS = 80L
private const val CLEAR_AFTER_MS = 4_000L
private val SENTENCE_GAP = 6.dp

/**
 * Up to [sentences] sentences around the one being spoken, lighting up word by word. They stay still
 * until all are spoken, then the next ones fade in. A tap opens the full transcript.
 */
@Composable
internal fun LiveTranscriptSentence(
    vm: MediaPlayerViewModel,
    cues: List<TranscriptCue>,
    palette: VibrantShowPalette,
    compactHeight: Boolean,
    sentences: Int,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val largeText = LocalDensity.current.fontScale > 1.3f
    val maxChars = if (compactHeight || largeText) 40 else 60
    val fontSize = if (compactHeight) 16.sp else if (sentences > 1) 18.sp else 20.sp
    val lineHeight = fontSize * 1.3f

    // Smaller text needs more contrast
    val upcomingAlpha = if (compactHeight || sentences > 1) 0.90f else 0.75f

    val progressState = vm.getProgressState()
    val durationMs = vm.currentDuration
    val positionMs by remember(durationMs) {
        derivedStateOf { (progressState.value * durationMs).toLong() + WORD_LEAD_MS }
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .semantics { role = Role.Button }
            .bouncyClickable(pressedScale = 0.98f, onClick = onExpand)
            .padding(vertical = if (compactHeight) 4.dp else 8.dp),
        contentAlignment = Alignment.Center
    ) {
        // As many of the chosen sentences as fit without covering the top buttons
        val sentenceHeight = with(LocalDensity.current) { lineHeight.toDp() } * (if (largeText) 3 else 2)
        val visible = ((maxHeight + SENTENCE_GAP) / (sentenceHeight + SENTENCE_GAP)).toInt().coerceIn(1, sentences)
        val pages = remember(cues, maxChars, visible) {
            liveTranscriptPhrases(cues, maxChars).chunked(visible)
        }
        val current by remember(pages, durationMs) {
            derivedStateOf {
                pages.lastOrNull { it.first().startMs <= positionMs }
                    ?.takeIf { positionMs <= it.last().endMs + CLEAR_AFTER_MS }
            }
        }

        AnimatedContent(
            modifier = Modifier.clearAndSetSemantics { contentDescription = "Open full transcript" },
            targetState = current,
            transitionSpec = {
                fadeIn(tween(150, delayMillis = 90)) togetherWith fadeOut(tween(90)) using null
            },
            label = "liveTranscriptSentence"
        ) { page ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = with(LocalDensity.current) { lineHeight.toDp() } * (2 * visible)),
                verticalArrangement = Arrangement.spacedBy(SENTENCE_GAP, Alignment.CenterVertically)
            ) {
                page?.forEach { phrase ->
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = buildAnnotatedString {
                            phrase.words.forEachIndexed { index, word ->
                                if (index > 0) append(" ")
                                val spoken = word.startMs <= positionMs
                                withStyle(SpanStyle(palette.onBackdrop.copy(alpha = if (spoken) 1f else upcomingAlpha))) {
                                    append(word.word)
                                }
                            }
                        },
                        style = Typography.titleLarge.copy(
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            fontWeight = FontWeight.Bold,
                            lineBreak = LineBreak.Heading
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = if (compactHeight && !largeText) 2 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
