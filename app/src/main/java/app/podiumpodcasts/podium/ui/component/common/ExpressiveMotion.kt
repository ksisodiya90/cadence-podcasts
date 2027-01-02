package app.podiumpodcasts.podium.ui.component.common

import android.graphics.Color as AndroidColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tactile Material 3 Expressive spring bounce press modifier with built-in haptic feedback.
 * Scales cleanly to [pressedScale] on touch, fires a crisp haptic tick, and rebounds with a lively spring.
 */
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.92f,
    haptic: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val view = androidx.compose.ui.platform.LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.45f,
            stiffness = 560f
        ),
        label = "bouncyPressScale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                if (haptic) {
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                }
                onClick()
            }
        )
}

/**
 * Subtle 3-bar audio equalizer animation indicating active playback.
 */
@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    barWidth: Dp = 3.dp
) {
    val bars = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "eqBars")
        val b1 by transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(420, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "eq1"
        )
        val b2 by transition.animateFloat(
            initialValue = 0.95f,
            targetValue = 0.30f,
            animationSpec = infiniteRepeatable(
                animation = tween(560, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "eq2"
        )
        val b3 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.88f,
            animationSpec = infiniteRepeatable(
                animation = tween(480, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "eq3"
        )
        listOf(b1, b2, b3)
    } else {
        listOf(0.42f, 0.72f, 0.48f)
    }

    Row(
        modifier = modifier.height(height),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        bars.forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .fillMaxHeight(fraction.coerceIn(0.2f, 1f))
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

/**
 * Shared vibrant editorial palette derived in O(1) from podcast/episode artwork seed colors.
 * Produces rich full-bleed surfaces (coral red, deep navy, emerald green, warm ochre) with
 * guaranteed readable contrast and soft pastel pill accents matching the reference screens.
 */
@Immutable
data class VibrantShowPalette(
    val backdrop: Color,
    val onBackdrop: Color,
    val onBackdropMuted: Color,
    val pillContainer: Color,
    val pillContent: Color,
    val pillActiveContainer: Color,
    val pillActiveContent: Color,
    val darkChipContainer: Color,
    val darkChipContent: Color,
    val transportSideContainer: Color,
    val transportSideContent: Color,
    val transportCenterContainer: Color,
    val transportCenterContent: Color,
    val trackActive: Color,
    val trackInactive: Color,
    val miniPlayAccent: Color,
    val miniPlayOnAccent: Color
)

fun buildVibrantShowPalette(
    seedInt: Int?,
    enableArtworkColors: Boolean,
    fallbackColor: Color = Color(0xFF173A54)
): VibrantShowPalette {
    val baseColor = if (enableArtworkColors && seedInt != null && seedInt != 0 && seedInt != 1) {
        Color(seedInt)
    } else {
        fallbackColor
    }

    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(baseColor.toArgb(), hsv)
    val hue = hsv[0]
    val sat = hsv[1]
    val value = hsv[2]

    val isDeepMoody = value < 0.42f || sat < 0.16f

    val backdrop = if (isDeepMoody) {
        val deepHsv = floatArrayOf(
            hue,
            if (sat < 0.14f) 0.24f else sat.coerceIn(0.46f, 0.82f),
            value.coerceIn(0.14f, 0.25f)
        )
        Color(AndroidColor.HSVToColor(deepHsv))
    } else {
        val vibrantHsv = floatArrayOf(
            hue,
            sat.coerceIn(0.56f, 0.84f),
            value.coerceIn(0.50f, 0.72f)
        )
        // Yellow, green and teal look far brighter than red or blue at the same value: darken them
        // until the light text on top reaches 4.5:1.
        while (Color(AndroidColor.HSVToColor(vibrantHsv)).luminance() > 0.15f) vibrantHsv[2] -= 0.01f
        Color(AndroidColor.HSVToColor(vibrantHsv))
    }

    val onBackdrop = Color(0xFFFDFBFF)
    val onBackdropMuted = onBackdrop.copy(alpha = 0.92f)

    return if (isDeepMoody) {
        val accentLight = Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat.coerceIn(0.18f, 0.42f), 0.92f)))
        val accentMid = Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat.coerceIn(0.26f, 0.50f), 0.78f)))
        val deepInk = Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat.coerceIn(0.25f, 0.50f), 0.14f)))
        val slateButton = lerp(backdrop, accentMid, 0.24f)
        val centerButton = lerp(backdrop, accentLight, 0.86f)
        val pillBg = lerp(backdrop, accentMid, 0.24f)
        val darkChip = lerp(backdrop, Color.Black, 0.42f)
        VibrantShowPalette(
            backdrop = backdrop,
            onBackdrop = Color(0xFFF6FAF8),
            onBackdropMuted = lerp(Color.White, accentLight, 0.45f).copy(alpha = 0.78f),
            pillContainer = pillBg,
            pillContent = Color(0xFFF2F7F5),
            pillActiveContainer = lerp(backdrop, accentMid, 0.65f),
            pillActiveContent = deepInk,
            darkChipContainer = darkChip,
            darkChipContent = Color(0xFFF6FAF8),
            transportSideContainer = slateButton,
            transportSideContent = Color(0xFFF2F7F5),
            transportCenterContainer = centerButton,
            transportCenterContent = deepInk,
            trackActive = accentLight,
            trackInactive = Color(0xFFFFFFFF).copy(alpha = 0.26f),
            miniPlayAccent = lerp(backdrop, accentMid, 0.50f),
            miniPlayOnAccent = Color.White
        )
    } else {
        val softPastel = lerp(backdrop, Color.White, 0.70f)
        val sideGlass = lerp(backdrop, Color.White, 0.34f)
        val centerBright = lerp(backdrop, Color.White, 0.90f)
        val inkColor = lerp(backdrop, Color(0xFF120E10), 0.78f)
        val darkChip = lerp(backdrop, Color(0xFF0B0E12), 0.76f)
        val miniAccent = Color(
            AndroidColor.HSVToColor(
                floatArrayOf(hue, sat.coerceIn(0.32f, 0.56f), 0.56f)
            )
        )
        VibrantShowPalette(
            backdrop = backdrop,
            onBackdrop = onBackdrop,
            onBackdropMuted = onBackdropMuted,
            pillContainer = softPastel,
            pillContent = inkColor,
            pillActiveContainer = Color.White,
            pillActiveContent = inkColor,
            darkChipContainer = darkChip,
            darkChipContent = Color(0xFFFDFBFF),
            transportSideContainer = sideGlass,
            transportSideContent = if (sideGlass.luminance() > 0.30f) inkColor else Color.White,
            transportCenterContainer = centerBright,
            transportCenterContent = inkColor,
            trackActive = onBackdrop,
            trackInactive = onBackdrop.copy(alpha = 0.30f),
            miniPlayAccent = miniAccent,
            miniPlayOnAccent = Color.White
        )
    }
}
