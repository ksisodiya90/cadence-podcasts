package app.podiumpodcasts.podium.manager

import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.ProblemKind
import app.podiumpodcasts.podium.background.problemSolved

class SubscriptionManager(
    val db: AppDatabase
) {

    suspend fun subscribe(origin: String) {
        db.podcastSubscriptions()
            .subscribe(origin)

        db.syncActions()
            .addSubscribe(origin)
    }

    suspend fun unsubscribe(origin: String) {
        db.podcastSubscriptions()
            .unsubscribe(origin)

        db.syncActions()
            .addUnsubscribe(origin)

        db.problemSolved(ProblemKind.FEED, origin)
    }

}