package com.kasirkupos.app.core.storage

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.kasirkupos.app.BuildConfig
import com.kasirkupos.app.data.local.PosDatabase
import com.kasirkupos.app.data.local.PosDatabaseProvider
import com.kasirkupos.app.domain.model.BackupManifest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

object BackupZipValidator {
    private val SQLITE_MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    val json = Json { ignoreUnknownKeys = true }

    fun resolveSafeEntryFile(targetDir: File, entryName: String): File {
        val canonicalDir = targetDir.canonicalPath
        val outFile = File(targetDir, entryName)
        val canonicalOut = outFile.canonicalPath
        val prefix = if (canonicalDir.endsWith(File.separator)) canonicalDir else canonicalDir + File.separator
        if (!canonicalOut.startsWith(prefix)) {
            throw SecurityException("Entri ZIP tidak aman (Zip Slip terdeteksi): $entryName")
        }
        return outFile
    }

    fun isAllowedEntry(entryName: String): Boolean {
        val normalized = entryName.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.contains("..")) return false
        return normalized == "manifest.json" ||
            normalized == PosDatabase.DB_NAME ||
            normalized == "images/" ||
            (normalized.startsWith("images/") && !normalized.endsWith("/") && normalized.count { it == '/' } == 1)
    }

    fun parseAndValidateManifest(rawJson: String, maxSupportedDbVersion: Int = PosDatabase.CURRENT_VERSION): BackupManifest {
        val manifest = json.decodeFromString<BackupManifest>(rawJson)
        require(manifest.dbVersion in 1..maxSupportedDbVersion) {
            "Versi database backup (${manifest.dbVersion}) tidak kompatibel dengan aplikasi (maksimal $maxSupportedDbVersion)."
        }
        return manifest
    }

    fun hasValidSqliteHeader(file: File): Boolean {
        if (!file.exists() || file.length() < SQLITE_MAGIC.size) return false
        val header = ByteArray(SQLITE_MAGIC.size)
        FileInputStream(file).use { input ->
            val read = input.read(header)
            if (read != SQLITE_MAGIC.size) return false
        }
        return header.contentEquals(SQLITE_MAGIC)
    }
}

