package app.podiumpodcasts.podium.api.db.model

import androidx.room.ColumnInfo
import androidx.room.Entity

/**
 * Time actually spent listening to one show on one day. It keeps its own title and image and has no
 * foreign key, so removing a show doesn't change past weeks.
 */
@Entity(tableName = "listening", primaryKeys = ["day", "origin"])
data class ListeningModel(
    @ColumnInfo("day")
    val day: Long, // LocalDate.toEpochDay() in the phone's time zone
    @ColumnInfo("origin")
    val origin: String,
    @ColumnInfo("podcastTitle")
    val podcastTitle: String,
    @ColumnInfo("imageUrl")
    val imageUrl: String?,
    @ColumnInfo("ms")
    val ms: Long
)
