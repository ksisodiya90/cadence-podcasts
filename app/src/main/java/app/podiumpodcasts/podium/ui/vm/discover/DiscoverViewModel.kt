package app.podiumpodcasts.podium.ui.vm.discover

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.apple.ApplePodcastClient
import app.podiumpodcasts.podium.api.apple.model.Genre
import app.podiumpodcasts.podium.api.directory.DiscoverSource
import app.podiumpodcasts.podium.api.directory.MultiSourceDirectoryRepository
import app.podiumpodcasts.podium.api.directory.P20SubFilter
import app.podiumpodcasts.podium.api.model.PodcastPreviewModel
import app.podiumpodcasts.podium.ui.dialog.bottomsheet.PodcastPreviewBottomSheetState
import kotlinx.coroutines.launch

enum class Topics(
    @param:StringRes val label: Int,
    val genre: Genre?
) {
    ALL(R.string.topic_all, null),
    NEWS(R.string.topic_news, Genre.NEWS),
    CULTURE(R.string.topic_culture, Genre.CULTURE),
    EDUCATION(R.string.topic_education, Genre.EDUCATION),
    COMEDY(R.string.topic_comedy, Genre.COMEDY),
    TECHNOLOGY(R.string.topic_technology, Genre.TECHNOLOGY),
    SCIENCE(R.string.topic_science, Genre.SCIENCE),
    TRUE_CRIME(R.string.topic_true_crime, Genre.TRUE_CRIME),
    HEALTH_AND_FITNESS(R.string.topic_health_and_fitness, Genre.HEALTH_AND_FITNESS),
    BUSINESS(R.string.topic_business, Genre.BUSINESS),
    DOCUMENTARY(R.string.topic_documentary, Genre.DOCUMENTARY),
    HISTORY(R.string.topic_history, Genre.HISTORY),
    PLACES_AND_TRAVEL(R.string.topic_places_and_travel, Genre.PLACES_AND_TRAVEL),
    FOOD(R.string.topic_food, Genre.FOOD),
    ARTS(R.string.topic_arts, Genre.ARTS),
    MUSIC(R.string.topic_music, Genre.MUSIC),
    BOOKS(R.string.topic_books, Genre.BOOKS),
    SPORTS(R.string.topic_sports, Genre.SPORTS),
    TV_AND_FILM(R.string.topic_tv_and_film, Genre.TV_AND_FILM),
    MENTAL_HEALTH(R.string.topic_mental_health, Genre.MENTAL_HEALTH),
    SELF_IMPROVEMENT(R.string.topic_self_improvement, Genre.SELF_IMPROVEMENT),
    RELATIONSHIPS(R.string.topic_relationships, Genre.RELATIONSHIPS),
    RELIGION_AND_SPIRITUALITY(
        R.string.topic_religion_and_spirituality,
        Genre.RELIGION_AND_SPIRITUALITY
    ),
    KIDS_AND_FAMILY(R.string.topic_kids_and_family, Genre.KIDS_AND_FAMILY)
}

interface State {
    class Loading : State
    data class Done(
        val result: List<PodcastPreviewModel>,
        val countryCode: String
    ) : State

    data class Error(val error: String) : State
}

class DiscoverViewModel : ViewModel() {

    val applePodcastClient = ApplePodcastClient()
    val previewBottomSheetState = PodcastPreviewBottomSheetState()

    var selectedSource by mutableStateOf(DiscoverSource.APPLE_CHARTS)
    var selectedTopic by mutableStateOf(Topics.ALL)
    var selectedP20SubFilter by mutableStateOf(P20SubFilter.ALL)

    val states = mutableStateMapOf<String, State>()

    fun stateKey(
        source: DiscoverSource = selectedSource,
        topic: Topics = selectedTopic,
        subFilter: P20SubFilter = selectedP20SubFilter,
        countryCode: String
    ): String = when (source) {
        DiscoverSource.CHAPTERS_AND_CC -> "${source.name}:${subFilter.name}"
        DiscoverSource.APPLE_CHARTS -> "${source.name}:$countryCode:${topic.name}"
        DiscoverSource.PODVERSE_TOP, DiscoverSource.FYYD -> "${source.name}:${topic.name}"
    }

    fun clickPodcastPreview(preview: PodcastPreviewModel) {
        if (preview.fetchUrl.startsWith("itunes-lookup:")) {
            viewModelScope.launch {
                try {
                    preview.fetchUrl = applePodcastClient.lookup.getRssFeedUrl(
                        id = preview.fetchUrl.replaceFirst("itunes-lookup:", "")
                    )
                    previewBottomSheetState.show(preview)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        } else {
            previewBottomSheetState.show(preview)
        }
    }

    fun loadCurrent(
        countryCode: String,
        forceRefresh: Boolean = false
    ) {
        val source = selectedSource
        val topic = selectedTopic
        val subFilter = selectedP20SubFilter
        val key = stateKey(source, topic, subFilter, countryCode)

        if (!forceRefresh && states[key] is State.Done) return

        states[key] = State.Loading()
        viewModelScope.launch {
            states[key] = try {
                val items = when (source) {
                    DiscoverSource.CHAPTERS_AND_CC ->
                        MultiSourceDirectoryRepository.loadChaptersAndCcSpotlight(subFilter)

                    DiscoverSource.APPLE_CHARTS ->
                        applePodcastClient.topPodcasts.load(
                            countryCode = countryCode,
                            genre = topic.genre
                        ).map { it.copy(sourceLabel = "Apple") }

                    DiscoverSource.PODVERSE_TOP ->
                        MultiSourceDirectoryRepository.loadPodverseCharts(topic)

                    DiscoverSource.FYYD ->
                        MultiSourceDirectoryRepository.loadFyydCharts(topic)
                }

                State.Done(
                    result = items,
                    countryCode = countryCode
                )
            } catch (e: Exception) {
                e.printStackTrace()
                State.Error(e.message ?: "Unable to load podcasts")
            }
        }
    }
}