@Singleton
class ZipBackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val databaseProvider: PosDatabaseProvider,
    private val imageStorage: LocalImageStorage,
) {
    suspend fun backupToUri(uri: Uri): Result<BackupManifest> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(uri)
                ?: error("Tidak dapat membuka lokasi tujuan backup.")
            out.use { stream ->
                backupToStream(stream)
            }
        }
    }

    suspend fun backupToStream(outputStream: OutputStream): BackupManifest = withContext(Dispatchers.IO) {
        // Flush WAL into pos.db so latest transactions are guaranteed inside backup
        databaseProvider.checkpointFull()
        val dbFile = databaseProvider.databaseFile()
        require(dbFile.exists()) { "File database tidak ditemukan." }

        val manifest = BackupManifest(
            appVersion = BuildConfig.VERSION_NAME,
            dbVersion = PosDatabase.CURRENT_VERSION,
            createdAt = System.currentTimeMillis(),
        )

        ZipOutputStream(outputStream).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(BackupZipValidator.json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry(PosDatabase.DB_NAME))
            FileInputStream(dbFile).use { it.copyTo(zip) }
            zip.closeEntry()

            val imagesDir = imageStorage.imagesDir()
            imagesDir.listFiles()?.filter { it.isFile }?.forEach { imageFile ->
                zip.putNextEntry(ZipEntry("${LocalImageStorage.IMAGES_DIR_NAME}/${imageFile.name}"))
                FileInputStream(imageFile).use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        manifest
    }

    suspend fun restoreFromUri(uri: Uri): Result<BackupManifest> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri)
                ?: error("File backup tidak dapat dibuka.")
            input.use { stream ->
                restoreFromStream(stream)
            }
        }
    }

    suspend fun restoreFromStream(inputStream: InputStream): BackupManifest = withContext(Dispatchers.IO) {
        val stagingDir = File(context.cacheDir, "restore_staging").apply {
            deleteRecursively()
            mkdirs()
        }
        val rollbackDir = File(context.cacheDir, "restore_rollback").apply {
            deleteRecursively()
        }

        try {
            extractSafely(inputStream, stagingDir)

            val manifestFile = File(stagingDir, "manifest.json")
            val stagedDbFile = File(stagingDir, PosDatabase.DB_NAME)
            require(manifestFile.exists()) { "File manifest.json tidak ditemukan di dalam backup ZIP." }
            require(stagedDbFile.exists()) { "File database pos.db tidak ditemukan di dalam backup ZIP." }

            require(manifestFile.length() <= MAX_MANIFEST_BYTES) {
                "Ukuran manifest.json melebihi batas aman."
            }
            val manifest = BackupZipValidator.parseAndValidateManifest(manifestFile.readText(Charsets.UTF_8))
            require(BackupZipValidator.hasValidSqliteHeader(stagedDbFile)) {
                "File database di dalam backup rusak atau bukan format SQLite yang valid."
            }
            verifySqliteQuickCheck(stagedDbFile)

            val targetDb = databaseProvider.databaseFile()
            val targetImagesDir = imageStorage.imagesDir()
            val stagedImagesDir = File(stagingDir, LocalImageStorage.IMAGES_DIR_NAME)

            databaseProvider.close()
            rollbackDir.mkdirs()

            // Backup current files so any I/O failure rolls back cleanly without data loss
            if (targetDb.exists()) {
                targetDb.copyTo(File(rollbackDir, PosDatabase.DB_NAME), overwrite = true)
            }
            if (targetImagesDir.exists()) {
                targetImagesDir.copyRecursively(File(rollbackDir, LocalImageStorage.IMAGES_DIR_NAME), overwrite = true)
            }

            try {
                File("${targetDb.absolutePath}-wal").delete()
                File("${targetDb.absolutePath}-shm").delete()
                targetDb.parentFile?.mkdirs()
                stagedDbFile.copyTo(targetDb, overwrite = true)

                targetImagesDir.deleteRecursively()
                targetImagesDir.mkdirs()
                if (stagedImagesDir.exists()) {
                    stagedImagesDir.listFiles()?.filter { it.isFile }?.forEach { img ->
                        img.copyTo(File(targetImagesDir, img.name), overwrite = true)
                    }
                }
                databaseProvider.reopen()
            } catch (swapError: Exception) {
                val backupDb = File(rollbackDir, PosDatabase.DB_NAME)
                if (backupDb.exists()) {
                    backupDb.copyTo(targetDb, overwrite = true)
                }
                val backupImages = File(rollbackDir, LocalImageStorage.IMAGES_DIR_NAME)
                targetImagesDir.deleteRecursively()
                targetImagesDir.mkdirs()
                if (backupImages.exists()) {
                    backupImages.copyRecursively(targetImagesDir, overwrite = true)
                }
                databaseProvider.reopen()
                throw swapError
            }

            manifest
        } finally {
            stagingDir.deleteRecursively()
            rollbackDir.deleteRecursively()
        }
    }

    private fun verifySqliteQuickCheck(dbFile: File) {
        SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("PRAGMA quick_check", null).use { cursor ->
                val result = if (cursor.moveToFirst()) cursor.getString(0) else null
                require(result.equals("ok", ignoreCase = true)) {
                    "Database di dalam backup gagal pemeriksaan integritas."
                }
            }
        }
    }

    private fun extractSafely(inputStream: InputStream, stagingDir: File) {
        var entryCount = 0
        var totalBytes = 0L
        val buffer = ByteArray(8192)
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entryCount += 1
                require(entryCount <= MAX_ENTRY_COUNT) {
                    "Jumlah berkas di dalam backup melebihi batas aman."
                }
                val name = entry.name
                val targetFile = BackupZipValidator.resolveSafeEntryFile(stagingDir, name)
                if (!BackupZipValidator.isAllowedEntry(name)) {
                    throw SecurityException("Entri backup tidak diizinkan: $name")
                }
                if (entry.isDirectory) {
                    targetFile.mkdirs()
                } else {
                    val maxEntryBytes = when {
                        name == "manifest.json" -> MAX_MANIFEST_BYTES
                        name == PosDatabase.DB_NAME -> MAX_DB_BYTES
                        else -> MAX_IMAGE_BYTES
                    }
                    targetFile.parentFile?.mkdirs()
                    var entryBytes = 0L
                    FileOutputStream(targetFile).use { out ->
                        while (true) {
                            val read = zip.read(buffer)
                            if (read <= 0) break
                            entryBytes += read
                            totalBytes += read
                            require(entryBytes <= maxEntryBytes) {
                                "Ukuran berkas $name melebihi batas aman."
                            }
                            require(totalBytes <= MAX_TOTAL_EXTRACTED_BYTES) {
                                "Total ukuran ekstraksi backup melebihi batas aman."
                            }
                            out.write(buffer, 0, read)
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        require(entryCount > 0) { "Berkas ZIP kosong atau rusak." }
    }

    companion object {
        private const val MAX_ENTRY_COUNT = 2_000
        private const val MAX_MANIFEST_BYTES = 64L * 1024L
        private const val MAX_DB_BYTES = 50L * 1024L * 1024L
        private const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L
        private const val MAX_TOTAL_EXTRACTED_BYTES = 200L * 1024L * 1024L
    }
}
