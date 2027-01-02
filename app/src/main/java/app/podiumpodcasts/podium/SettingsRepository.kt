package app.podiumpodcasts.podium

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.podiumpodcasts.podium.security.SyncCredentialCipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    produceMigrations = { listOf(SyncCredentialMigration()) }
)

/** DataStore commits the migration atomically before exposing settings to readers. */
private class SyncCredentialMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        currentData.contains(SettingsKeys.SYNC_PASSWORD) || currentData.contains(SettingsKeys.SYNC_AUTH)

    override suspend fun migrate(currentData: Preferences): Preferences {
        val next = currentData.toMutablePreferences()
        try {
            currentData[SettingsKeys.SYNC_PASSWORD]?.let {
                if (!currentData.contains(SettingsKeys.SYNC_PASSWORD_ENCRYPTED)) {
                    next[SettingsKeys.SYNC_PASSWORD_ENCRYPTED] = SyncCredentialCipher.encrypt(it, "password")
                }
            }
            currentData[SettingsKeys.SYNC_AUTH]?.let {
                if (!currentData.contains(SettingsKeys.SYNC_AUTH_ENCRYPTED)) {
                    next[SettingsKeys.SYNC_AUTH_ENCRYPTED] = SyncCredentialCipher.encrypt(it, "auth")
                }
            }
        } catch (_: Exception) {
            // Fail closed if this device cannot protect the old credentials. Preserve other preferences.
            next.remove(SettingsKeys.SYNC_PASSWORD_ENCRYPTED)
            next.remove(SettingsKeys.SYNC_AUTH_ENCRYPTED)
            next[SettingsKeys.SYNC_ENABLE] = false
        }
        next.remove(SettingsKeys.SYNC_PASSWORD)
        next.remove(SettingsKeys.SYNC_AUTH)
        return next
    }

    override suspend fun cleanUp() = Unit
}

object SettingsKeys {
    val APPEARANCE_ENABLE_ARTWORK_COLORS = booleanPreferencesKey("appearance_enable_artwork_colors")
    val APPEARANCE_ENABLE_DYNAMIC_COLORS = booleanPreferencesKey("appearance_enable_dynamic_colors")
    val APPEARANCE_THEME_MODE = stringPreferencesKey("appearance_theme_mode")
    val APPEARANCE_AMOLED_BLACK = booleanPreferencesKey("appearance_amoled_black")
    val APPEARANCE_ACCENT_COLOR = stringPreferencesKey("appearance_accent_color")
    val APPEARANCE_USE_ALTERNATIVE_BRANDING =
        booleanPreferencesKey("appearance_use_alternative_branding")

    val PLAYER_SHOW_LIVE_TRANSCRIPT = booleanPreferencesKey("player_show_live_transcript")
    val PLAYER_LIVE_SENTENCES = intPreferencesKey("player_live_sentences")
    val PLAYER_HIDDEN_BUTTONS = stringSetPreferencesKey("player_hidden_buttons")

    val BEHAVIOR_PLAYER_PLAYBACK_SPEED =
        floatPreferencesKey("behavior_player_playback_speed")
    val BEHAVIOR_PLAYER_SKIP_SILENCE =
        booleanPreferencesKey("behavior_player_skip_silence")
    val BEHAVIOR_DISCOVER_COUNTRY_CODE =
        stringPreferencesKey("behavior_discover_country_code")
    val BEHAVIOR_PLAYER_SEEK_BACK_INCREMENT =
        longPreferencesKey("behavior_player_seek_back_increment")
    val BEHAVIOR_PLAYER_SEEK_FORWARD_INCREMENT =
        longPreferencesKey("behavior_player_seek_forward_increment")
    val BEHAVIOR_UPDATE_PODCASTS_IN_ROAMING =
        booleanPreferencesKey("behavior_update_podcasts_in_roaming")
    val BEHAVIOR_UPDATE_PODCASTS_INTERVAL_MINUTES =
        intPreferencesKey("behavior_update_podcasts_interval_minutes")
    val BEHAVIOR_DOWNLOAD_METERED = booleanPreferencesKey("behavior_download_metered")
    val BEHAVIOR_DOWNLOAD_IN_ROAMING = booleanPreferencesKey("behavior_download_in_roaming")
    val BEHAVIOR_AUTO_DOWNLOADS_APPLY_SETTINGS =
        booleanPreferencesKey("behavior_auto_downloads_apply_settings")
    val BEHAVIOR_DELETE_PLAYED_DOWNLOADS = booleanPreferencesKey("behavior_delete_played_downloads")
    val BEHAVIOR_DELETE_DOWNLOADS_AFTER_SECONDS =
        intPreferencesKey("behavior_delete_downloads_after_seconds")

