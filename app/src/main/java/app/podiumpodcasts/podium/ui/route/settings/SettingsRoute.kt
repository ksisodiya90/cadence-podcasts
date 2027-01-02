package app.podiumpodcasts.podium.ui.route.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import app.podiumpodcasts.podium.BuildConfig
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.ui.component.common.BackButton
import app.podiumpodcasts.podium.ui.component.common.ExperimentalBadge
import app.podiumpodcasts.podium.ui.component.settings.SettingsHeader
import app.podiumpodcasts.podium.ui.component.settings.SettingsListItem
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.route.settings.pane.SettingsAppearanceKey
import app.podiumpodcasts.podium.ui.route.settings.pane.SettingsBackgroundActivityKey
import app.podiumpodcasts.podium.ui.route.settings.pane.SettingsDatabaseKey
import app.podiumpodcasts.podium.ui.route.settings.pane.SettingsDebugKey
import app.podiumpodcasts.podium.ui.route.settings.pane.SettingsDownloadsAndStorageKey
import app.podiumpodcasts.podium.ui.route.settings.pane.SettingsNotificationsKey
import app.podiumpodcasts.podium.ui.route.settings.pane.SettingsPlaybackKey
import app.podiumpodcasts.podium.ui.route.settings.pane.SettingsPlayerKey
import app.podiumpodcasts.podium.ui.route.settings.pane.SettingsPrivacyKey
import app.podiumpodcasts.podium.ui.route.settings.pane.SettingsSynchronizationKey
import app.podiumpodcasts.podium.ui.vm.RoamingWarningDialogState
import app.podiumpodcasts.podium.ui.vm.SettingsViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsRoute(
    onLicenses: () -> Unit,
    onProblems: () -> Unit,
    onPane: (key: SettingsPaneKey) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val db = LocalDatabase.current
    val settingsRepository = LocalSettingsRepository.current

    val vm = viewModel { SettingsViewModel(db, settingsRepository) }

    val updatePodcastsIntervalMinutesState =
        vm.repository.behavior.updatePodcastsIntervalMinutes.collectAsState(60)
    LaunchedEffect(updatePodcastsIntervalMinutesState.value) {
        vm.updateUpdatePodcastsIntervalMinutesSlider(
            updatePodcastsIntervalMinutesState.value
        )
    }

    val deleteDownloadsAfterSecondsState =
        vm.repository.behavior.deleteDownloadsAfterSeconds.collectAsState(-1)
    LaunchedEffect(deleteDownloadsAfterSecondsState.value) {
        vm.updateDeleteDownloadsAfterSlider(
            deleteDownloadsAfterSecondsState.value
        )
    }

    var versionTapCount by remember { mutableIntStateOf(0) }
    var debugUnlocked by rememberSaveable { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    @Composable
    fun TrailingChevron() {
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
        )
    }

    Scaffold(
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            CenterAlignedTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    BackButton {
                        onBack()
                    }
                },
                title = {
                    Text(stringResource(R.string.route_settings))
                }
            )
        }
    ) { inset ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = inset.calculateTopPadding() + 12.dp,
                bottom = inset.calculateBottomPadding() + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            // 1) Listening (most frequently accessed settings right at the top!)
            item {
                SettingsHeader(label = "Listening")
            }

            item {
                SettingsListItem(
                    icon = {
                        Icon(
                            Icons.Rounded.ColorLens,
                            stringResource(R.string.route_settings_appearance)
                        )
                    },
                    label = stringResource(R.string.route_settings_appearance),
                    description = "Theme, AMOLED black & accent colors",
                    trailingContent = { TrailingChevron() },
                    index = 0,
                    count = 3,
                    onClick = { onPane(SettingsAppearanceKey()) }
                )
            }

            item {
                SettingsListItem(
                    icon = {
                        Icon(Icons.Rounded.Subtitles, contentDescription = null)
                    },
                    label = "Player",
                    description = "Live transcript & visible buttons",
                    trailingContent = { TrailingChevron() },
                    index = 1,
                    count = 3,
                    onClick = { onPane(SettingsPlayerKey()) }
                )
            }

            item {
                SettingsListItem(
                    icon = {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            stringResource(R.string.route_settings_playback)
                        )
                    },
                    label = stringResource(R.string.route_settings_playback),
                    description = "Skip intervals, speed & silence trimming",
                    trailingContent = { TrailingChevron() },
                    index = 2,
                    count = 3,
                    onClick = { onPane(SettingsPlaybackKey()) }
                )
            }

            item {
                Spacer(Modifier.height(16.dp))
            }

            // 2) Library & Data
            item {
                SettingsHeader(label = "Library & Data")
            }

            item {
                SettingsListItem(
                    icon = {
                        Icon(
                            Icons.Rounded.Download,
                            stringResource(R.string.route_settings_downloads_and_storage)
                        )
                    },
                    label = stringResource(R.string.route_settings_downloads_and_storage),
                    description = "Auto-downloads, Wi-Fi rules & storage",
                    trailingContent = { TrailingChevron() },
                    index = 0,
                    count = 6,
                    onClick = { onPane(SettingsDownloadsAndStorageKey()) }
                )
            }

            item {
                SettingsListItem(
                    icon = {
                        Icon(Icons.Rounded.Notifications, contentDescription = null)
                    },
                    label = "Notifications",
                    description = "New episode alerts for each show",
                    trailingContent = { TrailingChevron() },
                    index = 1,
                    count = 6,
                    onClick = { onPane(SettingsNotificationsKey()) }
                )
            }

            item {
                SettingsListItem(
                    icon = {
                        Icon(
                            Icons.Rounded.Construction,
                            stringResource(R.string.route_settings_background_activity)
                        )
                    },
                    label = stringResource(R.string.route_settings_background_activity),
                    description = "Background feed refresh schedule",
                    trailingContent = { TrailingChevron() },
                    index = 2,
                    count = 6,
                    onClick = { onPane(SettingsBackgroundActivityKey()) }
                )
            }

            item {
                SettingsListItem(
                    icon = {
                        Icon(
                            Icons.Rounded.Storage,
                            stringResource(R.string.route_settings_database_and_backup)
                        )
                    },
                    label = stringResource(R.string.route_settings_database_and_backup),
                    description = "OPML import/export & local backups",
                    trailingContent = { TrailingChevron() },
                    index = 3,
                    count = 6,
                    onClick = { onPane(SettingsDatabaseKey()) }
                )
            }

            item {
                SettingsListItem(
                    icon = {
                        Icon(
                            Icons.Rounded.Sync,
                            stringResource(R.string.route_settings_synchronization)
                        )
                    },
                    label = stringResource(R.string.route_settings_synchronization),
                    description = "Nextcloud & gPodder sync",
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExperimentalBadge()
                            Spacer(Modifier.width(4.dp))
                            TrailingChevron()
                        }
                    },
                    index = 4,
                    count = 6,
                    onClick = { onPane(SettingsSynchronizationKey()) }
                )
            }

            item {
                SettingsListItem(
                    icon = {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null)
                    },
                    label = stringResource(R.string.route_problems),
                    description = "Feeds, downloads & sync that failed",
                    trailingContent = { TrailingChevron() },
                    index = 5,
                    count = 6,
                    onClick = { onProblems() }
                )
            }

            item {
                Spacer(Modifier.height(16.dp))
            }

            // 3) Privacy & About
            item {
                SettingsHeader(label = "Privacy & About")
            }

            item {
                SettingsListItem(
                    icon = {
                        Icon(
                            Icons.Rounded.Visibility,
                            stringResource(R.string.route_settings_privacy)
                        )
                    },
                    label = stringResource(R.string.route_settings_privacy),
                    description = "Directory sources & network privacy",
                    trailingContent = { TrailingChevron() },
                    index = 0,
                    count = 3,
                    onClick = { onPane(SettingsPrivacyKey()) }
                )
            }

            item {
                SettingsListItem(
                    icon = {
                        Icon(
                            Icons.Rounded.Balance,
                            contentDescription = "Open-source licenses"
                        )
                    },
                    label = "Open-source licenses",
                    description = "Third-party libraries & GPLv3 attribution",
                    trailingContent = { TrailingChevron() },
                    index = 1,
                    count = 3,
                    onClick = { onLicenses() }
                )
            }

            item {
                val version = remember {
                    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                    Pair(packageInfo.versionName, PackageInfoCompat.getLongVersionCode(packageInfo))
                }

                SettingsListItem(
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_notification_icon),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    label = stringResource(R.string.app_name),
                    description = "v${version.first} (${version.second})",
                    index = 2,
                    count = 3,
                    onClick = {
                        if (!debugUnlocked) {
                            versionTapCount++
                            if (versionTapCount >= 7) {
                                debugUnlocked = true
                                Toast.makeText(
                                    context,
                                    "Developer options unlocked",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else if (versionTapCount >= 4) {
                                val remaining = 7 - versionTapCount
                                Toast.makeText(
                                    context,
                                    "$remaining taps away from developer options",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                )
            }

            if (debugUnlocked) {
                item {
                    Spacer(Modifier.height(16.dp))
                }
                item {
                    SettingsHeader(label = "Developer")
                }
                item {
                    SettingsListItem(
                        icon = {
                            Icon(Icons.Rounded.Work, "Debug")
                        },
                        label = "Debug",
                        description = "Diagnostics, database & worker tools",
                        trailingContent = { TrailingChevron() },
                        index = 0,
                        count = 1,
                        onClick = { onPane(SettingsDebugKey()) }
                    )
                }
            }
        }
    }
}

@Composable
fun RoamingWarningDialog(vm: SettingsViewModel) {
    val scope = rememberCoroutineScope()

    val context = LocalContext.current
    val db = LocalDatabase.current

    if(vm.roamingWarningDialogState.value != RoamingWarningDialogState.Hide) AlertDialog(
        onDismissRequest = {
            vm.roamingWarningDialogState.value = RoamingWarningDialogState.Hide
        },

        icon = {
            Icon(
                Icons.Rounded.Warning,
                stringResource(R.string.route_settings_roaming_warning_title)
            )
        },
        title = {
            Text(stringResource(R.string.route_settings_roaming_warning_title))
        },
        text = {
            Text(stringResource(R.string.route_settings_roaming_warning_description))
        },

        containerColor = MaterialTheme.colorScheme.errorContainer,
        iconContentColor = MaterialTheme.colorScheme.error,
        titleContentColor = MaterialTheme.colorScheme.onErrorContainer,
        textContentColor = MaterialTheme.colorScheme.onErrorContainer,

        dismissButton = {
            TextButton(
                onClick = {
                    vm.roamingWarningDialogState.value = RoamingWarningDialogState.Hide
                },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) {
                Text(stringResource(R.string.common_action_abort))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    scope.launch {
                        when(vm.roamingWarningDialogState.value) {
                            is RoamingWarningDialogState.ShowUpdate -> {
                                vm.repository.behavior.setUpdatePodcastsInRoaming(true)
                                vm.requeueUpdates(context)
                            }

                            is RoamingWarningDialogState.ShowDownload -> {
                                vm.repository.behavior.setDownloadInRoaming(true)
                                vm.requeueDownloads(context, db)
                            }
                        }

                        vm.roamingWarningDialogState.value = RoamingWarningDialogState.Hide
                    }
                },

                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(stringResource(R.string.common_action_continue))
            }
        }
    )
}