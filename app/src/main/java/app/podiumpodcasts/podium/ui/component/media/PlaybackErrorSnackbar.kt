package app.podiumpodcasts.podium.ui.component.media

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.PlaybackException
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.ui.vm.MediaPlayerViewModel

/** Says why playback stopped and offers to try again; the player itself hides after an error. */
@Composable
fun PlaybackErrorSnackbar(modifier: Modifier = Modifier) {
    val vm = viewModel<MediaPlayerViewModel>()
    val hostState = remember { SnackbarHostState() }

    val error = vm.playbackError
    val message = stringResource(
        when (error?.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> R.string.playback_error_connection

            else -> R.string.playback_error_episode
        }
    )
    val retry = stringResource(R.string.common_action_try_again)

    LaunchedEffect(error) {
        if (error == null) return@LaunchedEffect
        val result = hostState.showSnackbar(
            message = message,
            actionLabel = retry,
            withDismissAction = true,
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) vm.play()
    }

    SnackbarHost(hostState = hostState, modifier = modifier)
}