    val SYNC_ENABLE = booleanPreferencesKey("sync_enable")
    val SYNC_TYPE = stringPreferencesKey("sync_type")
    val SYNC_BASE_URL = stringPreferencesKey("sync_base_url")
    val SYNC_DEVICE_CAPTION = stringPreferencesKey("sync_device_caption")
    val SYNC_DEVICE_ID = stringPreferencesKey("sync_device_id")
    val SYNC_USERNAME = stringPreferencesKey("sync_username")
    val SYNC_PASSWORD = stringPreferencesKey("sync_password")
    val SYNC_AUTH = stringPreferencesKey("sync_auth")
    val SYNC_PASSWORD_ENCRYPTED = stringPreferencesKey("sync_password_encrypted_v1")
    val SYNC_AUTH_ENCRYPTED = stringPreferencesKey("sync_auth_encrypted_v1")
    val SYNC_TIMESTAMP_SUBSCRIPTIONS = longPreferencesKey("sync_timestamp_subscriptions")
    val SYNC_TIMESTAMP_EPISODE_ACTIONS = longPreferencesKey("sync_timestamp_episode_actions")

    val PRIVACY_DISABLE_APPLE_PODCASTS_API =
        booleanPreferencesKey("privacy_disable_apple_podcasts_api")

    val DEBUG_ENABLE_UPDATE_NOTIFICATION = booleanPreferencesKey("debug_enable_update_notification")
    val DEBUG_ENABLE_NIGHTLY_NOTIFICATION =
        booleanPreferencesKey("debug_enable_nightly_notification")
}

enum class AppThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AppAccentPalette(val key: String, val label: String, val seedArgb: Int) {
    DYNAMIC("dynamic", "Wallpaper", 0),
    CORAL("coral", "Coral", 0xFFC83E2B.toInt()),
    OCEAN("ocean", "Ocean", 0xFF1F6FEB.toInt()),
    EMERALD("emerald", "Emerald", 0xFF15803D.toInt()),
    VIOLET("violet", "Violet", 0xFF7C3AED.toInt()),
    AMBER("amber", "Amber", 0xFFD97706.toInt()),
    ROSE("rose", "Rose", 0xFFDB2777.toInt());

    companion object {
        fun fromKey(key: String?): AppAccentPalette =
            entries.firstOrNull { it.key == key } ?: CORAL
    }
}

/** Buttons on the playing page that can be hidden in the player settings. */
enum class PlayerButton(val key: String) {
    LIKE("like"),
    SPEED("speed"),
    CHAPTERS("chapters"),
    TRANSCRIPT("transcript"),
    SLEEP_TIMER("sleep_timer"),
    UP_NEXT("up_next"),
    INFO("info"),
    SAVE("save"),
    MOMENT("moment")
}

class SettingsRepository(val context: Context) {

    val dataStore = context.dataStore

    val appearance = Appearance()
    val player = Player()
    val behavior = Behavior()
    val sync = Sync()
    val privacy = Privacy()
    val debug = Debug()

