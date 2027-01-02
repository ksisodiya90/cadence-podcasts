package app.podiumpodcasts.podium.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.podiumpodcasts.podium.ui.theme.ExpressiveControls
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldState
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import app.podiumpodcasts.podium.ui.component.common.bouncyClickable
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.theme.Typography

val FloatingNavPillHeight = ExpressiveControls.navHeight

@Composable
fun NavBarScaffold(
    layoutType: NavigationSuiteType =
        NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfo()),
    state: NavigationSuiteScaffoldState,

    currentNavKey: @Composable () -> NavKey,
    onClickItem: (item: NavBarItems) -> Unit,
    content: @Composable () -> Unit
) {
    val activeKey = currentNavKey()

    // Compact phones render our bouncy floating capsule pill inside Main's curved viewport
    if (layoutType == NavigationSuiteType.NavigationBar) {
        content()
        return
    }

    NavigationSuiteScaffold(
        layoutType = layoutType,
        state = state,
        containerColor = Color.Transparent,
        navigationSuiteItems = {
            NavBarItems.entries.forEach {
                item(
                    icon = {
                        Icon(
                            it.icon,
                            contentDescription = stringResource(it.label)
                        )
                    },
                    label = { Text(stringResource(it.label)) },
                    selected = activeKey == it.navKey,
                    onClick = {
                        onClickItem(it)
                    }
                )
            }
        },
        content = content
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingPillNavBar(
    currentNavKey: NavKey,
    onClickItem: (item: NavBarItems) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.height(FloatingNavPillHeight),
        shape = CircleShape,
        color = colors.surfaceContainerHigh,
        shadowElevation = ExpressiveControls.elevation,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.selectableGroup().padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(ExpressiveControls.gap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavBarItems.entries.forEach { item ->
                val selected = currentNavKey == item.navKey
                val container by animateColorAsState(
                    if (selected) colors.primary else Color.Transparent,
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "destinationColor"
                )
                Surface(
                    selected = selected,
                    onClick = { onClickItem(item) },
                    modifier = Modifier.width(88.dp).height(56.dp).semantics { role = Role.Tab },
                    shape = CircleShape,
                    color = container,
                    contentColor = if (selected) colors.onPrimary else colors.onSurfaceVariant
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(item.icon, contentDescription = null, modifier = Modifier.size(23.dp))
                        Text(
                            stringResource(item.label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
