package app.podiumpodcasts.podium.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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

val FloatingNavPillHeight = 64.dp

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
    val visibleItems = NavBarItems.entries
    val isDark = app.podiumpodcasts.podium.ui.theme.LocalIsDarkTheme.current

    // Subtle expressive micro-pulse on the capsule whenever the active page changes
    val barPulse = remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(currentNavKey) {
        barPulse.animateTo(
            targetValue = 1.025f,
            animationSpec = spring(dampingRatio = 0.5f, stiffness = 700f)
        )
        barPulse.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = 480f)
        )
    }

    Surface(
        modifier = modifier
            .height(FloatingNavPillHeight)
            .graphicsLayer {
                scaleX = barPulse.value
                scaleY = barPulse.value
            },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 14.dp,
        tonalElevation = 4.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            visibleItems.forEach { item ->
                val selected = currentNavKey == item.navKey
                val pillWidth by animateDpAsState(
                    targetValue = if (selected) 86.dp else 68.dp,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "navPillWidth"
                )
                val pillColor by animateColorAsState(
                    targetValue = when {
                        selected && isDark -> MaterialTheme.colorScheme.primaryContainer
                        selected -> MaterialTheme.colorScheme.primary
                        else -> Color.Transparent
                    },
                    label = "navPillColor"
                )
                val iconTint by animateColorAsState(
                    targetValue = when {
                        selected && isDark -> MaterialTheme.colorScheme.onPrimaryContainer
                        selected -> MaterialTheme.colorScheme.onPrimary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "navIconTint"
                )
                val iconScale by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (selected) 1.12f else 1f,
                    animationSpec = spring(
                        dampingRatio = 0.45f,
                        stiffness = 520f
                    ),
                    label = "navIconScale"
                )

                Surface(
                    modifier = Modifier
                        .width(pillWidth)
                        .height(52.dp)
                        .bouncyClickable(pressedScale = 0.90f) {
                            onClickItem(item)
                        },
                    shape = CircleShape,
                    color = pillColor,
                    contentColor = iconTint
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = stringResource(item.label),
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                            tint = iconTint
                        )
                        Text(
                            text = stringResource(item.label),
                            style = Typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.sp
                            ),
                            color = iconTint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}