package app.podiumpodcasts.podium.manager

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import android.text.format.DateFormat
import androidx.core.content.FileProvider
import androidx.room.Room
import app.podiumpodcasts.podium.api.db.ALL_MIGRATIONS
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.DATABASE_VERSION
import java.io.File
import java.util.Date
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class DatabaseManager {
    companion object {
        @Volatile private var database: AppDatabase? = null
        private const val RESTORE_ROOT = "database_restore"
        private const val PENDING = "pending"
        private const val ROLLBACK = "rollback"
        private const val APPLIED = "applied"
        private const val FAILED = "failed"
        private const val READY = ".ready"

        fun build(context: Context): AppDatabase = database ?: synchronized(this) {
            database ?: run {
                val appContext = context.applicationContext
                applyPendingRestore(appContext)
                Room.databaseBuilder(appContext, AppDatabase::class.java, DATABASE_NAME)
                    .addMigrations(*ALL_MIGRATIONS)
                    .enableMultiInstanceInvalidation()
                    .build()
                    .also { database = it }
            }
        }

        fun getDatabaseFile(context: Context): File? {
            return context.getDatabasePath(DATABASE_NAME)
        }

        fun getBackupFile(context: Context): File {
            val backupDir = File(context.cacheDir, "backup")
            // Keep active exports and recently shared files available.
            val cutoff = System.currentTimeMillis() - 86_400_000L
            backupDir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
            backupDir.mkdirs()

            val timestamp = DateFormat.format("yyyy-MM-dd_HHmm", Date()).toString()
            return Files.createTempDirectory(backupDir.toPath(), "export-").toFile()
                .resolve("Backup_$timestamp.$DATABASE_EXTENSION")
        }

        fun writeBackupFile(context: Context, file: File): File {
            val db = build(context).openHelper.writableDatabase
            val source = context.getDatabasePath(DATABASE_NAME)
            DatabaseBackupArchive.export(source, file, ::validateSQLite) { copy ->
                // Hold the SQLite writer lock only for the raw copy, never for compression.
                db.beginTransactionNonExclusive()
                try {
                    copy()
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
            return file
        }

        fun shareBackupFile(
            context: Context,
            file: File,
            title: String
        ): Boolean {
            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(
                Intent.createChooser(
                    shareIntent,
                    title
                )
            )

            return true
        }

        private fun restoreRoot(context: Context): File = File(context.noBackupFilesDir, RESTORE_ROOT).apply {
            check(isDirectory || mkdirs()) { "Could not create restore directory" }
        }

        private fun stageArchive(context: Context, uri: Uri, root: File): File {
            val stage = Files.createTempDirectory(root.toPath(), "stage-").toFile()
            try {
                val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open backup")
                input.use { DatabaseBackupArchive.unpack(it, stage) }
                validateSQLite(stage)
                File(stage, "$DATABASE_NAME-shm").delete()
                return stage
            } catch (e: Exception) {
                stage.deleteRecursively()
                throw e
            }
        }

        private fun validateSQLite(stage: File) {
            SQLiteDatabase.openDatabase(
                File(stage, DATABASE_NAME).absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            ).use { db ->
                db.rawQuery("PRAGMA quick_check", null).use { cursor ->
                    if (!cursor.moveToFirst() || cursor.getString(0) != "ok" || cursor.moveToNext()) {
                        throw IOException("Backup database failed integrity check")
                    }
                }
                if (db.version !in 1..DATABASE_VERSION) throw IOException("Unsupported backup database version")
                db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name='podcast'", null).use { cursor ->
                    if (!cursor.moveToFirst()) throw IOException("Backup is not a Cadence database")
                }
            }
        }

        fun isRestoreFileValid(context: Context, uri: Uri): Boolean = try {
            stageArchive(context, uri, restoreRoot(context)).deleteRecursively()
            true
        } catch (_: Exception) {
            false
        }

        /** Do not replace files while Room or background playback holds an open connection. */
        @Synchronized
        fun restoreFromBackup(context: Context, uri: Uri) {
            val root = restoreRoot(context)
            val pending = File(root, PENDING)
            check(!pending.exists()) { "A restore is already pending; restart Cadence first" }
            val stage = stageArchive(context, uri, root)
            try {
                Files.move(stage.toPath(), pending.toPath(), StandardCopyOption.ATOMIC_MOVE)
            } finally {
                stage.deleteRecursively()
            }
        }

        private fun installFiles(source: File, databaseDir: File) {
            for (name in DATABASE_BACKUP_FILES) {
                val from = File(source, name)
                val target = File(databaseDir, name)
                if (name.endsWith("-shm") || !from.isFile) {
                    Files.deleteIfExists(target.toPath())
                    continue
                }
                val temporary = File.createTempFile(".restore-", ".tmp", databaseDir)
                try {
                    from.copyTo(temporary, overwrite = true)
                    Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                } finally {
                    temporary.delete()
                }
            }
        }

        private fun applyPendingRestore(context: Context) {
            val root = restoreRoot(context)
            val pending = File(root, PENDING)
            val rollback = File(root, ROLLBACK)
            val applied = File(root, APPLIED)
            if (!pending.isDirectory) {
                // A completed rename is the commit point; leftover copies are safe to clean up.
                rollback.deleteRecursively()
                applied.deleteRecursively()
                return
            }
            val databaseDir = context.getDatabasePath(DATABASE_NAME).parentFile
                ?: throw IOException("Missing database directory")
            check(databaseDir.isDirectory || databaseDir.mkdirs())
            val rollbackReady = File(rollback, READY)
            if (!rollbackReady.isFile) {
                rollback.deleteRecursively()
                check(rollback.mkdirs())
                for (name in DATABASE_BACKUP_FILES) {
                    val original = File(databaseDir, name)
                    if (original.isFile && !name.endsWith("-shm")) original.copyTo(File(rollback, name))
                }
                // Write this before touching the original database; a killed process can retry safely.
                rollbackReady.writeText("ok")
            }
            try {
                validateSQLite(pending)
                installFiles(pending, databaseDir)
                // Force Room to validate the installed schema (and migrate supported older backups)
                // before committing the restore and discarding the original database.
                val validationDb = Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                try {
                    validationDb.openHelper.writableDatabase
                } finally {
                    validationDb.close()
                }
                applied.deleteRecursively()
                Files.move(pending.toPath(), applied.toPath(), StandardCopyOption.ATOMIC_MOVE)
            } catch (e: Exception) {
                // Keep the recovery data if rollback itself fails. Never open a partially-restored DB.
                installFiles(rollback, databaseDir)
                val failed = File(root, FAILED)
                failed.deleteRecursively()
                Files.move(pending.toPath(), failed.toPath(), StandardCopyOption.ATOMIC_MOVE)
                File(root, "restore_failed").writeText("ok")
                Log.e("DatabaseManager", "Restore failed; kept previous database", e)
                failed.deleteRecursively()
            }
            rollback.deleteRecursively()
            applied.deleteRecursively()
        }

        fun consumeRestoreFailure(context: Context): Boolean = File(restoreRoot(context), "restore_failed").delete()
    }
}
