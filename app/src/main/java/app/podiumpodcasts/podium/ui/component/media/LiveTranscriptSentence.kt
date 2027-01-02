package app.podiumpodcasts.podium.ui.component.media

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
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

/** The phrase being spoken right now, lighting up word by word. A tap opens the full transcript. */
@Composable
internal fun LiveTranscriptSentence(
    vm: MediaPlayerViewModel,
    cues: List<TranscriptCue>,
    palette: VibrantShowPalette,
    compactHeight: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val largeText = LocalDensity.current.fontScale > 1.3f
    val maxChars = if (compactHeight || largeText) 40 else 60
    val phrases = remember(cues, maxChars) { liveTranscriptPhrases(cues, maxChars) }

    // Smaller text needs more contrast
    val upcomingAlpha = if (compactHeight) 0.90f else 0.75f

    val progressState = vm.getProgressState()
    val durationMs = vm.currentDuration
    val positionMs by remember(durationMs) {
        derivedStateOf { (progressState.value * durationMs).toLong() + WORD_LEAD_MS }
    }
    val current by remember(phrases, durationMs) {
        derivedStateOf {
            phrases.lastOrNull { it.startMs <= positionMs }
                ?.takeIf { positionMs <= it.endMs + CLEAR_AFTER_MS }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .semantics { role = Role.Button }
            .bouncyClickable(pressedScale = 0.98f, onClick = onExpand)
            .padding(vertical = if (compactHeight) 4.dp else 8.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            modifier = Modifier.clearAndSetSemantics { contentDescription = "Open full transcript" },
            targetState = current,
            transitionSpec = {
                fadeIn(tween(150, delayMillis = 90)) togetherWith fadeOut(tween(90)) using null
            },
            label = "liveTranscriptSentence"
        ) { phrase ->
            Text(
                modifier = Modifier.fillMaxWidth(),
                text = buildAnnotatedString {
                    phrase?.words?.forEachIndexed { index, word ->
                        if (index > 0) append(" ")
                        val spoken = word.startMs <= positionMs
                        withStyle(SpanStyle(palette.onBackdrop.copy(alpha = if (spoken) 1f else upcomingAlpha))) {
                            append(word.word)
                        }
                    }
                },
                style = Typography.titleLarge.copy(
                    fontSize = if (compactHeight) 16.sp else 20.sp,
                    lineHeight = if (compactHeight) 22.sp else 26.sp,
                    fontWeight = FontWeight.Bold,
                    lineBreak = LineBreak.Heading
                ),
                textAlign = TextAlign.Center,
                minLines = 2,
                maxLines = if (compactHeight && !largeText) 2 else 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
