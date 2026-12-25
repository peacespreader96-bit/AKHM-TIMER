package com.akhm.study.data

import com.akhm.study.domain.ActiveSession
import com.akhm.study.domain.SanitizedArchiveResult
import com.akhm.study.domain.StudyArchive
import com.akhm.study.domain.StudyBlock
import com.akhm.study.domain.StudyProfile
import com.akhm.study.domain.StudyTime
import com.akhm.study.domain.StudyValidator
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * Pure JSON encoder/decoder compatible with the Study // Flow v3 backup format
 * (`study-hour-flow-backup`) and legacy `studylog-v1` (`m_YYYY-MM`) archives.
 */
object BackupCodec {
    private val LEGACY_MONTH_KEY = Regex("^m_\\d{4}-\\d\\d$")

    fun encodeV3Backup(
        archive: StudyArchive,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        root.put("format", StudyTime.BACKUP_FORMAT)
        root.put("version", StudyTime.BACKUP_VERSION)
        root.put("createdAt", Instant.ofEpochMilli(nowMs).toString())
        root.put("timezone", StudyTime.TIMEZONE_ID)
        root.put("data", encodeArchiveData(archive))
        return root.toString(2)
    }

    private fun encodeArchiveData(archive: StudyArchive): JSONObject {
        val data = JSONObject()
        data.put("schema", StudyTime.SCHEMA_VERSION)
        if (archive.profile != null) {
            val p = JSONObject()
            p.put("name", archive.profile.name)
            p.put("timer", archive.profile.timerName)
            data.put("profile", p)
        } else {
            data.put("profile", JSONObject.NULL)
        }
        data.put("profileUpdatedAt", archive.profileUpdatedAt)

        val blocksArr = JSONArray()
        for (block in archive.blocks) {
            blocksArr.put(encodeBlock(block))
        }
        data.put("blocks", blocksArr)

        if (archive.active != null) {
            data.put("active", encodeActive(archive.active))
        } else {
            data.put("active", JSONObject.NULL)
        }
        data.put("activeUpdatedAt", archive.activeUpdatedAt)

        val photosArr = JSONArray()
        for (photo in archive.photos.take(StudyTime.MAX_PHOTOS)) {
            photosArr.put(photo)
        }
        data.put("photos", photosArr)
        data.put("updatedAt", archive.updatedAt)
        return data
    }

    private fun encodeBlock(block: StudyBlock): JSONObject {
        val obj = JSONObject()
        obj.put("id", block.id)
        val intervalsArr = JSONArray()
        for (iv in block.intervals) {
            val pair = JSONArray()
            pair.put(iv.startMs)
            pair.put(iv.endMs)
            intervalsArr.put(pair)
        }
        obj.put("intervals", intervalsArr)
        obj.put("subject", block.subject)
        obj.put("createdAt", block.createdAt)
        obj.put("updatedAt", block.updatedAt)
        obj.put("deletedAt", block.deletedAt ?: JSONObject.NULL)
        return obj
    }

    private fun encodeActive(active: ActiveSession): JSONObject {
        val obj = JSONObject()
        obj.put("id", active.id)
        val intervalsArr = JSONArray()
        for (iv in active.intervals) {
            val pair = JSONArray()
            pair.put(iv.startMs)
            pair.put(iv.endMs ?: JSONObject.NULL)
            intervalsArr.put(pair)
        }
        obj.put("intervals", intervalsArr)
        obj.put("subject", active.subject)
        obj.put("createdAt", active.createdAt)
        obj.put("updatedAt", active.updatedAt)
        return obj
    }

