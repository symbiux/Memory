package com.symbiux.memory.data.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

// Detected privacy-sensitive EXIF categories inside a photo.
data class MetadataSummary(
    val hasGps: Boolean = false,
    val hasCamera: Boolean = false,
    val hasDate: Boolean = false,
    val hasSoftware: Boolean = false,
    val foundTagCount: Int = 0
) {
    val hasAnyMetadata: Boolean get() = foundTagCount > 0 || hasGps || hasCamera || hasDate || hasSoftware
}

// Result of stripping EXIF/location/camera/date metadata from one photo.
sealed interface MetadataScrubResult {
    data class CleanCopySaved(val displayName: String, val uri: Uri) : MetadataScrubResult
    data object OverwrittenInPlace : MetadataScrubResult
    data object UnsupportedFormat : MetadataScrubResult
    data object Failed : MetadataScrubResult
}

// Offline metadata privacy service inspired by top offline galleries.
// Supports both clean-copy export (original untouched) and lossless in-place EXIF wiping (after write permission).
// Never logs file names, paths, EXIF tags, or GPS coordinates.
object MediaMetadataScrubber {

    private val GPS_TAGS = listOf(
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_GPS_PROCESSING_METHOD,
        ExifInterface.TAG_GPS_AREA_INFORMATION,
        ExifInterface.TAG_GPS_SPEED,
        ExifInterface.TAG_GPS_SPEED_REF,
        ExifInterface.TAG_GPS_IMG_DIRECTION,
        ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
        ExifInterface.TAG_GPS_DEST_LATITUDE,
        ExifInterface.TAG_GPS_DEST_LONGITUDE
    )

    private val CAMERA_TAGS = listOf(
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        "LensMake",
        "LensModel",
        "LensSpecification",
        ExifInterface.TAG_FOCAL_LENGTH,
        ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
        ExifInterface.TAG_F_NUMBER,
        ExifInterface.TAG_EXPOSURE_TIME,
        ExifInterface.TAG_ISO_SPEED_RATINGS,
        ExifInterface.TAG_FLASH,
        ExifInterface.TAG_WHITE_BALANCE,
        ExifInterface.TAG_METERING_MODE,
        ExifInterface.TAG_EXPOSURE_PROGRAM,
        "BodySerialNumber",
        "LensSerialNumber",
        "CameraOwnerName"
    )

    private val DATE_TAGS = listOf(
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_OFFSET_TIME,
        ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
        ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
        ExifInterface.TAG_SUBSEC_TIME,
        ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
        ExifInterface.TAG_SUBSEC_TIME_DIGITIZED
    )

    private val SOFTWARE_TAGS = listOf(
        ExifInterface.TAG_SOFTWARE,
        ExifInterface.TAG_ARTIST,
        ExifInterface.TAG_COPYRIGHT,
        ExifInterface.TAG_USER_COMMENT,
        ExifInterface.TAG_IMAGE_DESCRIPTION,
        "UniqueCameraModel",
        ExifInterface.TAG_IMAGE_UNIQUE_ID
    )

    val ALL_SCRUB_TAGS: List<String> = GPS_TAGS + CAMERA_TAGS + DATE_TAGS + SOFTWARE_TAGS

    fun canScrubInPlace(item: MediaItem): Boolean {
        val mime = item.mimeType.lowercase(Locale.US)
        val name = item.displayName.lowercase(Locale.US)
        return !item.isVideo && (
            mime == "image/jpeg" || mime == "image/jpg" ||
                name.endsWith(".jpg") || name.endsWith(".jpeg")
            )
    }

    fun canScrubAsCopy(item: MediaItem): Boolean {
        val mime = item.mimeType.lowercase(Locale.US)
        val name = item.displayName.lowercase(Locale.US)
        return !item.isVideo && !mime.startsWith("video/") &&
            mime != "image/gif" && !name.endsWith(".gif")
    }

