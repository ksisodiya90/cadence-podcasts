package app.podiumpodcasts.podium.api.db.model

import androidx.room.ColumnInfo
import androidx.room.Entity

enum class ProblemKind { FEED, DOWNLOAD, SYNC }

/** Something that failed in the background and still needs attention. Removed once it works again. */
@Entity(tableName = "problem", primaryKeys = ["kind", "subject"])
data class ProblemModel(
    @ColumnInfo("kind")
    val kind: ProblemKind,
    @ColumnInfo("subject")
    val subject: String, // the podcast's origin, the episode's id, or "" for sync
    @ColumnInfo("title")
    val title: String,
    @ColumnInfo("message")
    val message: String, // technical detail, may be empty
    @ColumnInfo("timestamp")
    val timestamp: Long = System.currentTimeMillis()
)
