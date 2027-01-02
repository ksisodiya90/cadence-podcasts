package app.podiumpodcasts.podium

import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaMetadata
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.ListModel
import app.podiumpodcasts.podium.api.db.model.MediaMetadataExtra
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeBundle
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodeModel
import app.podiumpodcasts.podium.api.db.model.PodcastEpisodePlayStateModel
import app.podiumpodcasts.podium.api.db.model.PodcastModel
import app.podiumpodcasts.podium.api.rss.PodcastChapter
import app.podiumpodcasts.podium.api.rss.TranscriptCue
import app.podiumpodcasts.podium.api.rss.TranscriptWord
import app.podiumpodcasts.podium.api.transcription.LocalTranscriptionState
import app.podiumpodcasts.podium.ui.component.media.ExpandableMediaPlayerDock
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.media.MediaPlayerChaptersBottomSheet
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.media.MediaPlayerTranscriptBottomSheet
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.route.discover.DiscoverRoute
import app.podiumpodcasts.podium.ui.route.home.HomeRoute
import app.podiumpodcasts.podium.ui.route.library.LibraryRoute
import app.podiumpodcasts.podium.ui.route.settings.SettingsRoute
import app.podiumpodcasts.podium.ui.route.settings.pane.SettingsAppearancePane
import app.podiumpodcasts.podium.ui.route.settings.pane.SettingsDownloadsAndStoragePane
import app.podiumpodcasts.podium.ui.theme.PodiumTheme
import app.podiumpodcasts.podium.ui.view.model.PodcastEpisodeDetailView
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [34],
    qualifiers = "w411dp-h914dp-420dpi",
    application = android.app.Application::class
)
class UiAuditScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var settingsRepository: SettingsRepository
    private val outDir: File = File(
        System.getProperty("ui.audit.outDir")
            ?: System.getenv("UI_AUDIT_OUT_DIR")
            ?: File(System.getProperty("user.dir"), "build/ui-audit-screenshots").absolutePath
    )

    private lateinit var samplePodcast: PodcastModel
    private lateinit var sampleEpisode: PodcastEpisodeModel
    private lateinit var sampleBundle: PodcastEpisodeBundle

    @Before
    fun setup() {
        check(outDir.isDirectory || outDir.mkdirs()) {
            "Could not create screenshot output directory: ${outDir.absolutePath}"
        }
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settingsRepository = SettingsRepository(context)

        val now = System.currentTimeMillis() / 1000L
        samplePodcast = PodcastModel(
            origin = "https://feeds.transistor.fm/acquired",
            link = "https://www.acquired.fm",
            title = "Acquired",
            description = "Every company has a story. Learn the playbooks that built the world's greatest companies.",
            author = "Ben Gilbert and David Rosenthal",
            imageUrl = "",
            imageSeedColor = 0xFF2D6A4F.toInt(),
            languageCode = "en",
            fileSize = 0L
        )
        val p2 = PodcastModel(
            origin = "https://podcast.darknetdiaries.com/",
            link = "https://darknetdiaries.com",
            title = "Darknet Diaries",
            description = "True stories from the dark side of the internet.",
            author = "Jack Rhysider",
            imageUrl = "",
            imageSeedColor = 0xFFB91C1C.toInt(),
            languageCode = "en",
            fileSize = 0L
        )
        val p3 = PodcastModel(
            origin = "https://feeds.simplecast.com/54nAGcIl",
            link = "https://www.theverge.com/decoder",
            title = "Decoder with Nilay Patel",
            description = "Big ideas and other problems with Nilay Patel.",
            author = "The Verge",
            imageUrl = "",
            imageSeedColor = 0xFF6D28D9.toInt(),
            languageCode = "en",
            fileSize = 0L
        )
        val p4 = PodcastModel(
            origin = "https://www.relay.fm/upgrade/feed",
            link = "https://www.relay.fm/upgrade",
            title = "Upgrade",
            description = "Jason Snell and Myke Hurley look at how technology shapes our lives.",
            author = "Relay FM",
            imageUrl = "",
            imageSeedColor = 0xFF0369A1.toInt(),
            languageCode = "en",
            fileSize = 0L
        )

        sampleEpisode = PodcastEpisodeModel(
            id = "ep-acquired-nvidia",
            guid = "ep-acquired-nvidia",
            origin = samplePodcast.origin,
            link = "https://www.acquired.fm/episodes/nvidia",
            title = "NVIDIA Part III: The Dawn of the AI Era and Accelerated Computing",
            description = "In this deep dive we trace how Jensen Huang bet the entire company on CUDA, Tensor Cores, and transformer hardware long before anyone else saw the wave coming.",
            imageUrl = null,
            author = "Ben Gilbert and David Rosenthal",
            pubDate = now - 7200L,
            duration = 5420,
            audioUrl = "https://example.com/nvidia.mp3",
            podcastTitle = samplePodcast.title,
            imageSeedColor = samplePodcast.imageSeedColor,
            new = true
        )
        val ep2 = PodcastEpisodeModel(
            id = "ep-darknet-148",
            guid = "ep-darknet-148",
            origin = p2.origin,
            link = "https://darknetdiaries.com/episode/148/",
            title = "Ep 148: The Shadow Brokers and the Equation Group",
            description = "How a mysterious group auctioned off some of the most sophisticated cyber tools ever created.",
            imageUrl = null,
            author = "Jack Rhysider",
            pubDate = now - 86400L,
            duration = 3840,
            audioUrl = "https://example.com/darknet.mp3",
            podcastTitle = p2.title,
            imageSeedColor = p2.imageSeedColor,
            new = true
        )
        val ep3 = PodcastEpisodeModel(
            id = "ep-decoder-ai",
            guid = "ep-decoder-ai",
            origin = p3.origin,
            link = "https://www.theverge.com/decoder",
            title = "How Open-Source Models Are Reshaping Mobile Devices",
            description = "A conversation about on-device inference, battery constraints, and local-first software.",
            imageUrl = null,
            author = "The Verge",
            pubDate = now - 172800L,
            duration = 2910,
            audioUrl = "https://example.com/decoder.mp3",
            podcastTitle = p3.title,
            imageSeedColor = p3.imageSeedColor,
            new = false
        )
        val ep4 = PodcastEpisodeModel(
            id = "ep-upgrade-512",
            guid = "ep-upgrade-512",
            origin = p4.origin,
            link = "https://www.relay.fm/upgrade/512",
            title = "512: Expressive Design Systems & Mobile Ergonomics",
            description = "Jason and Myke talk about spring physics, typography scale, and thumb-zone reachability.",
            imageUrl = null,
            author = "Relay FM",
            pubDate = now - 259200L,
            duration = 4120,
            audioUrl = "https://example.com/upgrade.mp3",
            podcastTitle = p4.title,
            imageSeedColor = p4.imageSeedColor,
            new = false
        )

        val playState = PodcastEpisodePlayStateModel(
            episodeId = sampleEpisode.id,
            state = 1485,
            played = false,
            lastUpdate = now - 300L
        )
        sampleBundle = PodcastEpisodeBundle(
            episode = sampleEpisode,
            playState = playState,
            download = null
        )

        runBlocking {
            db.lists().createFavorites()
            db.lists().createHearLater()
            db.lists().create(ListModel(name = "Deep Tech & AI", description = "Long-form engineering shows", isSystemList = false))
            db.podcasts().insertAll(samplePodcast, p2, p3, p4)
            db.podcastEpisodes()._insertAll(sampleEpisode, ep2, ep3, ep4)
            db.podcastEpisodePlayStates().saveState(sampleEpisode.id, 1485)
            db.podcastEpisodePlayStates().saveState(ep2.id, 920)
            db.podcastEpisodePlayStates().saveState(ep3.id, 0)
            db.podcastEpisodePlayStates().saveState(ep4.id, 0)
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun saveShot(filename: String) {
        composeRule.mainClock.advanceTimeBy(600L)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val file = File(outDir, filename)
        composeRule.runOnUiThread {
            val baseView = composeRule.activity.window.decorView
            val w = baseView.width.coerceAtLeast(1080)
            val h = baseView.height.coerceAtLeast(2400)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            baseView.draw(canvas)
            // Composite any ModalBottomSheet / Dialog root views on top
            try {
                val wmgClass = Class.forName("android.view.WindowManagerGlobal")
                val wmg = wmgClass.getMethod("getInstance").invoke(null)
                val viewsField = wmgClass.getDeclaredField("mViews").apply { isAccessible = true }
                @Suppress("UNCHECKED_CAST")
                val views = viewsField.get(wmg) as? List<android.view.View> ?: emptyList()
                for (v in views) {
                    if (v !== baseView && v.visibility == android.view.View.VISIBLE) {
                        val loc = IntArray(2)
                        v.getLocationOnScreen(loc)
                        canvas.save()
                        canvas.translate(loc[0].toFloat(), loc[1].toFloat())
                        v.draw(canvas)
                        canvas.restore()
                    }
                }
            } catch (_: Exception) { }
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
        }
    }

    private fun seedMediaPlayer(vm: MediaPlayerViewModel) {
        vm.passDB(db)
        vm.isPlayerVisible = true
        vm.isPlaying = true
        vm.currentDuration = 5420_000L
        vm.currentPosition = 1485_000L
        vm.speed = 1.25f
        vm.metadataOrigin = sampleEpisode.origin
        vm.metadataEpisodeId = sampleEpisode.id
        vm.metadataAudioUrl = sampleEpisode.audioUrl
        vm.metadataImageSeedColor = sampleEpisode.imageSeedColor
        vm.mediaMetadata = MediaMetadata.Builder()
            .setTitle(sampleEpisode.title)
            .setArtist(sampleEpisode.podcastTitle)
            .setSubtitle(sampleEpisode.podcastTitle)
            .setDisplayTitle(sampleEpisode.title)
            .setDescription(sampleEpisode.description)
            .setExtras(Bundle().apply {
                putString(MediaMetadataExtra.ORIGIN.name, sampleEpisode.origin)
                putString(MediaMetadataExtra.EPISODE_ID.name, sampleEpisode.id)
                putString(MediaMetadataExtra.AUDIO_URL.name, sampleEpisode.audioUrl)
                putInt(MediaMetadataExtra.IMAGE_SEED_COLOR.name, sampleEpisode.imageSeedColor)
            })
            .build()
    }

    @Test
    fun capture01_HomeDark() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.DARK, amoledBlack = true) {
                    val vm = viewModel<MediaPlayerViewModel>()
                    remember { seedMediaPlayer(vm); true }
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        HomeRoute(
                            onSettings = {},
                            onClickSubscriptions = {},
                            onClickContinuePlaying = {},
                            onClickNewEpisodes = {},
                            onClickLocallyAvailable = {},
                            onClickAddPodcast = {},
                            onClickDiscover = {},
                            onClickPodcast = {},
                            onClickEpisode = {}
                        )
                    }
                }
            }
        }
        saveShot("01_home_dark.png")
    }

    @Test
    fun capture02_HomeLight() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.LIGHT, amoledBlack = false) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        HomeRoute(
                            onSettings = {},
                            onClickSubscriptions = {},
                            onClickContinuePlaying = {},
                            onClickNewEpisodes = {},
                            onClickLocallyAvailable = {},
                            onClickAddPodcast = {},
                            onClickDiscover = {},
                            onClickPodcast = {},
                            onClickEpisode = {}
                        )
                    }
                }
            }
        }
        saveShot("02_home_light.png")
    }

    @Test
    fun capture03_DiscoverDark() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.DARK, amoledBlack = true) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        DiscoverRoute(
                            initialSource = app.podiumpodcasts.podium.api.directory.DiscoverSource.CHAPTERS_AND_CC,
                            onClickPodcast = {}
                        )
                    }
                }
            }
        }
        saveShot("03_discover_dark.png")
    }

    @Test
    fun capture04_DiscoverLight() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.LIGHT, amoledBlack = false) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        DiscoverRoute(
                            initialSource = app.podiumpodcasts.podium.api.directory.DiscoverSource.CHAPTERS_AND_CC,
                            onClickPodcast = {}
                        )
                    }
                }
            }
        }
        saveShot("04_discover_light.png")
    }

    @Test
    fun capture05_LibraryDark() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.DARK, amoledBlack = true) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        LibraryRoute(
                            onClickDownloads = {},
                            onClickHistory = {},
                            onClickMoments = {},
                            onClickTranscripts = {},
                            onClickListening = {},
                            onClickProblems = {},
                            onClickContinuePlaying = {},
                            onClickNewEpisodes = {},
                            onClickPodcast = {},
                            onClickEpisode = {},
                            onClickList = {}
                        )
                    }
                }
            }
        }
        saveShot("05_library_dark.png")
    }

    @Test
    fun capture06_LibraryLight() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.LIGHT, amoledBlack = false) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        LibraryRoute(
                            onClickDownloads = {},
                            onClickHistory = {},
                            onClickMoments = {},
                            onClickTranscripts = {},
                            onClickListening = {},
                            onClickProblems = {},
                            onClickContinuePlaying = {},
                            onClickNewEpisodes = {},
                            onClickPodcast = {},
                            onClickEpisode = {},
                            onClickList = {}
                        )
                    }
                }
            }
        }
        saveShot("06_library_light.png")
    }

    @Test
    fun capture07_EpisodeDetailDark() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.DARK, amoledBlack = true) {
                    PodcastEpisodeDetailView(
                        bundle = sampleBundle,
                        parent = samplePodcast,
                        showParentLink = true,
                        onBack = {}
                    )
                }
            }
        }
        saveShot("07_episode_detail_dark.png")
    }

    @Test
    fun capture08_EpisodeDetailLight() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.LIGHT, amoledBlack = false) {
                    PodcastEpisodeDetailView(
                        bundle = sampleBundle,
                        parent = samplePodcast,
                        showParentLink = true,
                        onBack = {}
                    )
                }
            }
        }
        saveShot("08_episode_detail_light.png")
    }

    @Test
    fun capture09_NowPlayingDark() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.DARK, amoledBlack = true) {
                    val vm = viewModel<MediaPlayerViewModel>()
                    remember { seedMediaPlayer(vm); true }
                    val progress = remember { Animatable(1f) }
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        ExpandableMediaPlayerDock(
                            expandProgress = progress,
                            hide = false,
                            onOpenEpisode = { _, _ -> },
                            onVisibleChanged = {}
                        )
                    }
                }
            }
        }
        saveShot("09_now_playing_dark.png")
    }

    @Test
    fun capture10_NowPlayingLight() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.LIGHT, amoledBlack = false) {
                    val vm = viewModel<MediaPlayerViewModel>()
                    remember { seedMediaPlayer(vm); true }
                    val progress = remember { Animatable(1f) }
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        ExpandableMediaPlayerDock(
                            expandProgress = progress,
                            hide = false,
                            onOpenEpisode = { _, _ -> },
                            onVisibleChanged = {}
                        )
                    }
                }
            }
        }
        saveShot("10_now_playing_light.png")
    }

    @Test
    fun capture11_ChaptersSheetDark() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.DARK, amoledBlack = true) {
                    val vm = viewModel<MediaPlayerViewModel>()
                    remember { seedMediaPlayer(vm); true }
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        MediaPlayerChaptersBottomSheet(
                            chapters = listOf(
                                PodcastChapter(0L, "Introduction & Early GPU Architecture"),
                                PodcastChapter(720_000L, "The CUDA Gamble and Developer Ecosystem"),
                                PodcastChapter(1410_000L, "Transformer Wave & Tensor Cores"),
                                PodcastChapter(2650_000L, "Data Center Moat and Networking"),
                                PodcastChapter(4100_000L, "Playbook Takeaways & Future Outlook")
                            ),
                            sourceLabel = "Generated from transcript",
                            isLocalChapters = true,
                            isLoading = false,
                            onOpenShowNotes = {},
                            onBrowseChaptersShows = {},
                            onRefresh = {},
                            onDismiss = {}
                        )
                    }
                }
            }
        }
        saveShot("11_chapters_sheet_dark.png")
    }

    @Test
    fun capture12_TranscriptSheetDark() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.DARK, amoledBlack = true) {
                    val vm = viewModel<MediaPlayerViewModel>()
                    remember { seedMediaPlayer(vm); true }
                    val cues = listOf(
                        TranscriptCue(
                            startMs = 1468_000L,
                            endMs = 1480_000L,
                            text = "When Jensen Huang committed to CUDA in 2006, Wall Street hated the margin hit.",
                            words = listOf(
                                TranscriptWord("When", 1468_000L, 1469_000L),
                                TranscriptWord("Jensen", 1469_100L, 1470_200L),
                                TranscriptWord("Huang", 1470_300L, 1471_400L),
                                TranscriptWord("committed", 1471_500L, 1473_000L),
                                TranscriptWord("to", 1473_100L, 1473_600L),
                                TranscriptWord("CUDA", 1473_700L, 1475_000L),
                                TranscriptWord("in", 1475_100L, 1475_600L),
                                TranscriptWord("2006,", 1475_700L, 1477_000L),
                                TranscriptWord("Wall", 1477_100L, 1477_800L),
                                TranscriptWord("Street", 1477_900L, 1478_700L),
                                TranscriptWord("hated", 1478_800L, 1479_300L),
                                TranscriptWord("the", 1479_400L, 1479_600L),
                                TranscriptWord("margin", 1479_700L, 1479_900L),
                                TranscriptWord("hit.", 1479_950L, 1480_000L)
                            )
                        ),
                        TranscriptCue(
                            startMs = 1481_000L,
                            endMs = 1493_000L,
                            text = "Every single GPU shipped with programmable shaders ready for deep learning researchers.",
                            words = listOf(
                                TranscriptWord("Every", 1481_000L, 1482_000L),
                                TranscriptWord("single", 1482_100L, 1483_200L),
                                TranscriptWord("GPU", 1483_300L, 1484_400L),
                                TranscriptWord("shipped", 1484_500L, 1485_600L),
                                TranscriptWord("with", 1485_700L, 1486_500L),
                                TranscriptWord("programmable", 1486_600L, 1488_500L),
                                TranscriptWord("shaders", 1488_600L, 1489_800L),
                                TranscriptWord("ready", 1489_900L, 1490_700L),
                                TranscriptWord("for", 1490_800L, 1491_200L),
                                TranscriptWord("deep", 1491_300L, 1491_900L),
                                TranscriptWord("learning", 1492_000L, 1492_500L),
                                TranscriptWord("researchers.", 1492_600L, 1493_000L)
                            )
                        ),
                        TranscriptCue(
                            startMs = 1494_000L,
                            endMs = 1506_000L,
                            text = "That ten-year head start became the defining moat of accelerated computing.",
                            words = emptyList()
                        )
                    )
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        MediaPlayerTranscriptBottomSheet(
                            cues = cues,
                            isSynced = true,
                            isLocalTranscript = true,
                            sourceLabel = "On-device transcript (word-synced)",
                            webTranscriptUrl = null,
                            isLoading = false,
                            isEpisodeDownloaded = true,
                            transcriptionState = LocalTranscriptionState.Completed(1420, 5),
                            onStartLocalTranscription = {},
                            onCancelLocalTranscription = {},
                            onDeleteLocalTranscript = {},
                            onOpenShowNotes = {},
                            onBrowseTranscriptShows = {},
                            onRefresh = {},
                            onDismiss = {}
                        )
                    }
                }
            }
        }
        saveShot("12_transcript_sheet_dark.png")
    }

    @Test
    fun capture13_SettingsDark() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.DARK, amoledBlack = true) {
                    SettingsRoute(onLicenses = {}, onProblems = {}, onPane = {}, onBack = {})
                }
            }
        }
        saveShot("13_settings_dark.png")
    }

    @Test
    fun capture14_SettingsLight() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.LIGHT, amoledBlack = false) {
                    SettingsRoute(onLicenses = {}, onProblems = {}, onPane = {}, onBack = {})
                }
            }
        }
        saveShot("14_settings_light.png")
    }

    @Test
    fun capture15_SettingsAppearanceDark() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.DARK, amoledBlack = true) {
                    SettingsAppearancePane(
                        navigationIcon = {
                            IconButton(onClick = {}) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        }
                    )
                }
            }
        }
        saveShot("15_settings_appearance_dark.png")
    }

    @Test
    fun capture16_SettingsDownloadsDark() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumTheme(themeMode = AppThemeMode.DARK, amoledBlack = true) {
                    SettingsDownloadsAndStoragePane(
                        navigationIcon = {
                            IconButton(onClick = {}) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        }
                    )
                }
            }
        }
        saveShot("16_settings_downloads_dark.png")
    }
}
