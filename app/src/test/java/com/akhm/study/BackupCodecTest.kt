package com.akhm.study

import com.akhm.study.data.BackupCodec
import com.akhm.study.domain.ActiveInterval
import com.akhm.study.domain.ActiveSession
import com.akhm.study.domain.ClosedInterval
import com.akhm.study.domain.StudyArchive
import com.akhm.study.domain.StudyBlock
import com.akhm.study.domain.StudyProfile
import com.akhm.study.domain.StudyTime
import com.akhm.study.domain.StudyValidator
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class BackupCodecTest {
    private val nowMs = 1_798_245_000_000L
    private val samplePhotoA = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(byteArrayOf(1, 2, 3, 4))
    private val samplePhotoB = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(byteArrayOf(5, 6, 7, 8))
    private val samplePhotoC = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(byteArrayOf(9, 10, 11, 12))

    @Test
    fun roundTrip_v3Backup_matchesHtmlSchema() {
        val archive = StudyArchive(
            profile = StudyProfile("Afroz Khan", "Deep Work"),
            profileUpdatedAt = nowMs - 5000L,
            blocks = listOf(
                StudyBlock(
                    id = "b-active",
                    intervals = listOf(
                        ClosedInterval(nowMs - 7_200_000L, nowMs - 5_400_000L),
                        ClosedInterval(nowMs - 5_000_000L, nowMs - 3_600_000L)
                    ),
                    subject = "Algorithms",
                    createdAt = nowMs - 7_200_000L,
                    updatedAt = nowMs - 3_600_000L,
                    deletedAt = null
                ),
                StudyBlock(
                    id = "b-deleted",
                    intervals = listOf(ClosedInterval(nowMs - 9_000_000L, nowMs - 8_000_000L)),
                    subject = "Notes",
                    createdAt = nowMs - 9_000_000L,
                    updatedAt = nowMs - 7_500_000L,
                    deletedAt = nowMs - 7_500_000L
                )
            ),
            active = ActiveSession(
                id = "a-running",
                intervals = listOf(ActiveInterval(nowMs - 60_000L, null)),
                subject = "Kotlin",
                createdAt = nowMs - 60_000L,
                updatedAt = nowMs - 60_000L
            ),
            activeUpdatedAt = nowMs - 60_000L,
            photos = listOf(samplePhotoA),
            updatedAt = nowMs
        )

        val json = BackupCodec.encodeV3Backup(archive, nowMs)
        val root = JSONObject(json)
        assertEquals(StudyTime.BACKUP_FORMAT, root.getString("format"))
        assertEquals(3, root.getInt("version"))
        assertEquals("Asia/Kolkata", root.getString("timezone"))

        val decoded = BackupCodec.decodeBackup(json, nowMs = nowMs)
        assertEquals(0, decoded.invalidCount)
        assertEquals("Afroz Khan", decoded.archive.profile?.name)
        assertEquals(2, decoded.archive.blocks.size)
        assertNotNull(decoded.archive.active)
        assertTrue(decoded.archive.active!!.isRunning)
        assertEquals(listOf(samplePhotoA), decoded.archive.photos)
    }

    @Test(expected = IllegalArgumentException::class)
    fun decodeBackup_rejectsOversizedFile() {
        BackupCodec.decodeBackup("{}", byteSize = StudyTime.MAX_BACKUP_BYTES + 1L, nowMs = nowMs)
    }

    @Test
    fun decodeBackup_convertsLegacyV1WithoutWipingNewerActiveSession() {
        val legacyJson = """
            {
              "profile": { "name": "Afroz", "timer": "Study", "u": ${nowMs - 10000L} },
              "m_2026-12": {
                "blocks": [
                  { "id": "leg-1", "seg": [${nowMs - 3600000L}, ${nowMs - 1800000L}], "sub": "DSA", "u": ${nowMs - 1800000L} }
                ]
              },
              "active": null
            }
        """.trimIndent()

        val decoded = BackupCodec.decodeBackup(legacyJson, nowMs = nowMs)
        assertEquals(0, decoded.invalidCount)
        assertEquals(1, decoded.archive.blocks.size)
        assertEquals(0L, decoded.archive.activeUpdatedAt)

        val localWithActive = StudyArchive(
            active = ActiveSession(
                id = "live-1",
                intervals = listOf(ActiveInterval(nowMs - 5000L, null)),
                subject = "OS",
                createdAt = nowMs - 5000L,
                updatedAt = nowMs - 5000L
            ),
            activeUpdatedAt = nowMs - 5000L,
            updatedAt = nowMs
        )
        val merged = StudyValidator.mergeArchives(localWithActive, decoded.archive, nowMs)
        assertNotNull(merged.active)
        assertEquals("live-1", merged.active!!.id)
    }

    @Test
    fun mergeArchives_deduplicatesPhotosAndCapsAtTwo() {
        val local = StudyArchive(photos = listOf(samplePhotoA), updatedAt = nowMs)
        val incoming = StudyArchive(photos = listOf(samplePhotoA, samplePhotoB, samplePhotoC), updatedAt = nowMs)
        val merged = StudyValidator.mergeArchives(local, incoming, nowMs)
        assertEquals(listOf(samplePhotoA, samplePhotoB), merged.photos)
    }

    @Test
    fun decodeBackup_skipsInvalidPhotoAndCountsInvalid() {
        val json = """
            {
              "format": "study-hour-flow-backup",
              "version": 3,
              "data": {
                "schema": 3,
                "profile": { "name": "Afroz", "timer": "Focus" },
                "blocks": [],
                "photos": ["data:image/png;base64,AAAA"]
              }
            }
        """.trimIndent()
        val decoded = BackupCodec.decodeBackup(json, nowMs = nowMs)
        assertEquals(1, decoded.invalidCount)
        assertTrue(decoded.archive.photos.isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun decodeBackup_rejectsEmptyArchive() {
        val json = """
            {
              "format": "study-hour-flow-backup",
              "version": 3,
              "data": { "schema": 3, "blocks": [] }
            }
        """.trimIndent()
        BackupCodec.decodeBackup(json, nowMs = nowMs)
    }
}
