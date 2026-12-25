package com.akhm.study.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

object StudyTime {
    const val SCHEMA_VERSION = 3
    const val BACKUP_FORMAT = "study-hour-flow-backup"
    const val BACKUP_VERSION = 3
    const val TIMEZONE_ID = "Asia/Kolkata"

    val IST_ZONE: ZoneId = ZoneId.of(TIMEZONE_ID)
    private val INDIA_LOCALE: Locale = Locale("en", "IN")

    const val DAY_MS = 86_400_000L
    const val MIN_SESSION_MS = 1_000L
    const val MAX_BLOCKS = 100_000
    const val MAX_INTERVALS = 2_000
    const val MAX_PHOTOS = 2
    const val MAX_PHOTO_BYTES = 2 * 1024 * 1024
    const val MAX_PHOTO_DATA_URL_LEN = 3 * 1024 * 1024
    const val MAX_RAW_PHOTO_BYTES = 10 * 1024 * 1024L
    const val MAX_BACKUP_BYTES = 25L * 1024L * 1024L
    const val MAX_MISSED_BLOCK_MS = 7L * DAY_MS
    const val FUTURE_SKEW_MS = 1_000L
    const val MAX_PROFILE_TEXT = 60
    const val MAX_SUBJECT_TEXT = 80
    const val PHOTO_MAX_DIMENSION = 1000
    const val PHOTO_JPEG_QUALITY = 78

    private val STRICT_LOCAL_DT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm[:ss]")
            .withResolverStyle(ResolverStyle.STRICT)

    private val DATE_FULL: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEEE, d MMMM uuuu", INDIA_LOCALE)

    private val TIME_12H: DateTimeFormatter =
        DateTimeFormatter.ofPattern("hh:mm:ss a", INDIA_LOCALE)

    private val MONTH_YEAR: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMMM uuuu", INDIA_LOCALE)

    fun dayKey(epochMs: Long): LocalDate =
        Instant.ofEpochMilli(epochMs).atZone(IST_ZONE).toLocalDate()

    fun monthKey(date: LocalDate): YearMonth = YearMonth.from(date)

    fun startOfDayMs(date: LocalDate): Long =
        date.atStartOfDay(IST_ZONE).toInstant().toEpochMilli()

    fun startOfNextDayMs(date: LocalDate): Long =
        date.plusDays(1).atStartOfDay(IST_ZONE).toInstant().toEpochMilli()

    fun formatIndiaDate(epochMs: Long): String =
        Instant.ofEpochMilli(epochMs).atZone(IST_ZONE).format(DATE_FULL)

    fun formatIndiaDate(date: LocalDate): String = date.format(DATE_FULL)

    fun formatIndiaTime(epochMs: Long): String =
        Instant.ofEpochMilli(epochMs).atZone(IST_ZONE).format(TIME_12H).lowercase(INDIA_LOCALE)

    fun formatMonthYear(yearMonth: YearMonth): String = yearMonth.format(MONTH_YEAR)

    /** Strictly parses "YYYY-MM-DDTHH:mm" or "YYYY-MM-DDTHH:mm:ss" in IST. */
    fun parseIndiaLocal(input: String): Long? = runCatching {
        LocalDateTime.parse(input.trim(), STRICT_LOCAL_DT)
            .atZone(IST_ZONE)
            .toInstant()
            .toEpochMilli()
    }.getOrNull()

    /** Splits [startMs, endMs) across IST midnight boundaries into exact day slices. */
    fun splitByIstDay(startMs: Long, endMs: Long, consumer: (LocalDate, Long) -> Unit) {
        if (endMs <= startMs) return
        var cursor = startMs
        while (cursor < endMs) {
            val day = dayKey(cursor)
            val nextMidnight = startOfNextDayMs(day)
            val sliceEnd = minOf(endMs, nextMidnight)
            consumer(day, sliceEnd - cursor)
            cursor = sliceEnd
        }
    }

    fun formatClock(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds / 60L) % 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatDuration(ms: Long, includeSeconds: Boolean = true): String {
        val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
        val sec = totalSeconds % 60L
        val min = (totalSeconds / 60L) % 60L
        val hours = totalSeconds / 3600L
        return when {
            hours > 0L -> if (includeSeconds) {
                String.format(Locale.US, "%dh %02dm %02ds", hours, min, sec)
            } else {
                String.format(Locale.US, "%dh %02dm", hours, min)
            }
            (totalSeconds / 60L) > 0L -> if (includeSeconds) {
                String.format(Locale.US, "%dm %02ds", totalSeconds / 60L, sec)
            } else {
                String.format(Locale.US, "%dm", totalSeconds / 60L)
            }
            else -> "${sec}s"
        }
    }
}
