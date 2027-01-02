package app.podiumpodcasts.podium.api.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.podiumpodcasts.podium.api.db.model.ProblemKind
import app.podiumpodcasts.podium.api.db.model.ProblemModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Dao
interface ProblemDao {

    /** Leaves out entries whose subscription, episode or unfinished download no longer exists. */
    @Query(
        """
        SELECT * FROM problem
        WHERE kind = 'SYNC'
           OR (kind = 'FEED' AND subject IN (SELECT origin FROM podcastSubscription))
           OR (kind = 'DOWNLOAD' AND subject IN (
                SELECT d.episodeId FROM podcastEpisodeDownload d
                JOIN podcastEpisode e ON e.id = d.episodeId
                WHERE d.state != 2
           ))
        ORDER BY timestamp DESC
    """
    )
    fun all(): Flow<List<ProblemModel>>

    fun count(): Flow<Int> = all().map { it.size }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun report(problem: ProblemModel)

    @Query("DELETE FROM problem WHERE kind=:kind AND subject=:subject")
    suspend fun solved(kind: ProblemKind, subject: String)

}
