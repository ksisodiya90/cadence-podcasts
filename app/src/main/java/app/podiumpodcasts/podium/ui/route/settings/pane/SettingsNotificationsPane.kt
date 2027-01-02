package app.podiumpodcasts.podium.ui.route.settings.pane

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.PodcastSubscriptionBundle
import app.podiumpodcasts.podium.ui.component.layout.InfoLayout
import app.podiumpodcasts.podium.ui.component.media.FloatingMediaPlayerSpacer
import app.podiumpodcasts.podium.ui.component.settings.SettingsHeader
import app.podiumpodcasts.podium.ui.component.settings.SettingsListItem
import app.podiumpodcasts.podium.ui.dialog.ShimmerAsyncImage
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.route.settings.SettingsPaneKey
import app.podiumpodcasts.podium.ui.theme.Typography
import app.podiumpodcasts.podium.ui.vm.PodcastSettingsViewModel
import java.text.Collator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@SuppressLint("ParcelCreator")
@Serializable
class SettingsNotificationsKey : SettingsPaneKey()

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsNotificationsPane(
    navigationIcon: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val db = LocalDatabase.current

    val vm = viewModel<PodcastSettingsViewModel>()

    val loadedShows by remember {
        db.podcastSubscriptions().all().map { it.byDisplayedTitle() }.flowOn(Dispatchers.Default)
    }.collectAsState(null)

    // Focus comes back after Android settings, the permission dialog and the notification shade
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    val block = remember(isWindowFocused) { alertBlock(context) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                navigationIcon = navigationIcon,

                title = {
                    Text(stringResource(R.string.notifications_title))
                }
            )
        }
    ) { inset ->
        val shows = loadedShows ?: return@Scaffold

        if(shows.isEmpty()) InfoLayout(
            modifier = Modifier.padding(inset),
            icon = Icons.Rounded.Notifications,
            title = { stringResource(R.string.notifications_empty_title) }
        ) {
            Text(
                text = stringResource(R.string.notifications_empty_text),
                textAlign = TextAlign.Center
            )
        } else LazyColumn(
            Modifier
                .padding(inset)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),

            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            if(block != null) item {
                BlockedCard(
                    block = block,
                    onOpenSettings = { context.startActivity(block.settingsIntent(context)) }
                )
            }

            item {
                AlertSwitchListItem(
                    checked = shows.all { it.subscription.enableNotifications },
                    onCheckedChange = { enable ->
                        scope.launch { db.podcastSubscriptions().setNotificationsForAll(enable) }
                    },

                    icon = { Icon(Icons.Rounded.Notifications, contentDescription = null) },
                    label = stringResource(R.string.notifications_all_shows),
                    description = stringResource(R.string.notifications_all_shows_description),

                    index = 0,
                    count = 1
                )
            }

            item {
                Spacer(Modifier.height(16.dp))
            }

            item {
                SettingsHeader(label = stringResource(R.string.route_subscriptions))
            }

            itemsIndexed(shows, key = { _, show -> show.subscription.origin }) { index, show ->
                AlertSwitchListItem(
                    checked = show.subscription.enableNotifications,
                    onCheckedChange = {
                        vm.toggleSubscriptionNotifications(db, show.subscription, it)
                    },

                    icon = {
                        ShimmerAsyncImage(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            model = show.podcast.imageUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            placeholderColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    },
                    label = show.podcast.fetchTitle(),

                    index = index,
                    count = shows.size
                )
            }

            item { FloatingMediaPlayerSpacer() }
        }
    }
}

internal fun List<PodcastSubscriptionBundle>.byDisplayedTitle(): List<PodcastSubscriptionBundle> =
    sortedWith(compareBy<PodcastSubscriptionBundle, String>(Collator.getInstance()) { it.podcast.fetchTitle() })

// The id in NewPodcastEpisodeNotification, which needs an episode to be created
private const val NEW_EPISODE_CHANNEL_ID = "new_podcast_episode"

internal enum class AlertBlock { APP, CHANNEL }

/** What stops new episode alerts in Android, if anything. A channel that was never created is not blocked. */
internal fun alertBlock(context: Context): AlertBlock? {
    val manager = NotificationManagerCompat.from(context)
    return when {
        // Also false while the Android 13+ permission is missing
        !manager.areNotificationsEnabled() -> AlertBlock.APP
        manager.getNotificationChannel(NEW_EPISODE_CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE -> AlertBlock.CHANNEL
        else -> null
    }
}

internal fun AlertBlock.settingsIntent(context: Context): Intent = when(this) {
    AlertBlock.APP -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    AlertBlock.CHANNEL -> Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_CHANNEL_ID, NEW_EPISODE_CHANNEL_ID)
}.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

/** Like SettingsSwitchListItem, but a screen reader reads the title and the state as one control. */
@Composable
private fun AlertSwitchListItem(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: @Composable () -> Unit,
    label: String,
    description: String? = null,
    index: Int,
    count: Int
) {
    SettingsListItem(
        modifier = Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
        icon = icon,
        label = label,
        description = description,
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        index = index,
        count = count,
        onClick = { onCheckedChange(!checked) }
    )
}

@Composable
private fun BlockedCard(
    block: AlertBlock,
    onOpenSettings: () -> Unit
) {
    Surface(
        modifier = Modifier
            .padding(bottom = 16.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(Icons.Rounded.Warning, contentDescription = null)

            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(
                        when(block) {
                            AlertBlock.APP -> R.string.notifications_app_blocked_title
                            AlertBlock.CHANNEL -> R.string.notifications_channel_blocked_title
                        }
                    ),
                    style = Typography.titleMedium
                )
                Text(
                    text = stringResource(
                        when(block) {
                            AlertBlock.APP -> R.string.notifications_app_blocked_text
                            AlertBlock.CHANNEL -> R.string.notifications_channel_blocked_text
                        }
                    ),
                    style = Typography.bodyMedium
                )
                Button(
                    onClick = onOpenSettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.notifications_open_settings))
                }
            }
        }
    }
}
