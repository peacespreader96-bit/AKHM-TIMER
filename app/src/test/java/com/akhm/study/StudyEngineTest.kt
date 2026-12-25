package com.akhm.study

import com.akhm.study.domain.ActiveInterval
import com.akhm.study.domain.ActiveSession
import com.akhm.study.domain.ClosedInterval
import com.akhm.study.domain.StudyArchive
import com.akhm.study.domain.StudyBlock
import com.akhm.study.domain.StudyTime
import com.akhm.study.domain.StudyValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyEngineTest {
    private val baseNow = 1_798_245_000_000L // Dec 26, 2026

    @Test
    fun validateClosedIntervals_rejectsEmptyAndOverLimit() {
        assertNull(StudyValidator.validateClosedIntervals(emptyList(), baseNow))
        val tooMany = (0 until 2001).map { i -> (1_000_000L + i * 10L) to (1_000_000L + i * 10L + 5L) }
        assertNull(StudyValidator.validateClosedIntervals(tooMany, baseNow))
        val exactMax = (0 until 2000).map { i -> (1_000_000L + i * 10L) to (1_000_000L + i * 10L + 5L) }
        assertEquals(2000, StudyValidator.validateClosedIntervals(exactMax, baseNow)?.size)
    }

    @Test
    fun validateClosedIntervals_rejectsOverlapAndZeroDuration_acceptsTouching() {
        assertNull(StudyValidator.validateClosedIntervals(listOf(1000L to 2000L, 1999L to 3000L), baseNow))
        assertNull(StudyValidator.validateClosedIntervals(listOf(1000L to 1000L), baseNow))
        val touching = StudyValidator.validateClosedIntervals(listOf(1000L to 2000L, 2000L to 3000L), baseNow)
        assertNotNull(touching)
        assertEquals(2, touching!!.size)
    }

    @Test
    fun validateActiveIntervals_enforcesSingleTrailingOpen() {
        val valid = StudyValidator.validateActiveIntervals(listOf(1000L to 2000L, 3000L to null), baseNow)
        assertNotNull(valid)
        assertNull(StudyValidator.validateActiveIntervals(listOf(1000L to null, 2000L to 3000L), baseNow))
        assertNull(StudyValidator.validateActiveIntervals(listOf(1000L to null, 2000L to null), baseNow))
    }

    @Test
    fun addMissedBlock_rejectsFutureOverSevenDaysAndOverlap() {
        val existingBlock = StudyBlock(
            id = "b1",
            intervals = listOf(ClosedInterval(baseNow - 7_200_000L, baseNow - 3_600_000L)),
            subject = "Physics",
            createdAt = baseNow - 7_200_000L,
            updatedAt = baseNow - 3_600_000L,
            deletedAt = null
        )
        val archive = StudyArchive(blocks = listOf(existingBlock), updatedAt = baseNow)

        assertNotNull(StudyValidator.validateMissedBlock(baseNow - 10_000L, baseNow + 2_000L, archive, baseNow))
        assertNotNull(
            StudyValidator.validateMissedBlock(
                baseNow - StudyTime.MAX_MISSED_BLOCK_MS - 1_000L,
                baseNow - 500L,
                archive,
                baseNow
            )
        )
        assertNotNull(StudyValidator.validateMissedBlock(baseNow - 5_000_000L, baseNow - 4_000_000L, archive, baseNow))
        assertNull(StudyValidator.validateMissedBlock(baseNow - 3_000_000L, baseNow - 1_000_000L, archive, baseNow))
    }

    @Test
    fun addMissedBlock_handlesClockRollbackWithOpenActiveSession() {
        val futureStart = baseNow + 10_000L
        val active = ActiveSession(
            id = "a1",
            intervals = listOf(ActiveInterval(futureStart, null)),
            subject = "Math",
            createdAt = futureStart,
            updatedAt = futureStart
        )
        val archive = StudyArchive(active = active, updatedAt = baseNow)
        // Even if nowMs < futureStart, effectiveEnd = max(start, now) prevents overlap blind spot
        assertNull(StudyValidator.validateMissedBlock(baseNow - 60_000L, baseNow - 10_000L, archive, baseNow))
    }

    @Test
    fun parseIndiaLocal_strictCalendarRejectsFeb31AndConvertsIstMidnight() {
        assertNull(StudyTime.parseIndiaLocal("2026-02-31T10:00"))
        val istMidnight = StudyTime.parseIndiaLocal("2026-12-26T00:00:00")
        assertNotNull(istMidnight)
        assertEquals("2026-12-26", StudyTime.dayKey(istMidnight!!).toString())
    }

    @Test
    fun mergeBlocks_tombstoneWinsEqualUpdatedAtCommutatively() {
        val live = StudyBlock(
            id = "same",
            intervals = listOf(ClosedInterval(1000L, 5000L)),
            subject = "History",
            createdAt = 1000L,
            updatedAt = 9000L,
            deletedAt = null
        )
        val deleted = live.copy(deletedAt = 9000L)

        val order1 = StudyValidator.mergeBlocks(listOf(live), listOf(deleted))
        val order2 = StudyValidator.mergeBlocks(listOf(deleted), listOf(live))
        assertEquals(9000L, order1.single().deletedAt)
        assertEquals(9000L, order2.single().deletedAt)
    }

    @Test
    fun sanitizeBlock_bumpsUpdatedAtToDeletedAt() {
        val block = StudyValidator.sanitizeBlock(
            id = "blk-1",
            rawIntervals = listOf(1000L to 2000L),
            subject = "  Chemistry  ",
            createdAt = 1000L,
            updatedAt = 2000L,
            deletedAt = 5000L,
            nowMs = baseNow
        )
        assertNotNull(block)
        assertEquals(5000L, block!!.updatedAt)
        assertEquals("Chemistry", block.subject)
    }

    @Test
    fun safeId_enforcesRegexAndLengthBounds() {
        assertFalse(StudyValidator.isSafeId(""))
        assertFalse(StudyValidator.isSafeId("a".repeat(141)))
        assertFalse(StudyValidator.isSafeId("invalid id with space"))
        assertTrue(StudyValidator.isSafeId("abc_123.:@/-"))
    }
}
