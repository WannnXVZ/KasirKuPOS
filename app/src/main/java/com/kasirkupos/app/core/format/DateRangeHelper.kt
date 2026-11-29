package com.kasirkupos.app.core.format

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ReportPeriodPreset {
    TODAY,
    LAST_7_DAYS,
    THIS_MONTH,
    CUSTOM,
}

object DateRangeHelper {
    private val localeId = Locale("in", "ID")
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", localeId)
    private val dateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", localeId)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", localeId)
    private val backupTimestampFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm", Locale.US)

    fun toEpochRange(
        startDate: LocalDate,
        endDate: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Pair<Long, Long> {
        require(!startDate.isAfter(endDate)) { "Tanggal awal tidak boleh melebihi tanggal akhir." }
        val startMillis = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMillis = endDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
        return startMillis to endMillis
    }

    fun presetDates(
        preset: ReportPeriodPreset,
        today: LocalDate = LocalDate.now(),
    ): Pair<LocalDate, LocalDate> = when (preset) {
        ReportPeriodPreset.TODAY -> today to today
        ReportPeriodPreset.LAST_7_DAYS -> today.minusDays(6) to today
        ReportPeriodPreset.THIS_MONTH -> today.withDayOfMonth(1) to today
        ReportPeriodPreset.CUSTOM -> today to today
    }

    fun formatDateTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(dateTimeFormatter)
    }

    fun formatDate(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(dateFormatter)
    }

    fun formatDate(date: LocalDate): String = date.format(dateFormatter)

    fun formatTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(timeFormatter)
    }

    fun backupFileName(epochMillis: Long = System.currentTimeMillis(), zoneId: ZoneId = ZoneId.systemDefault()): String {
        val stamp = Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(backupTimestampFormatter)
        return "kasirkupos_backup_$stamp.zip"
    }
}
