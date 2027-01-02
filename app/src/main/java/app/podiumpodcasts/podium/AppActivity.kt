package app.podiumpodcasts.podium

import android.Manifest
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.lifecycleScope
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.podiumpodcasts.podium.background.PlaybackService
import app.podiumpodcasts.podium.manager.DatabaseManager
import app.podiumpodcasts.podium.ui.extractDeepLink
import app.podiumpodcasts.podium.ui.helper.LocalDatabase
import app.podiumpodcasts.podium.ui.helper.LocalSettingsRepository
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel
import androidx.core.content.ContextCompat
import android.util.Log
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.launch

class AppActivity : ComponentActivity() {

    private val db by lazy {
        DatabaseManager.build(this)
    }

    private val settingsRepository = SettingsRepository(this)
    private val mediaPlayerViewModel: MediaPlayerViewModel by viewModels()

    var mediaController: MediaController? = null
        private set
    private var controllerFuture: ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mediaPlayerViewModel.passDB(db)
        if (DatabaseManager.consumeRestoreFailure(this)) {
            android.widget.Toast.makeText(this, "Backup restore failed. Your previous library was kept.", android.widget.Toast.LENGTH_LONG).show()
        }

        // Android remembers this for the next start, so its blank splash matches the animated one
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            lifecycleScope.launch {
                settingsRepository.appearance.themeMode.collect { mode ->
                    splashScreen.setSplashScreenTheme(
                        when (mode) {
                            AppThemeMode.SYSTEM -> 0
                            AppThemeMode.LIGHT -> R.style.Theme_Podium_SplashLight
                            AppThemeMode.DARK -> R.style.Theme_Podium_SplashDark
                        }
                    )
                }
            }
        }

        val deepLink = intent.extractDeepLink()

        enableEdgeToEdge()
        setContent {
            // create default lists if they don't exist
            LaunchedEffect(Unit) {
                db.lists().createFavorites()
                db.lists().createHearLater()
            }

            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { }

            // request notification permission
            LaunchedEffect(Unit) {
                if(Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@LaunchedEffect
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }

            CompositionLocalProvider(
                LocalDatabase provides db,
                LocalSettingsRepository provides settingsRepository
            ) {
                PodiumApp(
                    deepLink
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val sessionToken = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            if (controllerFuture === future) {
                try {
                    val controller = future.get()
                    mediaController = controller
                    mediaPlayerViewModel.registerMediaController(controller)
                } catch (e: Exception) {
                    Log.w("AppActivity", "Failed to connect to playback service", e)
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        mediaPlayerViewModel.unregisterMediaController()
        val future = controllerFuture
        controllerFuture = null
        mediaController = null
        future?.let { MediaController.releaseFuture(it) }
        super.onStop()
    }
}
