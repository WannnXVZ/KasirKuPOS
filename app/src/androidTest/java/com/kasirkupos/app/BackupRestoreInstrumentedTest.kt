package com.kasirkupos.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kasirkupos.app.core.storage.LocalImageStorage
import com.kasirkupos.app.core.storage.ZipBackupManager
import com.kasirkupos.app.data.local.PosDatabaseProvider
import com.kasirkupos.app.data.local.entity.CategoryEntity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class BackupRestoreInstrumentedTest {
    @Test
    fun backupAndRestore_restoresDatabaseAndImagesAndRejectsZipSlip() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val provider = PosDatabaseProvider(context)
        val imageStorage = LocalImageStorage(context)
        val manager = ZipBackupManager(context, provider, imageStorage)

        val now = System.currentTimeMillis()
        val markerName = "BackupMarkerCategory"
        provider.get().categoryDao().insert(CategoryEntity(name = markerName, createdAt = now, updatedAt = now))
        val testImg = File(imageStorage.imagesDir(), "marker_img.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        val zipBytes = ByteArrayOutputStream().use { baos ->
            manager.backupToStream(baos)
            baos.toByteArray()
        }

        // Wipe local DB & image to simulate fresh device
        provider.close()
        provider.databaseFile().delete()
        testImg.delete()

        manager.restoreFromStream(ByteArrayInputStream(zipBytes))
        val restoredCategories = provider.get().categoryDao().getAll()
        assertTrue(restoredCategories.any { it.name == markerName })
        assertTrue(File(imageStorage.imagesDir(), "marker_img.jpg").exists())

        // Verify Zip Slip attack fails without corrupting restored data (AC-H2)
        val maliciousZip = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("../evil.db"))
                zos.write("bad".toByteArray())
                zos.closeEntry()
            }
            baos.toByteArray()
        }
        val failed = runCatching { manager.restoreFromStream(ByteArrayInputStream(maliciousZip)) }.isFailure
        assertTrue(failed)
        assertEquals(true, provider.get().categoryDao().getAll().any { it.name == markerName })
        provider.close()
    }
}
