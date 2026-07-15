package com.leo.subtrackbh.core.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object DateUtils {
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    private val displayFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US)
    private val readableDayMonthFormatter = DateTimeFormatter.ofPattern("d MMMM", Locale.US)
    private val readableDayMonthYearFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.US)

    fun todayStartMillis(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.now(zoneId).atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun nowMillis(): Long = System.currentTimeMillis()

    fun addDays(millis: Long, days: Int, zoneId: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(millis)
            .atZone(zoneId)
            .toLocalDate()
            .plusDays(days.toLong())
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()

    fun addMonths(millis: Long, months: Int, zoneId: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(millis)
            .atZone(zoneId)
            .toLocalDate()
            .plusMonths(months.toLong())
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()

    fun inclusiveMonthEndDate(startDateMillis: Long, months: Int = 1, zoneId: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(startDateMillis)
            .atZone(zoneId)
            .toLocalDate()
            .plusMonths(months.toLong())
            .minusDays(1)
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()

    fun formatDate(millis: Long?): String {
        if (millis == null) return "Not set"
        return Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .format(displayFormatter)
    }

    fun formatIsoDate(millis: Long?): String {
        if (millis == null) return ""
        return Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .format(dateFormatter)
    }

    fun parseIsoDate(dateString: String): Long? {
        return try {
            LocalDate.parse(dateString, dateFormatter)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } catch (e: Exception) {
            null
        }
    }

    fun billingPeriodLabel(startMillis: Long, endMillis: Long): String =
        formatReadableRange(startMillis, endMillis)

    fun formatReadableDate(millis: Long?): String {
        if (millis == null) return "Not set"
        val date = Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        return date.format(readableDayMonthFormatter)
    }

    fun formatReadableDateWithYear(millis: Long?): String {
        if (millis == null) return "Not set"
        val date = Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        return date.format(readableDayMonthYearFormatter)
    }

    fun formatReadableRange(startMillis: Long, endMillis: Long): String {
        val start = Instant.ofEpochMilli(startMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        val end = Instant.ofEpochMilli(endMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        val startText = start.format(readableDayMonthFormatter)
        val endFormatter = if (start.year == end.year) readableDayMonthFormatter else readableDayMonthYearFormatter
        return "$startText - ${end.format(endFormatter)}"
    }

    fun daysUntil(millis: Long, nowMillis: Long = nowMillis()): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        val target = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        return ChronoUnit.DAYS.between(now, target)
    }

    fun daysBetweenInclusive(
        startMillis: Long,
        endMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        val start = Instant.ofEpochMilli(startMillis).atZone(zoneId).toLocalDate()
        val end = Instant.ofEpochMilli(endMillis).atZone(zoneId).toLocalDate()
        val days = ChronoUnit.DAYS.between(start, end).toInt() + 1
        return days.coerceAtLeast(0)
    }

    fun startOfDayMillis(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(millis)
            .atZone(zoneId)
            .toLocalDate()
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()
}
