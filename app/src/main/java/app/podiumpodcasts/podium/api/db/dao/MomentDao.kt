package app.podiumpodcasts.podium.api.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.podiumpodcasts.podium.api.db.model.MomentModel
import kotlinx.coroutines.flow.Flow

@Dao
interface MomentDao {

    @Query("SELECT * FROM moment ORDER BY createdAt DESC")
    fun all(): Flow<List<MomentModel>>

    @Query("SELECT COUNT(*) FROM moment")
    fun count(): Flow<Int>

    @Query("SELECT startMs FROM moment WHERE episodeId=:episodeId")
    fun startsIn(episodeId: String): Flow<List<Long>>

    /** Returns -1 if this line is already saved. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(moment: MomentModel): Long

    @Query("UPDATE moment SET note=:note WHERE id=:id")
    suspend fun setNote(id: Int, note: String)

    @Delete
    suspend fun delete(moment: MomentModel)

    /** Returns 0 if the moment has a note, so a quick tap can't lose what the user wrote. */
    @Query("DELETE FROM moment WHERE episodeId=:episodeId AND startMs=:startMs AND note=''")
    suspend fun deleteWithoutNote(episodeId: String, startMs: Long): Int

}
