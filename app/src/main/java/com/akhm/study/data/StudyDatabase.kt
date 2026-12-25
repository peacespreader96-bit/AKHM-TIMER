package com.akhm.study.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.akhm.study.domain.ActiveInterval
import com.akhm.study.domain.ActiveSession
import com.akhm.study.domain.AppThemeMode
import com.akhm.study.domain.ClosedInterval
import com.akhm.study.domain.StudyArchive
import com.akhm.study.domain.StudyBlock
import com.akhm.study.domain.StudyProfile
import com.akhm.study.domain.StudyTime

/**
 * Normalized offline SQLite vault with WAL mode, foreign keys, and atomic transactions.
 */
class StudyDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
        db.setForeignKeyConstraintsEnabled(true)
        db.rawQuery("PRAGMA synchronous=NORMAL", null).use { }
        db.rawQuery("PRAGMA busy_timeout=5000", null).use { }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE profile (
                id          INTEGER PRIMARY KEY CHECK (id = 1),
                name        TEXT    NOT NULL CHECK (length(name) BETWEEN 1 AND 60),
                timer_name  TEXT    NOT NULL CHECK (length(timer_name) BETWEEN 1 AND 60),
                updated_at  INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE study_blocks (
                id          TEXT    PRIMARY KEY CHECK (length(id) BETWEEN 1 AND 140),
                subject     TEXT    NOT NULL DEFAULT '' CHECK (length(subject) <= 80),
                created_at  INTEGER NOT NULL,
                updated_at  INTEGER NOT NULL,
                deleted_at  INTEGER NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_study_blocks_deleted ON study_blocks(deleted_at)")
        db.execSQL("CREATE INDEX idx_study_blocks_created ON study_blocks(created_at)")
        db.execSQL(
            """
            CREATE TABLE block_intervals (
                block_id    TEXT    NOT NULL,
                idx         INTEGER NOT NULL CHECK (idx >= 0 AND idx < 2000),
                start_ms    INTEGER NOT NULL,
                end_ms      INTEGER NOT NULL CHECK (end_ms > start_ms),
                PRIMARY KEY (block_id, idx),
                FOREIGN KEY (block_id) REFERENCES study_blocks(id) ON DELETE CASCADE
            ) WITHOUT ROWID
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE active_session (
                slot        INTEGER PRIMARY KEY CHECK (slot = 1),
                id          TEXT    NOT NULL CHECK (length(id) BETWEEN 1 AND 140),
                subject     TEXT    NOT NULL DEFAULT '' CHECK (length(subject) <= 80),
                created_at  INTEGER NOT NULL,
                updated_at  INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE active_intervals (
                slot        INTEGER NOT NULL DEFAULT 1 CHECK (slot = 1),
                idx         INTEGER NOT NULL CHECK (idx >= 0 AND idx < 2000),
                start_ms    INTEGER NOT NULL,
                end_ms      INTEGER NULL CHECK (end_ms IS NULL OR end_ms > start_ms),
                PRIMARY KEY (slot, idx),
                FOREIGN KEY (slot) REFERENCES active_session(slot) ON DELETE CASCADE
            ) WITHOUT ROWID
            """.trimIndent()
        )
        db.execSQL(
            "CREATE UNIQUE INDEX idx_active_single_open ON active_intervals(slot) WHERE end_ms IS NULL"
        )
        db.execSQL(
            """
            CREATE TABLE photos (
                slot        INTEGER PRIMARY KEY CHECK (slot IN (0, 1)),
                filename    TEXT    NOT NULL UNIQUE,
                size_bytes  INTEGER NOT NULL CHECK (size_bytes > 0 AND size_bytes <= 2097152),
                width       INTEGER NOT NULL CHECK (width > 0 AND width <= 1000),
                height      INTEGER NOT NULL CHECK (height > 0 AND height <= 1000),
                created_at  INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE app_prefs (
                key         TEXT    PRIMARY KEY,
                value       TEXT    NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Schema v1 initial release
    }

    fun readArchive(photoFilenamesOut: MutableList<String>? = null): StudyArchive {
        val db = readableDatabase
        var profile: StudyProfile? = null
        var profileUpdatedAt = 0L

        db.rawQuery("SELECT name, timer_name, updated_at FROM profile WHERE id = 1", null).use { c ->
            if (c.moveToFirst()) {
                profile = StudyProfile(c.getString(0), c.getString(1))
                profileUpdatedAt = c.getLong(2)
            }
        }

        val intervalMap = LinkedHashMap<String, MutableList<ClosedInterval>>()
        db.rawQuery(
            "SELECT block_id, start_ms, end_ms FROM block_intervals ORDER BY block_id, idx ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val blockId = c.getString(0)
                intervalMap.getOrPut(blockId) { mutableListOf() }
                    .add(ClosedInterval(c.getLong(1), c.getLong(2)))
            }
        }

        val blocks = mutableListOf<StudyBlock>()
        db.rawQuery(
            "SELECT id, subject, created_at, updated_at, deleted_at FROM study_blocks ORDER BY created_at ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val ivs = intervalMap[id] ?: continue
                if (ivs.isEmpty()) continue
                blocks.add(
                    StudyBlock(
                        id = id,
                        intervals = ivs,
                        subject = c.getString(1),
                        createdAt = c.getLong(2),
                        updatedAt = c.getLong(3),
                        deletedAt = if (c.isNull(4)) null else c.getLong(4)
                    )
                )
            }
        }

        var active: ActiveSession? = null
        db.rawQuery(
            "SELECT id, subject, created_at, updated_at FROM active_session WHERE slot = 1",
            null
        ).use { c ->
            if (c.moveToFirst()) {
                val activeIntervals = mutableListOf<ActiveInterval>()
                db.rawQuery(
                    "SELECT start_ms, end_ms FROM active_intervals WHERE slot = 1 ORDER BY idx ASC",
                    null
                ).use { ic ->
                    while (ic.moveToNext()) {
                        activeIntervals.add(
                            ActiveInterval(
                                startMs = ic.getLong(0),
                                endMs = if (ic.isNull(1)) null else ic.getLong(1)
                            )
                        )
                    }
                }
                if (activeIntervals.isNotEmpty()) {
                    active = ActiveSession(
                        id = c.getString(0),
                        intervals = activeIntervals,
                        subject = c.getString(1),
                        createdAt = c.getLong(2),
                        updatedAt = c.getLong(3)
                    )
                }
            }
        }

        if (photoFilenamesOut != null) {
            photoFilenamesOut.clear()
            db.rawQuery("SELECT filename FROM photos ORDER BY slot ASC", null).use { c ->
                while (c.moveToNext()) {
                    photoFilenamesOut.add(c.getString(0))
                }
            }
        }

        val activeUpdatedAt = readPref(PREF_ACTIVE_UPDATED_AT)?.toLongOrNull()
            ?: (active?.updatedAt ?: 0L)
        val updatedAt = readPref(PREF_ARCHIVE_UPDATED_AT)?.toLongOrNull()
            ?: System.currentTimeMillis()

        return StudyArchive(
            schema = StudyTime.SCHEMA_VERSION,
            profile = profile,
            profileUpdatedAt = profileUpdatedAt,
            blocks = blocks,
            active = active,
            activeUpdatedAt = activeUpdatedAt,
            photos = emptyList(),
            updatedAt = updatedAt
        )
    }

    fun writeArchiveAtomic(archive: StudyArchive, nowMs: Long) {
        val db = writableDatabase
        db.beginTransactionNonExclusive()
        try {
            db.delete("profile", null, null)
            archive.profile?.let { p ->
                val cv = ContentValues().apply {
                    put("id", 1)
                    put("name", p.name)
                    put("timer_name", p.timerName)
                    put("updated_at", archive.profileUpdatedAt)
                }
                db.insertOrThrow("profile", null, cv)
            }

            db.delete("study_blocks", null, null)
            for (block in archive.blocks) {
                val bcv = ContentValues().apply {
                    put("id", block.id)
                    put("subject", block.subject)
                    put("created_at", block.createdAt)
                    put("updated_at", block.updatedAt)
                    if (block.deletedAt != null) put("deleted_at", block.deletedAt) else putNull("deleted_at")
                }
                db.insertOrThrow("study_blocks", null, bcv)
                block.intervals.forEachIndexed { idx, iv ->
                    val icv = ContentValues().apply {
                        put("block_id", block.id)
                        put("idx", idx)
                        put("start_ms", iv.startMs)
                        put("end_ms", iv.endMs)
                    }
                    db.insertOrThrow("block_intervals", null, icv)
                }
            }

            db.delete("active_session", null, null)
            archive.active?.let { a ->
                val acv = ContentValues().apply {
                    put("slot", 1)
                    put("id", a.id)
                    put("subject", a.subject)
                    put("created_at", a.createdAt)
                    put("updated_at", a.updatedAt)
                }
                db.insertOrThrow("active_session", null, acv)
                a.intervals.forEachIndexed { idx, iv ->
                    val icv = ContentValues().apply {
                        put("slot", 1)
                        put("idx", idx)
                        put("start_ms", iv.startMs)
                        if (iv.endMs != null) put("end_ms", iv.endMs) else putNull("end_ms")
                    }
                    db.insertOrThrow("active_intervals", null, icv)
                }
            }

            writePrefInTx(db, PREF_ACTIVE_UPDATED_AT, archive.activeUpdatedAt.toString())
            writePrefInTx(db, PREF_ARCHIVE_UPDATED_AT, nowMs.toString())
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun replacePhotoRecords(records: List<PhotoRecord>) {
        val db = writableDatabase
        db.beginTransactionNonExclusive()
        try {
            db.delete("photos", null, null)
            records.take(StudyTime.MAX_PHOTOS).forEachIndexed { slot, rec ->
                val cv = ContentValues().apply {
                    put("slot", slot)
                    put("filename", rec.filename)
                    put("size_bytes", rec.sizeBytes)
                    put("width", rec.width)
                    put("height", rec.height)
                    put("created_at", rec.createdAt)
                }
                db.insertOrThrow("photos", null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun readPhotoRecords(): List<PhotoRecord> {
        val out = mutableListOf<PhotoRecord>()
        readableDatabase.rawQuery(
            "SELECT slot, filename, size_bytes, width, height, created_at FROM photos ORDER BY slot ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    PhotoRecord(
                        slot = c.getInt(0),
                        filename = c.getString(1),
                        sizeBytes = c.getInt(2),
                        width = c.getInt(3),
                        height = c.getInt(4),
                        createdAt = c.getLong(5)
                    )
                )
            }
        }
        return out
    }

    fun eraseEverything() {
        val db = writableDatabase
        db.beginTransactionNonExclusive()
        try {
            db.delete("active_session", null, null)
            db.delete("study_blocks", null, null)
            db.delete("profile", null, null)
            db.delete("photos", null, null)
            db.delete("app_prefs", "key != ?", arrayOf(PREF_THEME))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        runCatching {
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { }
            db.execSQL("VACUUM")
        }
    }

    fun readTheme(): AppThemeMode = AppThemeMode.fromWire(readPref(PREF_THEME))

    fun writeTheme(mode: AppThemeMode) {
        val db = writableDatabase
        db.beginTransactionNonExclusive()
        try {
            writePrefInTx(db, PREF_THEME, mode.wireValue)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun isWalActive(): Boolean = runCatching {
        readableDatabase.rawQuery("PRAGMA journal_mode", null).use { c ->
            c.moveToFirst() && c.getString(0).equals("wal", ignoreCase = true)
        }
    }.getOrDefault(false)

    private fun readPref(key: String): String? =
        readableDatabase.rawQuery("SELECT value FROM app_prefs WHERE key = ?", arrayOf(key)).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    private fun writePrefInTx(db: SQLiteDatabase, key: String, value: String) {
        val cv = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        db.insertWithOnConflict("app_prefs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    companion object {
        private const val DB_NAME = "akhm_study_vault.db"
        private const val DB_VERSION = 1
        private const val PREF_THEME = "theme"
        private const val PREF_ACTIVE_UPDATED_AT = "active_updated_at"
        private const val PREF_ARCHIVE_UPDATED_AT = "archive_updated_at"
    }
}

data class PhotoRecord(
    val slot: Int,
    val filename: String,
    val sizeBytes: Int,
    val width: Int,
    val height: Int,
    val createdAt: Long
)
