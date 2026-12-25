package com.akhm.study.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.akhm.study.domain.ActiveInterval
import com.akhm.study.domain.ActiveSession
import com.akhm.study.domain.AppThemeMode
import com.akhm.study.domain.ClosedInterval
import com.akhm.study.domain.StudyArchive
import com.akhm.study.domain.StudyProfile
import com.akhm.study.domain.StudyTime
import com.akhm.study.domain.StudyValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

data class VaultState(
    val archive: StudyArchive = StudyArchive(),
    val photoRecords: List<PhotoRecord> = emptyList(),
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val walActive: Boolean = true,
    val recoveredAtBoot: Boolean = false,
    val initialized: Boolean = false,
    val storageError: String? = null
)

data class RestoreSummary(
    val addedBlocks: Int,
    val skippedInvalid: Int
)

/**
 * Serializes all SQLite and photo-vault mutations on a single IO lane so concurrent
 * timer actions, restores, and erases never race.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StudyRepository(
    context: Context,
    private val database: StudyDatabase,
    val photoVault: PhotoVault
) {
    private val appContext = context.applicationContext
    private val ioLane = Dispatchers.IO.limitedParallelism(1)

    private val _state = MutableStateFlow(VaultState())
    val state: StateFlow<VaultState> = _state.asStateFlow()

    suspend fun initialize() = withContext(ioLane) {
        try {
            val photoRecords = database.readPhotoRecords()
            photoVault.sweepOrphans(photoRecords.map { it.filename }.toSet())
            val archive = database.readArchive()
            val theme = database.readTheme()
            val wal = database.isWalActive()
            val recovered = archive.active?.isRunning == true
            _state.value = VaultState(
                archive = archive,
                photoRecords = photoRecords,
                themeMode = theme,
                walActive = wal,
                recoveredAtBoot = recovered,
                initialized = true,
                storageError = null
            )
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                initialized = true,
                storageError = e.message ?: "Could not open local SQLite vault."
            )
        }
    }

    suspend fun saveProfile(name: String, timerName: String): Result<Unit> = withContext(ioLane) {
        val cleanName = StudyValidator.cleanText(name, StudyTime.MAX_PROFILE_TEXT)
        val cleanTimer = StudyValidator.cleanText(timerName, StudyTime.MAX_PROFILE_TEXT)
        if (cleanName.isEmpty() || cleanTimer.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter both your name and a timer name."))
        }
        mutateArchive { current, now ->
            current.copy(
                profile = StudyProfile(cleanName, cleanTimer),
                profileUpdatedAt = now,
                updatedAt = now
            )
        }
    }

    suspend fun toggleSession(subjectInput: String): Result<String> = withContext(ioLane) {
        val cleanSubject = StudyValidator.cleanText(subjectInput, StudyTime.MAX_SUBJECT_TEXT)
        var feedback = ""
        val result = mutateArchive(clearRecovered = true) { current, now ->
            val active = current.active
            when {
                active == null || active.intervals.isEmpty() -> {
                    feedback = "Study session started. Stay focused."
                    val started = ActiveSession(
                        id = UUID.randomUUID().toString(),
                        intervals = listOf(ActiveInterval(now, null)),
                        subject = cleanSubject,
                        createdAt = now,
                        updatedAt = now
                    )
                    current.copy(active = started, activeUpdatedAt = now, updatedAt = now)
                }
                active.isRunning -> {
                    feedback = "Session paused. Your time is saved."
                    val updatedIntervals = active.intervals.toMutableList()
                    val last = updatedIntervals.last()
                    updatedIntervals[updatedIntervals.lastIndex] =
                        ActiveInterval(last.startMs, maxOf(last.startMs + 1L, now))
                    val paused = active.copy(
                        intervals = updatedIntervals,
                        subject = cleanSubject.ifEmpty { active.subject },
                        updatedAt = now
                    )
                    current.copy(active = paused, activeUpdatedAt = now, updatedAt = now)
                }
                else -> {
                    if (active.intervals.size >= StudyTime.MAX_INTERVALS) {
                        throw IllegalStateException("Maximum pause segments reached. Please finish and save this session.")
                    }
                    feedback = "Session resumed."
                    val resumed = active.copy(
                        intervals = active.intervals + ActiveInterval(now, null),
                        subject = cleanSubject.ifEmpty { active.subject },
                        updatedAt = now
                    )
                    current.copy(active = resumed, activeUpdatedAt = now, updatedAt = now)
                }
            }
        }
        result.map { feedback }
    }

    suspend fun finishSession(subjectInput: String): Result<String> = withContext(ioLane) {
        val cleanSubject = StudyValidator.cleanText(subjectInput, StudyTime.MAX_SUBJECT_TEXT)
        var feedback = ""
        val result = mutateArchive(clearRecovered = true) { current, now ->
            val active = current.active ?: return@mutateArchive current
            val closed = active.intervals.mapNotNull { iv ->
                val end = if (iv.endMs == null) maxOf(iv.startMs + 1L, now) else iv.endMs
                if (end > iv.startMs) ClosedInterval(iv.startMs, end) else null
            }
            val totalMs = closed.sumOf { it.durationMs }
            val nextBlocks = if (totalMs >= StudyTime.MIN_SESSION_MS && closed.isNotEmpty()) {
                val block = StudyValidator.sanitizeBlock(
                    id = active.id,
                    rawIntervals = closed.map { it.startMs to it.endMs },
                    subject = cleanSubject.ifEmpty { active.subject },
                    createdAt = active.createdAt,
                    updatedAt = now,
                    deletedAt = null,
                    nowMs = now
                )
                feedback = "Saved ${StudyTime.formatDuration(totalMs)} to your study history."
                if (block != null) StudyValidator.mergeBlocks(current.blocks, listOf(block)) else current.blocks
            } else {
                feedback = "Session was under one second and was not added to history."
                current.blocks
            }
            current.copy(
                blocks = nextBlocks,
                active = null,
                activeUpdatedAt = now,
                updatedAt = now
            )
        }
        result.map { feedback }
    }

    suspend fun updateActiveSubject(subjectInput: String): Result<Unit> = withContext(ioLane) {
        val clean = StudyValidator.cleanText(subjectInput, StudyTime.MAX_SUBJECT_TEXT)
        mutateArchive { current, now ->
            val active = current.active ?: return@mutateArchive current
            if (active.subject == clean) return@mutateArchive current
            current.copy(
                active = active.copy(subject = clean, updatedAt = now),
                activeUpdatedAt = now,
                updatedAt = now
            )
        }
    }

    suspend fun addMissedBlock(startMs: Long, endMs: Long, subjectInput: String): Result<Unit> = withContext(ioLane) {
        val now = System.currentTimeMillis()
        val current = _state.value.archive
        val validationError = StudyValidator.validateMissedBlock(startMs, endMs, current, now)
        if (validationError != null) {
            return@withContext Result.failure(IllegalArgumentException(validationError))
        }
        val cleanSubject = StudyValidator.cleanText(subjectInput, StudyTime.MAX_SUBJECT_TEXT)
        val block = StudyValidator.sanitizeBlock(
            id = UUID.randomUUID().toString(),
            rawIntervals = listOf(startMs to endMs),
            subject = cleanSubject,
            createdAt = startMs,
            updatedAt = now,
            deletedAt = null,
            nowMs = now
        ) ?: return@withContext Result.failure(IllegalArgumentException("Could not validate study block."))

        mutateArchive { arch, ts ->
            arch.copy(
                blocks = StudyValidator.mergeBlocks(arch.blocks, listOf(block)),
                updatedAt = ts
            )
        }
    }

    suspend fun softDeleteBlock(blockId: String): Result<Unit> = withContext(ioLane) {
        mutateArchive { current, now ->
            val updated = current.blocks.map { b ->
                if (b.id == blockId) b.copy(deletedAt = now, updatedAt = now) else b
            }
            current.copy(blocks = updated, updatedAt = now)
        }
    }

    suspend fun restoreBlock(blockId: String): Result<Unit> = withContext(ioLane) {
        mutateArchive { current, now ->
            val updated = current.blocks.map { b ->
                if (b.id == blockId) b.copy(deletedAt = null, updatedAt = now) else b
            }
            current.copy(blocks = updated, updatedAt = now)
        }
    }

    suspend fun addPhotos(contentResolver: ContentResolver, uris: List<Uri>): Result<Int> = withContext(ioLane) {
        runCatching {
            val existing = _state.value.photoRecords.toMutableList()
            val remaining = (StudyTime.MAX_PHOTOS - existing.size).coerceAtLeast(0)
            var added = 0
            for (uri in uris.take(remaining)) {
                val rec = photoVault.importFromUri(contentResolver, uri, existing.size)
                existing.add(rec)
                added++
            }
            database.replacePhotoRecords(existing)
            photoVault.sweepOrphans(existing.map { it.filename }.toSet())
            _state.value = _state.value.copy(photoRecords = existing)
            added
        }
    }

    suspend fun removePhotos(): Result<Unit> = withContext(ioLane) {
        runCatching {
            database.replacePhotoRecords(emptyList())
            photoVault.deleteAll()
            _state.value = _state.value.copy(photoRecords = emptyList())
        }
    }

    suspend fun toggleTheme() = withContext(ioLane) {
        val next = if (_state.value.themeMode == AppThemeMode.DARK) AppThemeMode.LIGHT else AppThemeMode.DARK
        database.writeTheme(next)
        _state.value = _state.value.copy(themeMode = next)
    }

    suspend fun exportBackupToUri(contentResolver: ContentResolver, uri: Uri): Result<Unit> = withContext(ioLane) {
        runCatching {
            val now = System.currentTimeMillis()
            val photoDataUrls = _state.value.photoRecords.mapNotNull { photoVault.exportAsDataUrl(it.filename) }
            val archiveWithPhotos = _state.value.archive.copy(photos = photoDataUrls)
            val json = BackupCodec.encodeV3Backup(archiveWithPhotos, now)
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Could not open destination file.")
        }
    }

    suspend fun restoreBackupFromUri(contentResolver: ContentResolver, uri: Uri): Result<RestoreSummary> =
        withContext(ioLane) {
            runCatching {
                val reportedSize = contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
                }
                if (reportedSize != null && reportedSize > StudyTime.MAX_BACKUP_BYTES) {
                    throw IllegalArgumentException("Backup is larger than 25 MB and was not imported.")
                }

                val bytes = contentResolver.openInputStream(uri)?.use { input ->
                    val baos = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        total += read
                        if (total > StudyTime.MAX_BACKUP_BYTES) {
                            throw IllegalArgumentException("Backup is larger than 25 MB and was not imported.")
                        }
                        baos.write(buf, 0, read)
                    }
                    baos.toByteArray()
                } ?: throw IllegalArgumentException("Could not read selected backup file.")

                val now = System.currentTimeMillis()
                val decoded = BackupCodec.decodeBackup(bytes.toString(Charsets.UTF_8), bytes.size.toLong(), now)
                val beforeCount = _state.value.archive.blocks.size
                val merged = StudyValidator.mergeArchives(_state.value.archive, decoded.archive, now)
                database.writeArchiveAtomic(merged.copy(photos = emptyList()), now)

                val existingPhotos = _state.value.photoRecords.toMutableList()
                val existingDataUrls = existingPhotos.mapNotNull { photoVault.exportAsDataUrl(it.filename) }.toMutableSet()
                for (dataUrl in decoded.archive.photos) {
                    if (existingPhotos.size >= StudyTime.MAX_PHOTOS) break
                    if (dataUrl in existingDataUrls) continue
                    val imported = photoVault.importFromDataUrl(dataUrl, existingPhotos.size)
                    if (imported != null) {
                        existingPhotos.add(imported)
                        existingDataUrls.add(dataUrl)
                    }
                }
                database.replacePhotoRecords(existingPhotos)
                photoVault.sweepOrphans(existingPhotos.map { it.filename }.toSet())

                _state.value = _state.value.copy(
                    archive = merged.copy(photos = emptyList()),
                    photoRecords = existingPhotos,
                    storageError = null
                )
                RestoreSummary(
                    addedBlocks = (merged.blocks.size - beforeCount).coerceAtLeast(0),
                    skippedInvalid = decoded.invalidCount
                )
            }
        }

    suspend fun exportPdfToUri(contentResolver: ContentResolver, uri: Uri): Result<Unit> = withContext(ioLane) {
        runCatching {
            val archive = _state.value.archive
            contentResolver.openOutputStream(uri)?.use { out ->
                PdfReportExporter.exportToStream(archive, out)
            } ?: throw IllegalStateException("Could not open destination PDF file.")
        }
    }

    suspend fun eraseArchive(): Result<Unit> = withContext(ioLane) {
        runCatching {
            database.eraseEverything()
            photoVault.deleteAll()
            _state.value = _state.value.copy(
                archive = StudyArchive(),
                photoRecords = emptyList(),
                recoveredAtBoot = false,
                storageError = null
            )
        }
    }

    private fun mutateArchive(
        clearRecovered: Boolean = false,
        transform: (StudyArchive, Long) -> StudyArchive
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val next = transform(_state.value.archive, now)
        database.writeArchiveAtomic(next, now)
        _state.value = _state.value.copy(
            archive = next,
            recoveredAtBoot = if (clearRecovered) false else _state.value.recoveredAtBoot,
            storageError = null
        )
    }.onFailure { err ->
        _state.value = _state.value.copy(storageError = err.message ?: "Local SQLite write failed.")
    }
}