    fun decodeBackup(
        jsonText: String,
        byteSize: Long = jsonText.toByteArray(Charsets.UTF_8).size.toLong(),
        nowMs: Long = System.currentTimeMillis()
    ): SanitizedArchiveResult {
        require(byteSize <= StudyTime.MAX_BACKUP_BYTES) {
            "Backup is larger than 25 MB and was not imported."
        }
        val raw = runCatching { JSONObject(jsonText) }
            .getOrElse { throw IllegalArgumentException("Backup must contain a valid JSON object.") }

        val format = raw.optString("format", "")
        val version = raw.optInt("version", -1)

        val result = when {
            format == StudyTime.BACKUP_FORMAT && version == StudyTime.BACKUP_VERSION -> {
                val dataObj = raw.optJSONObject("data")
                    ?: throw IllegalArgumentException("Backup data section is missing.")
                sanitizeV3Object(dataObj, nowMs)
            }
            raw.optInt("schema", -1) == StudyTime.SCHEMA_VERSION -> {
                sanitizeV3Object(raw, nowMs)
            }
            isLegacyArchive(raw) -> {
                convertLegacy(raw, nowMs)
            }
            else -> throw IllegalArgumentException("This file is not a supported AKHM / Study // Flow backup.")
        }

        val archive = result.archive
        require(
            archive.profile != null ||
                archive.blocks.isNotEmpty() ||
                archive.active != null ||
                archive.photos.isNotEmpty()
        ) {
            "No valid study records were found in this backup."
        }
        return result
    }

    private fun isLegacyArchive(raw: JSONObject): Boolean {
        if (raw.has("profile") || raw.has("active")) return true
        val keys = raw.keys()
        while (keys.hasNext()) {
            if (LEGACY_MONTH_KEY.matches(keys.next())) return true
        }
        return false
    }

    private fun sanitizeV3Object(raw: JSONObject, nowMs: Long): SanitizedArchiveResult {
        var invalid = 0

        var profile: StudyProfile? = null
        var profileUpdatedAt = 0L
        val rawProfile = raw.optJSONObject("profile")
        if (rawProfile != null) {
            val name = StudyValidator.cleanText(rawProfile.optString("name", ""), StudyTime.MAX_PROFILE_TEXT)
            val timer = StudyValidator.cleanText(rawProfile.optString("timer", ""), StudyTime.MAX_PROFILE_TEXT)
            if (name.isNotEmpty() && timer.isNotEmpty()) {
                profile = StudyProfile(name = name, timerName = timer)
                val ts = raw.optLongOrNull("profileUpdatedAt")
                profileUpdatedAt = ts?.takeIf { StudyValidator.isFiniteTime(it, nowMs) } ?: nowMs
            }
        }

        val blocks = mutableListOf<StudyBlock>()
        if (raw.has("blocks") && !raw.isNull("blocks")) {
            val arr = raw.optJSONArray("blocks")
            if (arr == null) {
                invalid++
            } else {
                val limit = minOf(arr.length(), StudyTime.MAX_BLOCKS)
                if (arr.length() > StudyTime.MAX_BLOCKS) {
                    invalid += arr.length() - StudyTime.MAX_BLOCKS
                }
                for (i in 0 until limit) {
                    val item = arr.optJSONObject(i)
                    val block = item?.let { parseBlock(it, nowMs) }
                    if (block != null) blocks.add(block) else invalid++
                }
            }
        }

        var active: ActiveSession? = null
        if (raw.has("active") && !raw.isNull("active")) {
            val rawActive = raw.optJSONObject("active")
            active = rawActive?.let { parseActive(it, nowMs) }
            if (active == null) invalid++
        }
        val activeUpdatedAt = raw.optLongOrNull("activeUpdatedAt")
            ?.takeIf { StudyValidator.isFiniteTime(it, nowMs) }
            ?: (active?.updatedAt ?: 0L)

        val photos = mutableListOf<String>()
        if (raw.has("photos") && !raw.isNull("photos")) {
            val arr = raw.optJSONArray("photos")
            if (arr != null) {
                val limit = minOf(arr.length(), StudyTime.MAX_PHOTOS)
                for (i in 0 until limit) {
                    val p = arr.optString(i, "")
                    if (StudyValidator.isValidJpegDataUrl(p)) {
                        photos.add(p)
                    } else {
                        invalid++
                    }
                }
            }
        }

        val updatedAt = raw.optLongOrNull("updatedAt")
            ?.takeIf { StudyValidator.isFiniteTime(it, nowMs) }
            ?: nowMs

        return SanitizedArchiveResult(
            archive = StudyArchive(
                schema = StudyTime.SCHEMA_VERSION,
                profile = profile,
                profileUpdatedAt = profileUpdatedAt,
                blocks = blocks,
                active = active,
                activeUpdatedAt = activeUpdatedAt,
                photos = photos.distinct().take(StudyTime.MAX_PHOTOS),
                updatedAt = updatedAt
            ),
            invalidCount = invalid
        )
    }

