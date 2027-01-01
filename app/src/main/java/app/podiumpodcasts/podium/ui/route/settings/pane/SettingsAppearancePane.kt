package app.podiumpodcasts.podium.ui.route.settings.pane

import android.annotation.SuppressLint
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AppRegistration
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.podiumpodcasts.podium.AppAccentPalette
import app.podiumpodcasts.podium.AppThemeMode
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.component.settings.SettingsSwitchListItem
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.route.settings.SettingsPaneKey
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.vm.SettingsViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@SuppressLint("ParcelCreator")
@Serializable
class SettingsAppearanceKey : SettingsPaneKey()

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsAppearancePane(
    navigationIcon: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val db = LocalDatabase.current
    val settingsRepository = LocalSettingsRepository.current
    val vm = viewModel { SettingsViewModel(db, settingsRepository) }

    val themeMode by vm.repository.appearance.themeMode.collectAsState(AppThemeMode.SYSTEM)
    val amoledBlack by vm.repository.appearance.amoledBlack.collectAsState(false)
    val accentPalette by vm.repository.appearance.accentPalette.collectAsState(AppAccentPalette.CORAL)
    val enableArtworkColors by vm.repository.appearance.enableArtworkColors.collectAsState(true)
    val useAlternativeBranding by vm.repository.appearance.useAlternativeBranding.collectAsState(false)

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                navigationIcon = navigationIcon,
                title = { Text(stringResource(R.string.route_settings_appearance)) }
            )
        }
    ) { inset ->
        LazyColumn(
            Modifier
                .padding(inset)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Visual Theme Mode Selector (System · Light · Dark)
            item(key = "THEME_MODE_CARD") {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Theme Mode",
                                style = Typography.titleMediumEmphasized.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Choose light, dark, or follow your phone’s system setting",
                                style = Typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeModeOptionChip(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.BrightnessAuto,
                                label = "System",
                                selected = themeMode == AppThemeMode.SYSTEM,
                                onClick = {
                                    scope.launch {
                                        vm.repository.appearance.setThemeMode(AppThemeMode.SYSTEM)
                                    }
                                }
                            )
                            ThemeModeOptionChip(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.LightMode,
                                label = "Light",
                                selected = themeMode == AppThemeMode.LIGHT,
                                onClick = {
                                    scope.launch {
                                        vm.repository.appearance.setThemeMode(AppThemeMode.LIGHT)
                                    }
                                }
                            )
                            ThemeModeOptionChip(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.DarkMode,
                                label = "Dark",
                                selected = themeMode == AppThemeMode.DARK,
                                onClick = {
                                    scope.launch {
                                        vm.repository.appearance.setThemeMode(AppThemeMode.DARK)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 2. Expressive Accent Color Swatches (Material You Wallpaper + Curated Swatches)
            item(key = "ACCENT_PALETTE_CARD") {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "App Accent Palette",
                                style = Typography.titleMediumEmphasized.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Personalize buttons, navigation pills, and surfaces",
                                style = Typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppAccentPalette.entries.forEach { option ->
                                val selected = accentPalette == option
                                AccentSwatchButton(
                                    palette = option,
                                    selected = selected,
                                    onClick = {
                                        scope.launch {
                                            vm.repository.appearance.setAccentPalette(option)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 3. Toggles: AMOLED Pure Black, Dynamic Artwork Colors, Alternative Branding
            item(key = "APPEARANCE_TOGGLES") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
                ) {
                    SettingsSwitchListItem(
                        checked = amoledBlack,
                        onCheckedChange = {
                            scope.launch {
                                vm.repository.appearance.setAmoledBlack(it)
                            }
                        },
                        icon = {
                            Icon(
                                Icons.Rounded.Contrast,
                                contentDescription = "AMOLED pure black"
                            )
                        },
                        label = "AMOLED pure black",
                        description = "Use true OLED black backgrounds when dark mode is active",
                        index = 0,
                        count = 3
                    )

                    SettingsSwitchListItem(
                        checked = enableArtworkColors,
                        onCheckedChange = {
                            scope.launch {
                                vm.repository.appearance.setEnableArtworkColors(it)
                            }
                        },
                        icon = {
                            Icon(
                                Icons.Rounded.Colorize,
                                stringResource(R.string.route_settings_appearance_enable_artwork_colors)
                            )
                        },
                        label = stringResource(R.string.route_settings_appearance_enable_artwork_colors),
                        description = stringResource(R.string.route_settings_appearance_enable_artwork_colors_description),
                        index = 1,
                        count = 3
                    )

                    SettingsSwitchListItem(
                        checked = useAlternativeBranding,
                        onCheckedChange = {
                            scope.launch {
                                vm.repository.appearance.setUseAlternativeBranding(context, it)
                            }
                        },
                        icon = {
                            Icon(
                                Icons.Rounded.AppRegistration,
                                stringResource(R.string.route_settings_appearance_use_alternative_branding)
                            )
                        },
                        label = stringResource(R.string.route_settings_appearance_use_alternative_branding),
                        description = stringResource(R.string.route_settings_appearance_use_alternative_branding_description),
                        index = 2,
                        count = 3
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeModeOptionChip(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "themeModeBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "themeModeFg"
    )

    Surface(
        modifier = modifier
            .height(66.dp)
            .bouncyClickable(pressedScale = 0.93f, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = bg,
        contentColor = fg
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(22.dp),
                tint = fg
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = Typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = fg
            )
        }
    }
}

@Composable
private fun AccentSwatchButton(
    palette: AppAccentPalette,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ringColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "swatchRing"
    )

    Column(
        modifier = Modifier.bouncyClickable(pressedScale = 0.90f, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .border(2.5.dp, ringColor, CircleShape)
                .padding(4.dp)
                .clip(CircleShape)
                .then(
                    if (palette == AppAccentPalette.DYNAMIC) {
                        Modifier.background(
                            Brush.sweepGradient(
                                listOf(
                                    Color(0xFFC83E2B),
                                    Color(0xFFD97706),
                                    Color(0xFF15803D),
                                    Color(0xFF1F6FEB),
                                    Color(0xFF7C3AED),
                                    Color(0xFFC83E2B)
                                )
                            )
                        )
                    } else {
                        Modifier.background(Color(palette.seedArgb))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            } else if (palette == AppAccentPalette.DYNAMIC) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = palette.label,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Text(
            text = palette.label,
            style = Typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp
            ),
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}