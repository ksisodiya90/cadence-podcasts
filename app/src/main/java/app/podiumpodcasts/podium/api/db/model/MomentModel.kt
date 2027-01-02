package app.podiumpodcasts.podium.api.db.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A line the user saved from an episode. It keeps its own copy of the text and titles and has no
 * foreign key, so it survives deleting the podcast or the transcript.
 */
@Entity(
    tableName = "moment",
    indices = [Index(value = ["episodeId", "startMs"], unique = true)]
)
data class MomentModel(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo("id")
    val id: Int = 0,
    @ColumnInfo("episodeId")
    val episodeId: String,
    @ColumnInfo("episodeTitle")
    val episodeTitle: String,
    @ColumnInfo("podcastTitle")
    val podcastTitle: String,
    @ColumnInfo("imageUrl")
    val imageUrl: String?,
    @ColumnInfo("startMs")
    val startMs: Long,
    @ColumnInfo("text")
    val text: String, // empty when the episode had no timed transcript
    @ColumnInfo("note")
    val note: String = "",
    @ColumnInfo("createdAt")
    val createdAt: Long = System.currentTimeMillis()
)