    private fun parseBlock(obj: JSONObject, nowMs: Long): StudyBlock? {
        val id = obj.optString("id", "")
        val ivArr = obj.optJSONArray("intervals") ?: return null
        val pairs = ArrayList<Pair<Long, Long>>(ivArr.length())
        for (i in 0 until ivArr.length()) {
            val pair = ivArr.optJSONArray(i) ?: return null
            if (pair.length() != 2 || pair.isNull(0) || pair.isNull(1)) return null
            val start = pair.optLongOrNull(0) ?: return null
            val end = pair.optLongOrNull(1) ?: return null
            pairs.add(start to end)
        }
        val deletedAt = if (obj.isNull("deletedAt") || !obj.has("deletedAt")) {
            null
        } else {
            obj.optLongOrNull("deletedAt") ?: return null
        }
        return StudyValidator.sanitizeBlock(
            id = id,
            rawIntervals = pairs,
            subject = obj.optString("subject", ""),
            createdAt = obj.optLongOrNull("createdAt"),
            updatedAt = obj.optLongOrNull("updatedAt"),
            deletedAt = deletedAt,
            nowMs = nowMs
        )
    }

    private fun parseActive(obj: JSONObject, nowMs: Long): ActiveSession? {
        val id = obj.optString("id", "")
        val ivArr = obj.optJSONArray("intervals") ?: return null
        val pairs = ArrayList<Pair<Long, Long?>>(ivArr.length())
        for (i in 0 until ivArr.length()) {
            val pair = ivArr.optJSONArray(i) ?: return null
            if (pair.length() != 2 || pair.isNull(0)) return null
            val start = pair.optLongOrNull(0) ?: return null
            val end = if (pair.isNull(1)) null else (pair.optLongOrNull(1) ?: return null)
            pairs.add(start to end)
        }
        return StudyValidator.sanitizeActive(
            id = id,
            rawIntervals = pairs,
            subject = obj.optString("subject", ""),
            createdAt = obj.optLongOrNull("createdAt"),
            updatedAt = obj.optLongOrNull("updatedAt"),
            nowMs = nowMs
        )
    }

