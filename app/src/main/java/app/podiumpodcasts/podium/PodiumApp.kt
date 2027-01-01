package app.podiumpodcasts.podium

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.podiumpodcasts.podium.ui.DeepLink
import app.podiumpodcasts.podium.ui.Main
import app.podiumpodcasts.podium.ui.component.CadenceSplashOverlay
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.theme.PodiumTheme

@Composable
fun PodiumApp(
    deepLink: DeepLink?
) {
    val settingsRepository = LocalSettingsRepository.current
    val themeMode by settingsRepository.appearance.themeMode.collectAsState(AppThemeMode.SYSTEM)
    val amoledBlack by settingsRepository.appearance.amoledBlack.collectAsState(false)
    val accentPalette by settingsRepository.appearance.accentPalette.collectAsState(AppAccentPalette.CORAL)

    var showSplash by rememberSaveable { mutableStateOf(true) }

    PodiumTheme(
        themeMode = themeMode,
        amoledBlack = amoledBlack,
        accentPalette = accentPalette
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Main(deepLink)

            if (showSplash) {
                CadenceSplashOverlay(
                    themeMode = themeMode,
                    amoledBlack = amoledBlack,
                    onFinished = { showSplash = false }
                )
            }
        }
    }
}