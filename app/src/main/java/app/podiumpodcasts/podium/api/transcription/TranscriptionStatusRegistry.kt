package app.podiumpodcasts.podium.api.transcription

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface LocalTranscriptionState {
    data object Idle : LocalTranscriptionState
    data object Queued : LocalTranscriptionState
    data class DownloadingModel(val progress: Float, val downloadedMb: Float, val totalMb: Float) : LocalTranscriptionState
    data class DownloadingAudio(val progress: Float) : LocalTranscriptionState
    data class Transcribing(val progress: Float, val wordCount: Int) : LocalTranscriptionState
    data object GeneratingChapters : LocalTranscriptionState
    data class Completed(val cueCount: Int, val chapterCount: Int) : LocalTranscriptionState
    data class Error(val stage: String, val message: String) : LocalTranscriptionState

    val isActive: Boolean
        get() = this is Queued || this is DownloadingModel ||
            this is DownloadingAudio ||
            this is Transcribing ||
            this is GeneratingChapters
}

/** Atomic status mutations keep concurrent episode updates from overwriting each other. */
internal class TranscriptionStatusRegistry {
    private val mutableStates = MutableStateFlow<Map<String, LocalTranscriptionState>>(emptyMap())
    val states: StateFlow<Map<String, LocalTranscriptionState>> = mutableStates.asStateFlow()

    fun updateState(episodeId: String, state: LocalTranscriptionState) {
        mutableStates.update { it + (episodeId to state) }
    }

    fun clearState(episodeId: String) {
        mutableStates.update { it - episodeId }
    }

    fun clearAll() {
        mutableStates.value = emptyMap()
    }
}
