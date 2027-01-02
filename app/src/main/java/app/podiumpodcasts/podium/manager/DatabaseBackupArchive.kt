package app.podiumpodcasts.podium.manager

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

const val DATABASE_NAME = "podiumDB"
const val DATABASE_EXTENSION = "podiumdb"

val DATABASE_BACKUP_FILES = arrayOf(
    "podiumDB",
    "podiumDB-shm",
    "podiumDB-wal"
)

/** Strict, bounded parser shared by restore validation and staging. */
internal object DatabaseBackupArchive {
    private const val MAX_EXTRACTED_BYTES = 1024L * 1024L * 1024L
    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    fun unpack(input: InputStream, destination: File) {
        check(destination.isDirectory && destination.list().orEmpty().isEmpty())
        val seen = mutableSetOf<String>()
        var total = 0L
        val buffer = ByteArray(32 * 1024)
        val allowed = DATABASE_BACKUP_FILES.toSet()
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory || entry.name !in allowed || !seen.add(entry.name)) {
                    throw IOException("Invalid or duplicate backup entry")
                }
                File(destination, entry.name).outputStream().buffered().use { out ->
                    while (true) {
                        val read = zip.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > MAX_EXTRACTED_BYTES) throw IOException("Backup is too large")
                        out.write(buffer, 0, read)
                    }
                }
                zip.closeEntry()
            }
        }
        if (DATABASE_NAME !in seen) throw IOException("Backup database is missing")
        File(destination, DATABASE_NAME).inputStream().use { stream ->
            val header = ByteArray(SQLITE_HEADER.size)
            var offset = 0
            while (offset < header.size) {
                val read = stream.read(header, offset, header.size - offset)
                if (read == -1) break
                offset += read
            }
            if (offset != header.size || !header.contentEquals(SQLITE_HEADER)) throw IOException("Invalid SQLite database")
        }
        // SQLite recreates its shared-memory index; do not install a stale copy.
        File(destination, "$DATABASE_NAME-shm").delete()
    }
}
