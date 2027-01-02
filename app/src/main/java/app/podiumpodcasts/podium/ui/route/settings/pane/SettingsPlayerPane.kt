package app.podiumpodcasts.podium.ui.route.settings.pane

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.podiumpodcasts.podium.PlayerButton
import app.podiumpodcasts.podium.ui.component.settings.SettingsHeader
import app.podiumpodcasts.podium.ui.component.settings.SettingsListItem
import app.podiumpodcasts.podium.ui.component.settings.SettingsSwitchListItem
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.route.settings.SettingsPaneKey
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@SuppressLint("ParcelCreator")
@Serializable
class SettingsPlayerKey : SettingsPaneKey()

private class ButtonRow(val button: PlayerButton, val icon: ImageVector, val label: String)

private val bottomButtons = listOf(
    ButtonRow(PlayerButton.LIKE, Icons.Rounded.FavoriteBorder, "Like"),
    ButtonRow(PlayerButton.SPEED, Icons.Rounded.Speed, "Speed"),
    ButtonRow(PlayerButton.CHAPTERS, Icons.AutoMirrored.Rounded.FormatListBulleted, "Chapters"),
    ButtonRow(PlayerButton.TRANSCRIPT, Icons.Rounded.Subtitles, "Transcript"),
    ButtonRow(PlayerButton.SLEEP_TIMER, Icons.Rounded.Bedtime, "Sleep timer")
)

private val topButtons = listOf(
    ButtonRow(PlayerButton.UP_NEXT, Icons.AutoMirrored.Rounded.QueueMusic, "Up Next"),
    ButtonRow(PlayerButton.MOMENT, Icons.Rounded.BookmarkAdd, "Save moment"),
    ButtonRow(PlayerButton.INFO, Icons.Rounded.Info, "Episode info"),
    ButtonRow(PlayerButton.SAVE, Icons.Rounded.MoreHoriz, "Save to list")
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsPlayerPane(
    navigationIcon: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val player = LocalSettingsRepository.current.player

    val showLiveTranscript by player.showLiveTranscript.collectAsState(false)
    val liveSentences by player.liveSentences.collectAsState(1)
    val hiddenButtons by player.hiddenButtons.collectAsState(emptySet())

    fun LazyListScope.buttonSwitches(title: String, rows: List<ButtonRow>) {
        item {
            Spacer(Modifier.height(16.dp))
            SettingsHeader(label = title)
        }
        itemsIndexed(rows) { index, row ->
            SettingsSwitchListItem(
                checked = row.button !in hiddenButtons,
                onCheckedChange = { visible -> scope.launch { player.setButtonVisible(row.button, visible) } },
                icon = { Icon(row.icon, contentDescription = null) },
                label = row.label,
                index = index,
                count = rows.size
            )
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                navigationIcon = navigationIcon,
                title = { Text("Player") }
            )
        }
    ) {
        LazyColumn(
            Modifier
                .padding(it)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            item {
                SettingsHeader(label = "Live transcript")
            }
            item {
                SettingsSwitchListItem(
                    checked = showLiveTranscript,
                    onCheckedChange = { show -> scope.launch { player.setShowLiveTranscript(show) } },
                    icon = { Icon(Icons.Rounded.Subtitles, contentDescription = null) },
                    label = "Show live transcript",
                    description = "For episodes with a timed transcript",
                    index = 0,
                    count = 2
                )
            }
            item {
                SettingsListItem(
                    enabled = showLiveTranscript,
                    content = {
                        Column {
                            Text("Sentences on screen")
                            SingleChoiceSegmentedButtonRow(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                            ) {
                                (1..3).forEach { count ->
                                    SegmentedButton(
                                        selected = liveSentences == count,
                                        onClick = { scope.launch { player.setLiveSentences(count) } },
                                        enabled = showLiveTranscript,
                                        shape = SegmentedButtonDefaults.itemShape(index = count - 1, count = 3)
                                    ) {
                                        Text(
                                            text = "$count",
                                            modifier = Modifier.semantics {
                                                contentDescription = if (count == 1) "1 sentence" else "$count sentences"
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    },
                    index = 1,
                    count = 2,
                    onClick = {}
                )
            }

            buttonSwitches("Buttons at the bottom", bottomButtons)
            buttonSwitches("Buttons at the top", topButtons)
        }
    }
}