    suspend fun inspect(context: Context, item: MediaItem): MetadataSummary = withContext(Dispatchers.IO) {
        if (item.isVideo) return@withContext MetadataSummary()
        runCatching {
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                val exif = ExifInterface(stream)
                var count = 0
                val hasGps = GPS_TAGS.any { !exif.getAttribute(it).isNullOrBlank() }.also {
                    count += GPS_TAGS.count { tag -> !exif.getAttribute(tag).isNullOrBlank() }
                }
                val hasCamera = CAMERA_TAGS.any { !exif.getAttribute(it).isNullOrBlank() }.also {
                    count += CAMERA_TAGS.count { tag -> !exif.getAttribute(tag).isNullOrBlank() }
                }
                val hasDate = DATE_TAGS.any { !exif.getAttribute(it).isNullOrBlank() }.also {
                    count += DATE_TAGS.count { tag -> !exif.getAttribute(tag).isNullOrBlank() }
                }
                val hasSoftware = SOFTWARE_TAGS.any { !exif.getAttribute(it).isNullOrBlank() }.also {
                    count += SOFTWARE_TAGS.count { tag -> !exif.getAttribute(tag).isNullOrBlank() }
                }
                MetadataSummary(
                    hasGps = hasGps,
                    hasCamera = hasCamera,
                    hasDate = hasDate,
                    hasSoftware = hasSoftware,
                    foundTagCount = count
                )
            } ?: MetadataSummary()
        }.getOrDefault(MetadataSummary())
    }

    // Strips EXIF tags in place without re-encoding JPEG pixels. Keeps TAG_ORIENTATION so
    // the photo continues to display right-side up.
    suspend fun scrubInPlace(context: Context, item: MediaItem): MetadataScrubResult = withContext(Dispatchers.IO) {
        if (!canScrubInPlace(item)) return@withContext MetadataScrubResult.UnsupportedFormat
        runCatching {
            context.contentResolver.openFileDescriptor(item.uri, "rw")?.use { pfd ->
                val exif = ExifInterface(pfd.fileDescriptor)
                ALL_SCRUB_TAGS.forEach { tag ->
                    exif.setAttribute(tag, null)
                }
                exif.saveAttributes()
                MetadataScrubResult.OverwrittenInPlace
            } ?: MetadataScrubResult.Failed
        }.getOrDefault(MetadataScrubResult.Failed)
    }

    // Re-encodes pixels to a fresh MediaStore file with zero EXIF/GPS/camera/date metadata.
    // Preserves visual orientation and leaves the original file untouched.
    suspend fun saveCleanCopy(context: Context, item: MediaItem): MetadataScrubResult = withContext(Dispatchers.IO) {
        if (!canScrubAsCopy(item)) return@withContext MetadataScrubResult.UnsupportedFormat
        runCatching {
            val resolver = context.contentResolver
            val orientation = runCatching {
                resolver.openInputStream(item.uri)?.use { s ->
                    ExifInterface(s).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val decoded = resolver.openInputStream(item.uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext MetadataScrubResult.Failed

            val matrix = orientationMatrix(orientation)
            val cleanBitmap = if (matrix != null) {
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val mimeLower = item.mimeType.lowercase(Locale.US)
            val usePng = mimeLower.contains("png")
            val format = if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            val ext = if (usePng) "png" else "jpg"
            val outMime = if (usePng) "image/png" else "image/jpeg"
            val baseName = item.displayName.substringBeforeLast('.').ifBlank { "Memory_photo" }
            val outName = "${baseName}_clean.$ext"

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, outName)
                put(MediaStore.MediaColumns.MIME_TYPE, outMime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Memory")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val insertedUri = resolver.insert(collection, values) ?: run {
                cleanBitmap.recycle()
                return@withContext MetadataScrubResult.Failed
            }

            val savedOk = resolver.openOutputStream(insertedUri)?.use { out ->
                cleanBitmap.compress(format, 95, out)
            } ?: false
            cleanBitmap.recycle()

            if (!savedOk) {
                resolver.delete(insertedUri, null, null)
                return@withContext MetadataScrubResult.Failed
            }

            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(insertedUri, done, null, null)
            MetadataScrubResult.CleanCopySaved(displayName = outName, uri = insertedUri)
        }.getOrDefault(MetadataScrubResult.Failed)
    }

    private fun orientationMatrix(orientation: Int): Matrix? {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            else -> return null
        }
        return m
    }
}
