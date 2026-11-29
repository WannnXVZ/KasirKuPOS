package com.kasirkupos.app

import com.kasirkupos.app.core.storage.BackupZipValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackupValidatorUnitTest {
    @Test
    fun parseAndValidateManifest_acceptsCompatibleAndRejectsFutureDbVersion() {
        val validJson = """{"app_version":"1.0","db_version":1,"created_at":1795860000000}"""
        val parsed = BackupZipValidator.parseAndValidateManifest(validJson, maxSupportedDbVersion = 1)
        assertEquals("1.0", parsed.appVersion)
        assertEquals(1, parsed.dbVersion)

        val futureJson = """{"app_version":"2.0","db_version":99,"created_at":1795860000000}"""
        assertThrows(IllegalArgumentException::class.java) {
            BackupZipValidator.parseAndValidateManifest(futureJson, maxSupportedDbVersion = 1)
        }
    }

    @Test
    fun resolveSafeEntryFile_blocksZipSlipPathTraversal() {
        val staging = File(System.getProperty("java.io.tmpdir"), "kasirkupos_zip_test").apply { mkdirs() }
        try {
            val safe = BackupZipValidator.resolveSafeEntryFile(staging, "images/coffee.jpg")
            assertTrue(safe.canonicalPath.startsWith(staging.canonicalPath))
            assertTrue(BackupZipValidator.isAllowedEntry("images/coffee.jpg"))
            assertTrue(BackupZipValidator.isAllowedEntry("pos.db"))
            assertTrue(BackupZipValidator.isAllowedEntry("manifest.json"))

            assertThrows(SecurityException::class.java) {
                BackupZipValidator.resolveSafeEntryFile(staging, "../evil.db")
            }
            assertFalse(BackupZipValidator.isAllowedEntry("../evil.db"))
            assertFalse(BackupZipValidator.isAllowedEntry("images/nested/evil.jpg"))
        } finally {
            staging.deleteRecursively()
        }
    }
}
