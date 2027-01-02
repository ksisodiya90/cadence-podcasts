package app.podiumpodcasts.podium.stabilization

import app.podiumpodcasts.podium.manager.DATABASE_NAME
import app.podiumpodcasts.podium.manager.DatabaseBackupArchive
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupStabilizationTest {
    @get:Rule val folder = TemporaryFolder()
    private val header = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    private fun archive(vararg entries: Pair<String, ByteArray>): ByteArrayInputStream {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, body) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(body)
                zip.closeEntry()
            }
        }
        return ByteArrayInputStream(out.toByteArray())
    }

    @Test fun acceptedArchiveStagesDatabaseAndWalButNotSharedMemory() {
        val dir = folder.newFolder("valid")
        DatabaseBackupArchive.unpack(archive(DATABASE_NAME to header, "$DATABASE_NAME-wal" to byteArrayOf(1), "$DATABASE_NAME-shm" to byteArrayOf(2)), dir)
        assertArrayEquals(header, dir.resolve(DATABASE_NAME).readBytes())
        assertTrue(dir.resolve("$DATABASE_NAME-wal").exists())
        assertFalse(dir.resolve("$DATABASE_NAME-shm").exists())
    }

    @Test(expected = IOException::class) fun unexpectedEntryIsRejectedInsteadOfLooping() {
        DatabaseBackupArchive.unpack(archive(DATABASE_NAME to header, "notes.txt" to byteArrayOf(1)), folder.newFolder())
    }

    @Test(expected = IOException::class) fun traversalEntryIsRejected() {
        DatabaseBackupArchive.unpack(archive("../$DATABASE_NAME" to header), folder.newFolder())
    }

    @Test(expected = IOException::class) fun missingDatabaseIsRejected() {
        DatabaseBackupArchive.unpack(archive("$DATABASE_NAME-wal" to byteArrayOf(1)), folder.newFolder())
    }

    @Test(expected = IOException::class) fun wrongFileHeaderIsRejected() {
        DatabaseBackupArchive.unpack(archive(DATABASE_NAME to "not sqlite".toByteArray()), folder.newFolder())
    }

    @Test fun exportUsesLockedSnapshotEvenWhenLiveFilesChange() {
        val dir = folder.newFolder()
        val source = dir.resolve(DATABASE_NAME)
        val wal = dir.resolve("$DATABASE_NAME-wal")
        val target = dir.resolve("backup")
        var locked = false
        DatabaseBackupArchive.export(source, target, { assertFalse(locked) }) { copy ->
            locked = true
            source.writeBytes(header)
            wal.writeText("before")
            copy()
            locked = false
            source.writeText("changed")
            wal.writeText("after")
        }
        val restored = folder.newFolder()
        DatabaseBackupArchive.unpack(target.inputStream(), restored)
        assertArrayEquals(header, restored.resolve(DATABASE_NAME).readBytes())
        assertEquals("before", restored.resolve(wal.name).readText())
    }

    @Test fun invalidSnapshotLeavesPreviousExportIntact() {
        val source = folder.newFile().apply { writeBytes(header) }
        val dir = folder.newFolder()
        val target = dir.resolve("backup").apply { writeText("previous") }
        assertThrows(IOException::class.java) {
            DatabaseBackupArchive.export(source, target, { throw IOException("invalid") }) { it() }
        }
        assertEquals("previous", target.readText())
        assertEquals(listOf("backup"), dir.list()!!.toList())
    }
}
