package app.podiumpodcasts.podium.api.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.podiumpodcasts.podium.api.db.model.ListeningModel
import kotlinx.coroutines.flow.Flow

@Dao
interface ListeningDao {

    @Query("SELECT * FROM listening WHERE day>=:fromDay ORDER BY day ASC")
    fun since(fromDay: Long): Flow<List<ListeningModel>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(row: ListeningModel): Long

    @Query("UPDATE listening SET ms=ms+:ms, podcastTitle=:podcastTitle, imageUrl=:imageUrl WHERE day=:day AND origin=:origin")
    suspend fun addTo(day: Long, origin: String, podcastTitle: String, imageUrl: String?, ms: Long)

    /** Adds to what was already heard of this show that day. */
    @Transaction
    suspend fun add(row: ListeningModel) {
        if (insert(row) == -1L) addTo(row.day, row.origin, row.podcastTitle, row.imageUrl, row.ms)
    }

}
