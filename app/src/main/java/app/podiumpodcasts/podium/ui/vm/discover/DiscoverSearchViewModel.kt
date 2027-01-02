package app.podiumpodcasts.podium.ui.vm.discover

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.podiumpodcasts.podium.api.apple.ApplePodcastClient
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.directory.MultiSourceDirectoryRepository
import app.podiumpodcasts.podium.api.model.PodcastPreviewModel
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.PodcastPreviewBottomSheetState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

interface DiscoverSearchState {
    class Idle : DiscoverSearchState
    class Loading : DiscoverSearchState
    class Empty : DiscoverSearchState
    data class Done(
        val result: List<PodcastPreviewModel>
    ) : DiscoverSearchState

    data class Error(val error: String) : DiscoverSearchState
}

class DiscoverSearchViewModel(
    val countryCode: String,
    val db: AppDatabase
) : ViewModel() {

    private val applePodcastClient = ApplePodcastClient()
    private var searchJob: Job? = null
    private var searchGeneration = 0L

    val state = mutableStateOf<DiscoverSearchState>(DiscoverSearchState.Idle())
    val selectedSourceFilter = mutableStateOf<String?>(null)
    val gridState = LazyGridState(0, 0)
    val podcastPreviewBottomSheetState = PodcastPreviewBottomSheetState()

    fun search(query: String, includeApple: Boolean = true) {
        val generation = ++searchGeneration
        searchJob?.cancel()
        selectedSourceFilter.value = null
        if (query.isBlank()) {
            state.value = DiscoverSearchState.Idle()
            return
        }

        state.value = DiscoverSearchState.Loading()
        searchJob = viewModelScope.launch {
            val nextState = try {
                val result = MultiSourceDirectoryRepository.searchAllSources(
                    query = query,
                    countryCode = countryCode,
                    includeApple = includeApple,
                    appleClient = applePodcastClient
                )

                if (result.isEmpty()) {
                    DiscoverSearchState.Empty()
                } else {
                    DiscoverSearchState.Done(result)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                DiscoverSearchState.Error(e.message ?: "Search failed")
            }
            ensureActive()
            if (generation == searchGeneration) state.value = nextState
        }
    }
}