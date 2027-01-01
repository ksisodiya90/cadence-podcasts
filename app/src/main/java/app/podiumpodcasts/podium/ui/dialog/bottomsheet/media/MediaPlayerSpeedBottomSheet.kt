package app.podiumpodcasts.podium.ui.dialog.bottomsheet.media

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.theme.googleSansCode
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaPlayerSpeedBottomSheet(
    onDismiss: () -> Unit
) {
    val vm = viewModel<MediaPlayerViewModel>()

    var speed by remember { mutableFloatStateOf(vm.speed) }
    LaunchedEffect(vm.speed) { speed = vm.speed }

    val presets = remember { listOf(0.8f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f) }

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    modifier = Modifier.size(30.dp),
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = stringResource(R.string.common_playback_speed),
                    tint = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.width(12.dp))

                Text(
                    text = String.format(Locale.US, "%.2fx", speed),
                    color = MaterialTheme.colorScheme.primary,
                    style = Typography.headlineMediumEmphasized.copy(
                        fontFamily = googleSansCode(),
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            // Quick bouncy speed preset pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { preset ->
                    val isSelected = abs(speed - preset) < 0.04f
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        label = "speedPresetBg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        label = "speedPresetFg"
                    )

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .bouncyClickable(pressedScale = 0.90f) {
                                speed = preset
                                vm.setPlaybackSpeed(preset)
                            },
                        shape = CircleShape,
                        color = bg,
                        contentColor = fg
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val label = if (preset % 1f == 0f) {
                                String.format(Locale.US, "%.0fx", preset)
                            } else {
                                String.format(Locale.US, "%.2gx", preset)
                            }
                            Text(
                                text = label,
                                style = Typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                ),
                                color = fg
                            )
                        }
                    }
                }
            }

            Slider(
                modifier = Modifier.fillMaxWidth(),
                value = speed,
                onValueChange = {
                    val snapped = (Math.round(it * 20f) / 20f).coerceIn(0.5f, 3.0f)
                    speed = snapped
                    vm.setPlaybackSpeed(snapped)
                },
                valueRange = 0.5f..3.0f
            )

            // Native ExoPlayer Skip Silence Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .bouncyClickable(pressedScale = 0.97f) {
                        vm.setSkipSilence(!vm.skipSilenceEnabled)
                    },
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = CircleShape,
                        color = if (vm.skipSilenceEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (vm.skipSilenceEnabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Skip silence",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Skip Silence",
                            style = Typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Trim long pauses automatically during playback",
                            style = Typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Switch(
                        checked = vm.skipSilenceEnabled,
                        onCheckedChange = { vm.setSkipSilence(it) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}