package app.podiumpodcasts.podium.manager

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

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

    fun export(source: File, target: File, validate: (File) -> Unit, withWriterLock: (() -> Unit) -> Unit) {
        val stage = Files.createTempDirectory(target.absoluteFile.parentFile!!.toPath(), "snapshot-").toFile()
        try {
            val snapshot = stage.resolve(DATABASE_NAME)
            val wal = stage.resolve("$DATABASE_NAME-wal")
            withWriterLock {
                source.copyTo(snapshot)
                val log = File(source.parentFile, wal.name)
                if (log.exists() && log.length() > 0) log.copyTo(wal)
            }
            if (snapshot.length() + wal.length() > MAX_EXTRACTED_BYTES) {
                throw IOException("Snapshot exceeds restore limit")
            }
            validate(stage)
            val archive = stage.resolve("backup.zip")
            ZipOutputStream(archive.outputStream().buffered()).use { zip ->
                for (part in listOfNotNull(snapshot, wal.takeIf { it.exists() })) {
                    zip.putNextEntry(ZipEntry(part.name))
                    part.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            Files.move(archive.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            stage.deleteRecursively()
        }
    }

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
