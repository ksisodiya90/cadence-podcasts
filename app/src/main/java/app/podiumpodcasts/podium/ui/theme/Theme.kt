package app.podiumpodcasts.podium.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.podiumpodcasts.podium.AppAccentPalette
import app.podiumpodcasts.podium.AppThemeMode
import com.materialkolor.rememberDynamicColorScheme

val LocalIsDarkTheme = compositionLocalOf { false }

private fun ColorScheme.withNeutralAmoledSurfaces(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color(0xFF07070A),
    surfaceContainerLow = Color(0xFF101015),
    surfaceContainer = Color(0xFF16161D),
    surfaceContainerHigh = Color(0xFF1E1E27),
    surfaceContainerHighest = Color(0xFF272733),
    outlineVariant = Color(0xFF2C2C38)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PodiumTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    amoledBlack: Boolean = false,
    accentPalette: AppAccentPalette = AppAccentPalette.CORAL,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    // Keep system status bar & nav bar icons crisp when toggling Light / Dark mode
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    val useWallpaperDynamic =
        accentPalette == AppAccentPalette.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val seed = if (accentPalette.seedArgb != 0) {
        Color(accentPalette.seedArgb)
    } else {
        Color(AppAccentPalette.CORAL.seedArgb)
    }

    val baseScheme = if (useWallpaperDynamic) {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        rememberDynamicColorScheme(
            seedColor = seed,
            isDark = darkTheme,
            isAmoled = darkTheme && amoledBlack
        )
    }

    val finalScheme = if (darkTheme && amoledBlack) {
        baseScheme.withNeutralAmoledSurfaces()
    } else {
        baseScheme
    }

    // Single unconditional theme wrapper guarantees Main() is never torn down or recreated when toggling themes!
    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialExpressiveTheme(
            colorScheme = finalScheme,
            typography = Typography,
            content = content
        )
    }
}