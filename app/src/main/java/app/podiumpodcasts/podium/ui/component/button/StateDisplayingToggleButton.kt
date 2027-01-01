package app.podiumpodcasts.podium.ui.component.button

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StateDisplayingToggleButton(
    state: Float,
    minimumState: Float = 0f,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ToggleButtonColors = ToggleButtonDefaults.toggleButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    val clamped = state.coerceIn(0f, 1f)
    val showProgress = clamped > minimumState && clamped < 0.99f
    val progressTrackColor = if (checked) {
        colors.checkedContentColor.copy(alpha = 0.24f)
    } else {
        colors.checkedContainerColor.copy(alpha = 0.28f)
    }
    val progressFillColor = if (checked) {
        colors.checkedContentColor.copy(alpha = 0.85f)
    } else {
        colors.checkedContainerColor
    }

    ToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.drawWithContent {
            drawContent()
            if (showProgress) {
                val barHeight = 3.dp.toPx()
                val insetX = 14.dp.toPx()
                val trackW = (size.width - insetX * 2f).coerceAtLeast(0f)
                val y = size.height - barHeight - 2.dp.toPx()
                val radius = androidx.compose.ui.geometry.CornerRadius(barHeight / 2f, barHeight / 2f)
                drawRoundRect(
                    color = progressTrackColor,
                    topLeft = androidx.compose.ui.geometry.Offset(insetX, y),
                    size = androidx.compose.ui.geometry.Size(trackW, barHeight),
                    cornerRadius = radius
                )
                drawRoundRect(
                    color = progressFillColor,
                    topLeft = androidx.compose.ui.geometry.Offset(insetX, y),
                    size = androidx.compose.ui.geometry.Size(trackW * clamped, barHeight),
                    cornerRadius = radius
                )
            }
        },
        enabled = enabled,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}