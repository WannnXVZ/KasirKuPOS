package com.kasirkupos.app.core.format

import java.time.LocalDate
import java.time.format.DateTimeFormatter

object OrderNumberGenerator {
    private val dateFormatter = DateTimeFormatter.BASIC_ISO_DATE

    fun prefixFor(date: LocalDate): String = "KSR-${date.format(dateFormatter)}-"

    fun nextOrderNumber(date: LocalDate, lastOrderNumberForDate: String?): String {
        val prefix = prefixFor(date)
        val lastSeq = lastOrderNumberForDate
            ?.takeIf { it.startsWith(prefix) }
            ?.removePrefix(prefix)
            ?.toIntOrNull()
            ?: 0
        val nextSeq = lastSeq + 1
        return "$prefix${"%04d".format(nextSeq)}"
    }
}
