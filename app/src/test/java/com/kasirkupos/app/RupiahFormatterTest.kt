package com.kasirkupos.app

import com.kasirkupos.app.core.format.RupiahFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class RupiahFormatterTest {
    @Test
    fun format_handlesZeroPositiveAndNegativeAmounts() {
        assertEquals("Rp 0", RupiahFormatter.format(0L))
        assertEquals("Rp 10.000", RupiahFormatter.format(10_000L))
        assertEquals("Rp 1.250.500", RupiahFormatter.format(1_250_500L))
        assertEquals("-Rp 5.000", RupiahFormatter.format(-5_000L))
    }
}
