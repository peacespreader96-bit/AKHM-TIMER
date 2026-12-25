package com.akhm.study

import com.akhm.study.domain.ActiveInterval
import com.akhm.study.domain.ActiveSession
import com.akhm.study.domain.ClosedInterval
import com.akhm.study.domain.StudyArchive
import com.akhm.study.domain.StudyBlock
import com.akhm.study.domain.StudyStatsEngine
import com.akhm.study.domain.StudyTime
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class StatsReconciliationTest {

    @Test
    fun splitByIstDay_midnightCrossingBlockSplitsAccurately() {
        val start = StudyTime.parseIndiaLocal("2026-12-25T23:30:00")!!
        val end = StudyTime.parseIndiaLocal("2026-12-26T01:15:00")!!
        val block = StudyBlock("b1", listOf(ClosedInterval(start, end)), "Math", start, end, null)
        val stats = StudyStatsEngine.compute(StudyArchive(blocks = listOf(block)), nowMs = end)

        assertEquals(1_800_000L, stats.days[LocalDate.of(2026, 12, 25)])
        assertEquals(4_500_000L, stats.days[LocalDate.of(2026, 12, 26)])
        assertEquals(6_300_000L, stats.totalMs)
        StudyStatsEngine.assertConsistent(stats)
    }

    @Test
    fun splitByIstDay_monthAndYearBoundary() {
        val start = StudyTime.parseIndiaLocal("2026-12-31T23:00:00")!!
        val end = StudyTime.parseIndiaLocal("2027-01-01T02:00:00")!!
        val block = StudyBlock("b-ny", listOf(ClosedInterval(start, end)), "Physics", start, end, null)
        val stats = StudyStatsEngine.compute(StudyArchive(blocks = listOf(block)), nowMs = end)

        assertEquals(3_600_000L, stats.months[YearMonth.of(2026, 12)])
        assertEquals(7_200_000L, stats.months[YearMonth.of(2027, 1)])
        StudyStatsEngine.assertConsistent(stats)
    }

    @Test
    fun streak_requiresAtLeastOneSecondAndCountsYesterday() {
        val d1Start = StudyTime.parseIndiaLocal("2026-12-24T10:00:00")!!
        val d2Start = StudyTime.parseIndiaLocal("2026-12-25T10:00:00")!!
        val todayNow = StudyTime.parseIndiaLocal("2026-12-26T09:00:00")!!

        val blocks = listOf(
            StudyBlock("d1", listOf(ClosedInterval(d1Start, d1Start + 1000L)), "A", d1Start, d1Start + 1000L, null),
            StudyBlock("d2", listOf(ClosedInterval(d2Start, d2Start + 1000L)), "A", d2Start, d2Start + 1000L, null),
            StudyBlock("subsec", listOf(ClosedInterval(todayNow - 999L, todayNow)), "A", todayNow - 999L, todayNow, null)
        )
        val stats = StudyStatsEngine.compute(StudyArchive(blocks = blocks), nowMs = todayNow)

        assertEquals(2, stats.studiedDaysCount)
        assertEquals(2, stats.currentStreakDays)
        assertEquals(2, stats.longestStreakDays)
        StudyStatsEngine.assertConsistent(stats)
    }

    @Test
    fun todayLive_clampsMidnightCrossingActiveSessionAndClockRollback() {
        val start = StudyTime.parseIndiaLocal("2026-12-25T23:00:00")!!
        val now = StudyTime.parseIndiaLocal("2026-12-26T00:45:00")!!
        val active = ActiveSession("a1", listOf(ActiveInterval(start, null)), "OS", start, start)
        val stats = StudyStatsEngine.compute(StudyArchive(active = active), nowMs = now)

        assertEquals(6_300_000L, stats.liveElapsedMs)
        assertEquals(2_700_000L, stats.todayLiveMs)

        // Clock rollback guard
        val rolledBack = StudyStatsEngine.compute(StudyArchive(active = active), nowMs = start - 5000L)
        assertEquals(0L, rolledBack.liveElapsedMs)
        assertEquals(0L, rolledBack.todayLiveMs)
    }

    @Test
    fun reconciliationInvariant_excludesDeletedBlocks() {
        val s1 = StudyTime.parseIndiaLocal("2026-12-25T08:00:00")!!
        val e1 = StudyTime.parseIndiaLocal("2026-12-25T09:30:00")!!
        val s2 = StudyTime.parseIndiaLocal("2026-12-25T14:00:00")!!
        val e2 = StudyTime.parseIndiaLocal("2026-12-25T15:00:00")!!
        val blocks = listOf(
            StudyBlock("live", listOf(ClosedInterval(s1, e1)), "Math", s1, e1, null),
            StudyBlock("del", listOf(ClosedInterval(s2, e2)), "Math", s2, e2, deletedAt = e2)
        )
        val stats = StudyStatsEngine.compute(StudyArchive(blocks = blocks), nowMs = e2)
        assertEquals(1, stats.blocks.size)
        assertEquals(5_400_000L, stats.totalMs)
        StudyStatsEngine.assertConsistent(stats)
    }
}