    inner class Appearance {
        val enableArtworkColors: Flow<Boolean> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.APPEARANCE_ENABLE_ARTWORK_COLORS] ?: true
            }

        suspend fun setEnableArtworkColors(enable: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.APPEARANCE_ENABLE_ARTWORK_COLORS] = enable
        }

        val enableDynamicColors: Flow<Boolean> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.APPEARANCE_ENABLE_DYNAMIC_COLORS] ?: true
            }

        suspend fun setEnableDynamicColors(enable: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.APPEARANCE_ENABLE_DYNAMIC_COLORS] = enable
        }

        val themeMode: Flow<AppThemeMode> = dataStore.data
            .map { preferences ->
                AppThemeMode.fromKey(preferences[SettingsKeys.APPEARANCE_THEME_MODE])
            }

        suspend fun setThemeMode(mode: AppThemeMode) = dataStore.edit { preferences ->
            preferences[SettingsKeys.APPEARANCE_THEME_MODE] = mode.key
        }

        val amoledBlack: Flow<Boolean> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.APPEARANCE_AMOLED_BLACK] ?: false
            }

        suspend fun setAmoledBlack(enable: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.APPEARANCE_AMOLED_BLACK] = enable
        }

        val accentPalette: Flow<AppAccentPalette> = dataStore.data
            .map { preferences ->
                AppAccentPalette.fromKey(preferences[SettingsKeys.APPEARANCE_ACCENT_COLOR])
            }

        suspend fun setAccentPalette(palette: AppAccentPalette) = dataStore.edit { preferences ->
            preferences[SettingsKeys.APPEARANCE_ACCENT_COLOR] = palette.key
        }

        val useAlternativeBranding: Flow<Boolean> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.APPEARANCE_USE_ALTERNATIVE_BRANDING] ?: false
            }

        suspend fun setUseAlternativeBranding(context: Context, enable: Boolean): Preferences {
            val default = ComponentName(context.packageName, "app.podiumpodcasts.podium.Default")
            val alias = ComponentName(context.packageName, "app.podiumpodcasts.podium.Alias")

            context.packageManager.setComponentEnabledSetting(
                if(enable) alias else default,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )

            context.packageManager.setComponentEnabledSetting(
                if(enable) default else alias,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )

            return dataStore.edit { preferences ->
                preferences[SettingsKeys.APPEARANCE_USE_ALTERNATIVE_BRANDING] = enable
            }
        }
    }

    inner class Player {
        val showLiveTranscript: Flow<Boolean> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.PLAYER_SHOW_LIVE_TRANSCRIPT] ?: false
            }

        suspend fun setShowLiveTranscript(show: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.PLAYER_SHOW_LIVE_TRANSCRIPT] = show
        }

        val liveSentences: Flow<Int> = dataStore.data
            .map { preferences ->
                (preferences[SettingsKeys.PLAYER_LIVE_SENTENCES] ?: 1).coerceIn(1, 3)
            }

        suspend fun setLiveSentences(count: Int) = dataStore.edit { preferences ->
            preferences[SettingsKeys.PLAYER_LIVE_SENTENCES] = count
        }

        val hiddenButtons: Flow<Set<PlayerButton>> = dataStore.data
            .map { preferences ->
                val keys = preferences[SettingsKeys.PLAYER_HIDDEN_BUTTONS].orEmpty()
                PlayerButton.entries.filter { it.key in keys }.toSet()
            }

        suspend fun setButtonVisible(button: PlayerButton, visible: Boolean) = dataStore.edit { preferences ->
            val keys = preferences[SettingsKeys.PLAYER_HIDDEN_BUTTONS].orEmpty()
            preferences[SettingsKeys.PLAYER_HIDDEN_BUTTONS] = if (visible) keys - button.key else keys + button.key
        }
    }

    inner class Behavior {
        val playerPlaybackSpeed: Flow<Float> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.BEHAVIOR_PLAYER_PLAYBACK_SPEED] ?: 1f
            }

        suspend fun setPlayerPlaybackSpeed(speed: Float) = dataStore.edit { preferences ->
            preferences[SettingsKeys.BEHAVIOR_PLAYER_PLAYBACK_SPEED] = speed
        }

        val playerSkipSilence: Flow<Boolean> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.BEHAVIOR_PLAYER_SKIP_SILENCE] ?: false
            }

        suspend fun setPlayerSkipSilence(enable: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.BEHAVIOR_PLAYER_SKIP_SILENCE] = enable
        }

        fun getDiscoverCountryCode(default: String): Flow<String> {
            return dataStore.data.map { preferences ->
                preferences[SettingsKeys.BEHAVIOR_DISCOVER_COUNTRY_CODE]
                    ?: default
            }
        }

        suspend fun setDiscoverCountryCode(cc: String) = dataStore.edit { preferences ->
            preferences[SettingsKeys.BEHAVIOR_DISCOVER_COUNTRY_CODE] = cc
        }

        val playerSeekBackIncrement: Flow<Long> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.BEHAVIOR_PLAYER_SEEK_BACK_INCREMENT] ?: 30000
            }

        suspend fun setPlayerSeekBackIncrement(increment: Long) = dataStore.edit { preferences ->
            preferences[SettingsKeys.BEHAVIOR_PLAYER_SEEK_BACK_INCREMENT] = increment
        }

        val playerSeekForwardIncrement: Flow<Long> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.BEHAVIOR_PLAYER_SEEK_FORWARD_INCREMENT] ?: 30000
            }

        suspend fun setPlayerSeekForwardIncrement(increment: Long) = dataStore.edit { preferences ->
            preferences[SettingsKeys.BEHAVIOR_PLAYER_SEEK_FORWARD_INCREMENT] = increment
        }

        val updatePodcastsInRoaming: Flow<Boolean> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.BEHAVIOR_UPDATE_PODCASTS_IN_ROAMING] ?: false
            }

        suspend fun setUpdatePodcastsInRoaming(enable: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.BEHAVIOR_UPDATE_PODCASTS_IN_ROAMING] = enable
        }

        val updatePodcastsIntervalMinutes: Flow<Int> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.BEHAVIOR_UPDATE_PODCASTS_INTERVAL_MINUTES] ?: 60
            }

        suspend fun setUpdatePodcastsIntervalMinutes(minutes: Int) = dataStore.edit { preferences ->
            preferences[SettingsKeys.BEHAVIOR_UPDATE_PODCASTS_INTERVAL_MINUTES] = minutes
        }

        val downloadMetered: Flow<Boolean> = dataStore.data
            .map { preferences -> preferences[SettingsKeys.BEHAVIOR_DOWNLOAD_METERED] ?: false }

        suspend fun setDownloadMetered(enable: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.BEHAVIOR_DOWNLOAD_METERED] = enable
        }

        val downloadInRoaming: Flow<Boolean> = dataStore.data
            .map { preferences -> preferences[SettingsKeys.BEHAVIOR_DOWNLOAD_IN_ROAMING] ?: false }

        suspend fun setDownloadInRoaming(enable: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.BEHAVIOR_DOWNLOAD_IN_ROAMING] = enable
        }

        val applySettingsForAutoDownloads: Flow<Boolean> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.BEHAVIOR_AUTO_DOWNLOADS_APPLY_SETTINGS] ?: false
            }

        suspend fun setApplySettingsForAutoDownloads(enable: Boolean) =
            dataStore.edit { preferences ->
                preferences[SettingsKeys.BEHAVIOR_AUTO_DOWNLOADS_APPLY_SETTINGS] = enable
            }

        val deletePlayedDownloads: Flow<Boolean> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.BEHAVIOR_DELETE_PLAYED_DOWNLOADS] ?: false
            }

        suspend fun setDeletePlayedDownloads(enabled: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.BEHAVIOR_DELETE_PLAYED_DOWNLOADS] = enabled
        }

        val deleteDownloadsAfterSeconds: Flow<Int> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.BEHAVIOR_DELETE_DOWNLOADS_AFTER_SECONDS] ?: -1
            }

        suspend fun setDeleteDownloadsAfterSeconds(seconds: Int) = dataStore.edit { preferences ->
            preferences[SettingsKeys.BEHAVIOR_DELETE_DOWNLOADS_AFTER_SECONDS] = seconds
        }
    }

    inner class Sync {
        val enable: Flow<Boolean> = dataStore.data.map { preferences ->
            preferences[SettingsKeys.SYNC_ENABLE] ?: false
        }

        suspend fun setEnable(enable: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.SYNC_ENABLE] = enable
        }

        val type: Flow<String> = dataStore.data.map { preferences ->
            preferences[SettingsKeys.SYNC_TYPE] ?: "gpodder"
        }

        suspend fun setType(type: String) = dataStore.edit { preferences ->
            preferences[SettingsKeys.SYNC_TYPE] = type
        }

        val baseUrl: Flow<String> = dataStore.data.map { preferences ->
            preferences[SettingsKeys.SYNC_BASE_URL] ?: "https://gpodder.net"
        }

        suspend fun setBaseUrl(baseUrl: String) = dataStore.edit { preferences ->
            preferences[SettingsKeys.SYNC_BASE_URL] = baseUrl
        }

        val deviceId: Flow<String> = dataStore.data.map { preferences ->
            preferences[SettingsKeys.SYNC_DEVICE_ID] ?: ""
        }

        suspend fun setDeviceId(deviceId: String) = dataStore.edit { preferences ->
            preferences[SettingsKeys.SYNC_DEVICE_ID] = deviceId
        }

        val deviceCaption: Flow<String> = dataStore.data.map { preferences ->
            preferences[SettingsKeys.SYNC_DEVICE_CAPTION] ?: ""
        }

        suspend fun setDeviceCaption(deviceCaption: String) = dataStore.edit { preferences ->
            preferences[SettingsKeys.SYNC_DEVICE_CAPTION] = deviceCaption
        }

        val username: Flow<String> = dataStore.data.map { preferences ->
            preferences[SettingsKeys.SYNC_USERNAME] ?: ""
        }

        suspend fun setUsername(username: String) = dataStore.edit { preferences ->
            preferences[SettingsKeys.SYNC_USERNAME] = username
        }

        val password: Flow<String> = dataStore.data.map { preferences ->
            withContext(Dispatchers.IO) { SyncCredentialCipher.decrypt(preferences[SettingsKeys.SYNC_PASSWORD_ENCRYPTED].orEmpty(), "password") }
        }

        suspend fun setPassword(password: String) = withContext(Dispatchers.IO) {
            val encrypted = SyncCredentialCipher.encrypt(password, "password")
            dataStore.edit { preferences ->
                preferences.remove(SettingsKeys.SYNC_PASSWORD)
                preferences[SettingsKeys.SYNC_PASSWORD_ENCRYPTED] = encrypted
            }
        }

        val auth: Flow<String> = dataStore.data.map { preferences ->
            withContext(Dispatchers.IO) { SyncCredentialCipher.decrypt(preferences[SettingsKeys.SYNC_AUTH_ENCRYPTED].orEmpty(), "auth") }
        }

        suspend fun setAuth(auth: String) = withContext(Dispatchers.IO) {
            val encrypted = SyncCredentialCipher.encrypt(auth, "auth")
            dataStore.edit { preferences ->
                preferences.remove(SettingsKeys.SYNC_AUTH)
                preferences[SettingsKeys.SYNC_AUTH_ENCRYPTED] = encrypted
            }
        }

        val timestampSubscriptions: Flow<Long> = dataStore.data.map { preferences ->
            preferences[SettingsKeys.SYNC_TIMESTAMP_SUBSCRIPTIONS] ?: 0L
        }

        suspend fun setTimestampSubscriptions(timestamp: Long) = dataStore.edit { preferences ->
            preferences[SettingsKeys.SYNC_TIMESTAMP_SUBSCRIPTIONS] = timestamp
        }

        val timestampEpisodeActions: Flow<Long> = dataStore.data.map { preferences ->
            preferences[SettingsKeys.SYNC_TIMESTAMP_EPISODE_ACTIONS] ?: 0L
        }

        suspend fun setTimestampEpisodeActions(timestamp: Long) = dataStore.edit { preferences ->
            preferences[SettingsKeys.SYNC_TIMESTAMP_EPISODE_ACTIONS] = timestamp
        }
    }

    inner class Privacy {
        val disableApplePodcastsApi: Flow<Boolean> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.PRIVACY_DISABLE_APPLE_PODCASTS_API] ?: false
            }

        suspend fun setDisableApplePodcastsApi(disable: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.PRIVACY_DISABLE_APPLE_PODCASTS_API] = disable
        }
    }

    inner class Debug {
        val enableUpdateNotification: Flow<Boolean> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.DEBUG_ENABLE_UPDATE_NOTIFICATION] ?: false
            }

        suspend fun setEnableUpdateNotification(enable: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.DEBUG_ENABLE_UPDATE_NOTIFICATION] = enable
        }

        val enableNightlyNotification: Flow<Boolean> = dataStore.data
            .map { preferences ->
                preferences[SettingsKeys.DEBUG_ENABLE_NIGHTLY_NOTIFICATION] ?: false
            }

        suspend fun setEnableNightlyNotification(enable: Boolean) = dataStore.edit { preferences ->
            preferences[SettingsKeys.DEBUG_ENABLE_NIGHTLY_NOTIFICATION] = enable
        }
    }
}