    private fun convertLegacy(raw: JSONObject, nowMs: Long): SanitizedArchiveResult {
        var invalid = 0
        var profile: StudyProfile? = null
        var profileUpdatedAt = 0L

        val rawProfile = raw.optJSONObject("profile")
        if (rawProfile != null) {
            val name = StudyValidator.cleanText(rawProfile.optString("name", ""), StudyTime.MAX_PROFILE_TEXT)
            val timer = StudyValidator.cleanText(rawProfile.optString("timer", ""), StudyTime.MAX_PROFILE_TEXT)
            if (name.isNotEmpty() && timer.isNotEmpty()) {
                profile = StudyProfile(name = name, timerName = timer)
                profileUpdatedAt = rawProfile.optLongOrNull("u")
                    ?.takeIf { StudyValidator.isFiniteTime(it, nowMs) }
                    ?: nowMs
            }
        }

        val blocks = mutableListOf<StudyBlock>()
        val keys = raw.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (!LEGACY_MONTH_KEY.matches(key)) continue
            val monthObj = raw.optJSONObject(key) ?: continue
            val arr = monthObj.optJSONArray("blocks") ?: continue
            for (i in 0 until arr.length()) {
                val b = arr.optJSONObject(i)
                if (b == null) {
                    invalid++
                    continue
                }
                val id = b.optString("id", "")
                val seg = b.optJSONArray("seg")
                if (!StudyValidator.isSafeId(id) || seg == null) {
                    invalid++
                    continue
                }
                val pairs = mutableListOf<Pair<Long, Long>>()
                var j = 0
                while (j + 1 < seg.length()) {
                    val s = seg.optLongOrNull(j)
                    val e = seg.optLongOrNull(j + 1)
                    if (s != null && e != null && StudyValidator.isFiniteTime(s, nowMs) &&
                        StudyValidator.isFiniteTime(e, nowMs) && e > s
                    ) {
                        pairs.add(s to e)
                    }
                    j += 2
                }
                pairs.sortBy { it.first }
                if (pairs.isEmpty()) {
                    invalid++
                    continue
                }
                val isDel = b.optBoolean("del", false)
                val updatedTs = b.optLongOrNull("u") ?: pairs.last().second
                val deletedAt = if (isDel) {
                    b.optLongOrNull("deletedAt") ?: updatedTs
                } else {
                    null
                }
                val sanitized = StudyValidator.sanitizeBlock(
                    id = id,
                    rawIntervals = pairs,
                    subject = b.optString("sub", ""),
                    createdAt = pairs.first().first,
                    updatedAt = updatedTs,
                    deletedAt = deletedAt,
                    nowMs = nowMs
                )
                if (sanitized != null) blocks.add(sanitized) else invalid++
            }
        }

        var active: ActiveSession? = null
        var activeUpdatedAt = 0L
        val rawActive = raw.optJSONObject("active")
        if (rawActive != null) {
            val seg = rawActive.optJSONArray("seg")
            if (seg != null && seg.length() > 0) {
                val pairs = mutableListOf<Pair<Long, Long?>>()
                var j = 0
                while (j < seg.length()) {
                    val s = seg.optLongOrNull(j)
                    val e = if (j + 1 >= seg.length() || seg.isNull(j + 1)) null else seg.optLongOrNull(j + 1)
                    if (s != null && StudyValidator.isFiniteTime(s, nowMs) &&
                        (e == null || (StudyValidator.isFiniteTime(e, nowMs) && e > s))
                    ) {
                        pairs.add(s to e)
                    }
                    j += 2
                }
                val firstStart = pairs.firstOrNull()?.first ?: nowMs
                val activeU = rawActive.optLongOrNull("u") ?: nowMs
                active = StudyValidator.sanitizeActive(
                    id = "legacy-$firstStart",
                    rawIntervals = pairs,
                    subject = rawActive.optString("sub", ""),
                    createdAt = firstStart,
                    updatedAt = activeU,
                    nowMs = nowMs
                )
                activeUpdatedAt = active?.updatedAt ?: 0L
            }
        }

        return SanitizedArchiveResult(
            archive = StudyArchive(
                schema = StudyTime.SCHEMA_VERSION,
                profile = profile,
                profileUpdatedAt = profileUpdatedAt,
                blocks = blocks,
                active = active,
                activeUpdatedAt = activeUpdatedAt,
                photos = emptyList(),
                updatedAt = nowMs
            ),
            invalidCount = invalid
        )
    }

    private fun JSONObject.optLongOrNull(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        val v = opt(key)
        return when (v) {
            is Number -> v.toLong()
            is String -> v.toLongOrNull()
            else -> null
        }
    }

    private fun JSONArray.optLongOrNull(index: Int): Long? {
        if (index !in 0 until length() || isNull(index)) return null
        val v = opt(index)
        return when (v) {
            is Number -> v.toLong()
            is String -> v.toLongOrNull()
            else -> null
        }
    }
}
