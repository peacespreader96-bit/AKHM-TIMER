package com.akhm.study.domain

data class StudyProfile(
    val name: String,
    val timerName: String
)

data class ClosedInterval(
    val startMs: Long,
    val endMs: Long
) {
    val durationMs: Long get() = endMs - startMs
}

data class ActiveInterval(
    val startMs: Long,
    val endMs: Long?
) {
    fun durationAt(nowMs: Long): Long = ((endMs ?: nowMs) - startMs).coerceAtLeast(0L)
}

data class StudyBlock(
    val id: String,
    val intervals: List<ClosedInterval>,
    val subject: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
) {
    val totalDurationMs: Long
        get() = intervals.sumOf { it.durationMs }

    val startMs: Long
        get() = intervals.first().startMs

    val endMs: Long
        get() = intervals.last().endMs

    val pauseCount: Int
        get() = (intervals.size - 1).coerceAtLeast(0)

    val pausedDurationMs: Long
        get() = (endMs - startMs - totalDurationMs).coerceAtLeast(0L)
}

data class ActiveSession(
    val id: String,
    val intervals: List<ActiveInterval>,
    val subject: String,
    val createdAt: Long,
    val updatedAt: Long
) {
    val isRunning: Boolean
        get() = intervals.isNotEmpty() && intervals.last().endMs == null

    fun elapsedAt(nowMs: Long): Long = intervals.sumOf { it.durationAt(nowMs) }
}

data class StudyArchive(
    val schema: Int = StudyTime.SCHEMA_VERSION,
    val profile: StudyProfile? = null,
    val profileUpdatedAt: Long = 0L,
    val blocks: List<StudyBlock> = emptyList(),
    val active: ActiveSession? = null,
    val activeUpdatedAt: Long = 0L,
    val photos: List<String> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun visibleBlocks(): List<StudyBlock> =
        blocks.filter { it.deletedAt == null }.sortedBy { it.startMs }

    fun deletedBlocks(): List<StudyBlock> =
        blocks.filter { it.deletedAt != null }.sortedByDescending { it.deletedAt ?: 0L }
}

data class SanitizedArchiveResult(
    val archive: StudyArchive,
    val invalidCount: Int
)

enum class AppThemeMode(val wireValue: String) {
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromWire(value: String?): AppThemeMode =
            if (value == LIGHT.wireValue) LIGHT else DARK
    }
}
