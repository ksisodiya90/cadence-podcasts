package app.podiumpodcasts.podium.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.podiumpodcasts.podium.AppThemeMode
import app.podiumpodcasts.podium.ui.theme.Typography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CadenceSplashOverlay(
    themeMode: AppThemeMode,
    amoledBlack: Boolean,
    onFinished: () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val warmCream = Color(0xFFFFF5F0)
    val luminousPeach = Color(0xFFFFD6C4)
    val arcColor = if (isDark) Color(0xFFE85A46) else warmCream

    val baseDark = if (amoledBlack) Color.Black else Color(0xFF14100F)
    val backgroundBrush = if (isDark) {
        Brush.radialGradient(
            colors = listOf(Color(0xFF26100D), baseDark),
            radius = 750f
        )
    } else {
        Brush.radialGradient(
            colors = listOf(Color(0xFFD94B38), Color(0xFFC83E2B), Color(0xFFB53120)),
            radius = 1200f
        )
    }

    val arcProgress = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.88f) }
    val bar1Progress = remember { Animatable(0f) }
    val bar2Progress = remember { Animatable(0f) }
    val bar3Progress = remember { Animatable(0f) }
    val bar3Pulse = remember { Animatable(1f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val wordmarkOffsetY = remember { Animatable(24f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        val barSpring = spring<Float>(
            dampingRatio = 0.58f,
            stiffness = 520f
        )

        // 0ms -> 320ms: "C" arc sweep + gentle scale settle
        launch {
            arcProgress.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 420f))
        }

        // 140ms / 205ms / 270ms: Staggered 3-bar cadence entrance
        launch {
            delay(140)
            bar1Progress.animateTo(1f, barSpring)
        }
        launch {
            delay(205)
            bar2Progress.animateTo(1f, barSpring)
        }
        launch {
            delay(270)
            bar3Progress.animateTo(1f, barSpring)
        }

        // 440ms -> 660ms: Subtle active word-sync pulse on leading Peach bar
        launch {
            delay(440)
            bar3Pulse.animateTo(1.22f, tween(durationMillis = 110, easing = FastOutSlowInEasing))
            bar3Pulse.animateTo(1f, tween(durationMillis = 110, easing = FastOutSlowInEasing))
        }

        // 260ms -> 540ms: "Cadence" wordmark glide-in
        launch {
            delay(260)
            launch { wordmarkAlpha.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing)) }
            launch { wordmarkOffsetY.animateTo(0f, tween(durationMillis = 280, easing = FastOutSlowInEasing)) }
        }

        // 1220ms -> 1500ms: Expressive dissolve & lift into Main (1.5s total)
        delay(1220)
        launch { exitAlpha.animateTo(0f, tween(durationMillis = 280, easing = FastOutSlowInEasing)) }
        launch { exitScale.animateTo(1.06f, tween(durationMillis = 280, easing = FastOutSlowInEasing)) }
        delay(280)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(backgroundBrush),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                val combinedScale = logoScale.value * exitScale.value
                scaleX = combinedScale
                scaleY = combinedScale
            }
        ) {
            Canvas(modifier = Modifier.size(128.dp)) {
                val s = size.minDimension / 108f
                val cx = 54f * s
                val cy = 54f * s

                val arcRadius = 20.5f * s
                val arcStroke = 9.5f * s
                if (arcProgress.value > 0.01f) {
                    drawArc(
                        color = arcColor,
                        startAngle = -45f,
                        sweepAngle = -270f * arcProgress.value,
                        useCenter = false,
                        topLeft = Offset(cx - arcRadius, cy - arcRadius),
                        size = Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = arcStroke, cap = StrokeCap.Round)
                    )
                }

                val barStroke = 5.5f * s

                fun drawCadenceBar(xUnit: Float, halfLenUnit: Float, progress: Float, color: Color) {
                    val p = progress.coerceAtLeast(0f)
                    if (p <= 0.01f) return
                    val x = xUnit * s
                    val halfH = halfLenUnit * p * s
                    drawLine(
                        color = color,
                        start = Offset(x, cy - halfH),
                        end = Offset(x, cy + halfH),
                        strokeWidth = barStroke,
                        cap = StrokeCap.Round
                    )
                }

                drawCadenceBar(46.5f, 4.0f, bar1Progress.value, warmCream)
                drawCadenceBar(55.5f, 8.5f, bar2Progress.value, warmCream)
                drawCadenceBar(64.5f, 4.0f * bar3Pulse.value, bar3Progress.value, luminousPeach)
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Cadence",
                style = Typography.headlineMedium.copy(
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                ),
                color = warmCream,
                modifier = Modifier.graphicsLayer {
                    alpha = wordmarkAlpha.value
                    translationY = wordmarkOffsetY.value
                }
            )
        }
    }
}
