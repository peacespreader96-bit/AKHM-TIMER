package com.akhm.study.domain

import java.time.LocalDate
import java.time.YearMonth

data class StudyStats(
    val blocks: List<StudyBlock>,
    val days: Map<LocalDate, Long>,
    val months: Map<YearMonth, Long>,
    val subjects: Map<String, Long>,
    val totalMs: Long,
    val longestBlockMs: Long,
    val longestStreakDays: Int,
    val currentStreakDays: Int,
    val studiedDaysCount: Int,
    val liveElapsedMs: Long,
    val todayLiveMs: Long,
    val todayDate: LocalDate
) {
    val averagePerStudiedDayMs: Long
        get() = if (studiedDaysCount > 0) totalMs / studiedDaysCount else 0L

    val todayCombinedMs: Long
        get() = (days[todayDate] ?: 0L) + todayLiveMs
}

object StudyStatsEngine {
    fun compute(
        archive: StudyArchive,
        nowMs: Long = System.currentTimeMillis()
    ): StudyStats {
        val visible = archive.visibleBlocks()
        val days = LinkedHashMap<LocalDate, Long>()
        val months = LinkedHashMap<YearMonth, Long>()
        val subjects = LinkedHashMap<String, Long>()
        var total = 0L
        var longest = 0L

        for (block in visible) {
            val dur = block.totalDurationMs
            total += dur
            if (dur > longest) longest = dur
            val subjectKey = block.subject.ifBlank { "No subject" }
            subjects[subjectKey] = (subjects[subjectKey] ?: 0L) + dur

            for (iv in block.intervals) {
                StudyTime.splitByIstDay(iv.startMs, iv.endMs) { day, sliceMs ->
                    days[day] = (days[day] ?: 0L) + sliceMs
                    val ym = StudyTime.monthKey(day)
                    months[ym] = (months[ym] ?: 0L) + sliceMs
                }
            }
        }

        val studiedDays = days.entries
            .asSequence()
            .filter { it.value >= StudyTime.MIN_SESSION_MS }
            .map { it.key }
            .sorted()
            .toList()

        var longestStreak = 0
        var run = 0
        var prev: LocalDate? = null
        for (day in studiedDays) {
            run = if (prev != null && day == prev.plusDays(1)) run + 1 else 1
            prev = day
            if (run > longestStreak) longestStreak = run
        }

        val today = StudyTime.dayKey(nowMs)
        val yesterday = today.minusDays(1)
        val studiedSet = studiedDays.toHashSet()
        var currentStreak = 0
        if (today in studiedSet || yesterday in studiedSet) {
            var cursor = if (today in studiedSet) today else yesterday
            while (cursor in studiedSet) {
                currentStreak++
                cursor = cursor.minusDays(1)
            }
        }

        val active = archive.active?.takeIf { it.intervals.isNotEmpty() }
        val todayStart = StudyTime.startOfDayMs(today)
        val todayEnd = StudyTime.startOfNextDayMs(today)
        var liveElapsed = 0L
        var todayLive = 0L
        if (active != null) {
            for (iv in active.intervals) {
                val end = iv.endMs ?: nowMs
                liveElapsed += (end - iv.startMs).coerceAtLeast(0L)
                val sliceStart = maxOf(iv.startMs, todayStart)
                val sliceEnd = minOf(end, todayEnd)
                if (sliceEnd > sliceStart) {
                    todayLive += (sliceEnd - sliceStart)
                }
            }
        }

        return StudyStats(
            blocks = visible,
            days = days,
            months = months,
            subjects = subjects,
            totalMs = total,
            longestBlockMs = longest,
            longestStreakDays = longestStreak,
            currentStreakDays = currentStreak,
            studiedDaysCount = studiedDays.size,
            liveElapsedMs = liveElapsed,
            todayLiveMs = todayLive,
            todayDate = today
        )
    }

    /** Strict reconciliation check required before PDF report export. */
    fun assertConsistent(stats: StudyStats) {
        val fromDays = stats.days.values.sum()
        val fromMonths = stats.months.values.sum()
        val fromSubjects = stats.subjects.values.sum()
        val fromBlocks = stats.blocks.sumOf { it.totalDurationMs }
        check(fromDays == stats.totalMs) { "Daily sum ($fromDays) does not match total (${stats.totalMs})." }
        check(fromMonths == stats.totalMs) { "Monthly sum ($fromMonths) does not match total (${stats.totalMs})." }
        check(fromSubjects == stats.totalMs) { "Subject sum ($fromSubjects) does not match total (${stats.totalMs})." }
        check(fromBlocks == stats.totalMs) { "Block sum ($fromBlocks) does not match total (${stats.totalMs})." }
    }
}
