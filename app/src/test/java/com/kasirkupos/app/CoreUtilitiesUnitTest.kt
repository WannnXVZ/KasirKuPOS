package com.kasirkupos.app

import com.kasirkupos.app.core.format.DateRangeHelper
import com.kasirkupos.app.core.format.OrderNumberGenerator
import com.kasirkupos.app.core.security.PinHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CoreUtilitiesUnitTest {
    @Test
    fun pinHasher_validatesFormatAndVerifiesSaltedHash() {
        assertTrue(PinHasher.isValidPinFormat("1234"))
        assertFalse(PinHasher.isValidPinFormat("123"))
        assertFalse(PinHasher.isValidPinFormat("12345"))
        assertFalse(PinHasher.isValidPinFormat("123456"))
        assertFalse(PinHasher.isValidPinFormat("12ab"))

        val hash1 = PinHasher.hash("1234")
        val hash2 = PinHasher.hash("1234")
        assertNotEquals("1234", hash1)
        assertNotEquals(hash1, hash2)
        assertTrue(PinHasher.verify("1234", hash1))
        assertFalse(PinHasher.verify("0000", hash1))
    }

    @Test
    fun orderNumberGenerator_incrementsDailyAndResetsAcrossDates() {
        val day1 = LocalDate.of(2026, 11, 28)
        val day2 = LocalDate.of(2026, 11, 29)
        assertEquals("KSR-20261128-0001", OrderNumberGenerator.nextOrderNumber(day1, null))
        assertEquals("KSR-20261128-0002", OrderNumberGenerator.nextOrderNumber(day1, "KSR-20261128-0001"))
        assertEquals("KSR-20261128-0010", OrderNumberGenerator.nextOrderNumber(day1, "KSR-20261128-0009"))
        assertEquals("KSR-20261129-0001", OrderNumberGenerator.nextOrderNumber(day2, "KSR-20261128-0099"))
    }

    @Test
    fun dateRangeHelper_convertsFullDayBoundaries() {
        val zone = ZoneId.of("Asia/Makassar")
        val day = LocalDate.of(2026, 11, 28)
        val (start, end) = DateRangeHelper.toEpochRange(day, day, zone)
        assertTrue(end > start)
        assertEquals(86_399_999L, end - start)
    }
}
