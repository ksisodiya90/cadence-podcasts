package app.podiumpodcasts.podium.ui.vm

/** Search only existing indices and never remove the currently playing item. */
internal fun findRemovableQueueIndex(count: Int, currentIndex: Int, episodeId: String, episodeAt: (Int) -> String?): Int? =
    (0 until count).firstOrNull { index -> index != currentIndex && episodeAt(index) == episodeId }
