package app.podiumpodcasts.podium.ui.component.common

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import app.podiumpodcasts.podium.ui.theme.LocalIsDarkTheme
import com.materialkolor.DynamicMaterialExpressiveTheme

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SwitchableDynamicMaterialExpressiveTheme(
    enable: Boolean,
    seedColor: Color,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    when (enable) {
        true -> DynamicMaterialExpressiveTheme(
            seedColor = seedColor,
            isDark = isDark,
            animate = true,
            content = content
        )

        false -> content()
    }
}