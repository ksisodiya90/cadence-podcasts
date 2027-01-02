package app.podiumpodcasts.podium.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

internal object ExpressiveControls {
    val target = 48.dp
    val gap = 4.dp
    val inset = 12.dp
    val elevation = 3.dp
    val dockHeight = 88.dp
    val navHeight = 68.dp
}

@Composable
internal fun TransportAction(
    onClick: () -> Unit,
    shape: Shape = CircleShape,
    container: Color = Color.Transparent,
    foreground: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick, shape = shape, color = container, contentColor = foreground,
        modifier = Modifier.size(ExpressiveControls.target)
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}
