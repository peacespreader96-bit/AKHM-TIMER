package com.akhm.study.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import com.akhm.study.domain.StudyTime
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Private internal photo vault (`filesDir/photos/`) storing up to 2 EXIF-corrected,
 * compressed JPEG images (max 1000px edge, quality 78, <= 2 MB each).
 */
class PhotoVault(private val context: Context) {
    private val dir: File = File(context.filesDir, "photos").apply { mkdirs() }
    private val allowedMimes = setOf("image/jpeg", "image/png", "image/webp")

    fun resolveFile(filename: String): File = File(dir, filename)

    fun loadBitmap(filename: String): Bitmap? {
        val file = resolveFile(filename)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun exportAsDataUrl(filename: String): String? {
        val file = resolveFile(filename)
        if (!file.exists() || file.length() > StudyTime.MAX_PHOTO_BYTES) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        return "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun importFromUri(contentResolver: ContentResolver, uri: Uri, slot: Int): PhotoRecord {
        val mime = contentResolver.getType(uri)
        require(mime == null || mime in allowedMimes) {
            "Use a JPG, PNG, or WebP image."
        }
        val rawBytes = contentResolver.openInputStream(uri)?.use { input ->
            readBounded(input, StudyTime.MAX_RAW_PHOTO_BYTES)
        } ?: throw IllegalArgumentException("Could not open selected image.")

        val orientation = runCatching {
            rawBytes.inputStream().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Image could not be decoded." }

        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, StudyTime.PHOTO_MAX_DIMENSION)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: throw IllegalArgumentException("Image could not be decoded.")

        val oriented = applyOrientation(decoded, orientation)
        if (oriented !== decoded) decoded.recycle()

        val scaled = scaleToMaxEdge(oriented, StudyTime.PHOTO_MAX_DIMENSION)
        if (scaled !== oriented) oriented.recycle()

        val jpegBytes = ByteArrayOutputStream().use { baos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, StudyTime.PHOTO_JPEG_QUALITY, baos)
            baos.toByteArray()
        }
        val finalW = scaled.width
        val finalH = scaled.height
        scaled.recycle()

        require(jpegBytes.size <= StudyTime.MAX_PHOTO_BYTES) {
            "Compressed image is still larger than 2 MB."
        }

        val filename = "photo_${slot}_${UUID.randomUUID()}.jpg"
        writeAtomic(filename, jpegBytes)
        return PhotoRecord(
            slot = slot,
            filename = filename,
            sizeBytes = jpegBytes.size,
            width = finalW,
            height = finalH,
            createdAt = System.currentTimeMillis()
        )
    }

    fun importFromDataUrl(dataUrl: String, slot: Int): PhotoRecord? {
        val prefix = "data:image/jpeg;base64,"
        if (!dataUrl.startsWith(prefix)) return null
        val bytes = runCatching { Base64.decode(dataUrl.substring(prefix.length), Base64.DEFAULT) }
            .getOrNull() ?: return null
        if (bytes.isEmpty() || bytes.size > StudyTime.MAX_PHOTO_BYTES) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val filename = "photo_${slot}_${UUID.randomUUID()}.jpg"
        writeAtomic(filename, bytes)
        return PhotoRecord(
            slot = slot,
            filename = filename,
            sizeBytes = bytes.size,
            width = bounds.outWidth.coerceAtMost(StudyTime.PHOTO_MAX_DIMENSION),
            height = bounds.outHeight.coerceAtMost(StudyTime.PHOTO_MAX_DIMENSION),
            createdAt = System.currentTimeMillis()
        )
    }

    fun deleteAll() {
        dir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    fun sweepOrphans(validFilenames: Set<String>) {
        dir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".tmp") || file.name !in validFilenames) {
                runCatching { file.delete() }
            }
        }
    }

    private fun writeAtomic(filename: String, bytes: ByteArray) {
        val tmp = File(dir, "$filename.tmp")
        val target = File(dir, filename)
        FileOutputStream(tmp).use { fos ->
            fos.write(bytes)
            fos.fd.sync()
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    private fun readBounded(input: java.io.InputStream, maxBytes: Long): ByteArray {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read == -1) break
            total += read
            require(total <= maxBytes) { "Image must be smaller than 10 MB." }
            baos.write(buf, 0, read)
        }
        return baos.toByteArray()
    }

    private fun computeInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        var longest = maxOf(width, height)
        while (longest / 2 >= maxEdge) {
            sample *= 2
            longest /= 2
        }
        return sample
    }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleToMaxEdge(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxEdge) return bitmap
        val scale = maxEdge.toFloat() / longest.toFloat()
        val newW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
