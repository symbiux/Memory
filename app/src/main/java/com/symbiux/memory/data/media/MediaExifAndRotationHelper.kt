package com.symbiux.memory.data.media

import android.app.PendingIntent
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
import kotlin.math.abs
import kotlin.math.roundToInt

enum class RotationSupport {
    LOSSLESS_JPEG,
    COPY_ONLY_STATIC,
    UNSUPPORTED_GIF,
    UNSUPPORTED_VIDEO
}

data class MediaExifDetails(
    val cameraDisplay: String? = null,
    val shotSettings: String? = null,
    val coordinatesText: String? = null,
    val orientationTag: Int = ExifInterface.ORIENTATION_NORMAL
)

data class PendingRotationRequest(
    val item: MediaItem,
    val deltaDegrees: Int,
    val previousOrientation: Int,
    val newOrientation: Int,
    val isUndo: Boolean = false
)

// Reads camera/GPS EXIF details lazily and performs lossless JPEG orientation updates
// or non-destructive rotated copies for static non-JPEG images.
// Never logs file names, paths, EXIF metadata, or GPS coordinates.
object MediaExifAndRotationHelper {

    fun classifyRotationSupport(item: MediaItem): RotationSupport {
        val mime = item.mimeType.lowercase(Locale.US)
        val name = item.displayName.lowercase(Locale.US)
        return when {
            item.isVideo || mime.startsWith("video/") -> RotationSupport.UNSUPPORTED_VIDEO
            mime == "image/gif" || name.endsWith(".gif") -> RotationSupport.UNSUPPORTED_GIF
            mime == "image/jpeg" || mime == "image/jpg" ||
                name.endsWith(".jpg") || name.endsWith(".jpeg") -> RotationSupport.LOSSLESS_JPEG
            else -> RotationSupport.COPY_ONLY_STATIC
        }
    }

    // Snaps an arbitrary two-finger rotation angle to the nearest 90° increment (0, 90, 180, 270).
    fun snapRotationDegrees(rawDegrees: Float): Int {
        if (abs(rawDegrees) < 25f) return 0
        val quarters = (rawDegrees / 90f).roundToInt()
        return normalizeQuarterTurns(quarters * 90)
    }

    fun normalizeQuarterTurns(degrees: Int): Int {
        val mod = ((degrees % 360) + 360) % 360
        return when {
            mod < 45 -> 0
            mod < 135 -> 90
            mod < 225 -> 180
            mod < 315 -> 270
            else -> 0
        }
    }

    fun computeRotatedOrientation(currentOrientation: Int, deltaDegrees: Int): Int {
        val turns = normalizeQuarterTurns(deltaDegrees)
        if (turns == 0) {
            return if (currentOrientation == ExifInterface.ORIENTATION_UNDEFINED) {
                ExifInterface.ORIENTATION_NORMAL
            } else {
                currentOrientation
            }
        }
        val steps = turns / 90
        var state = if (currentOrientation == ExifInterface.ORIENTATION_UNDEFINED) {
            ExifInterface.ORIENTATION_NORMAL
        } else {
            currentOrientation
        }
        repeat(steps) {
            state = rotateClockwise90(state)
        }
        return state
    }

    private fun rotateClockwise90(orientation: Int): Int = when (orientation) {
        ExifInterface.ORIENTATION_NORMAL -> ExifInterface.ORIENTATION_ROTATE_90
        ExifInterface.ORIENTATION_ROTATE_90 -> ExifInterface.ORIENTATION_ROTATE_180
        ExifInterface.ORIENTATION_ROTATE_180 -> ExifInterface.ORIENTATION_ROTATE_270
        ExifInterface.ORIENTATION_ROTATE_270 -> ExifInterface.ORIENTATION_NORMAL
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> ExifInterface.ORIENTATION_TRANSVERSE
        ExifInterface.ORIENTATION_TRANSVERSE -> ExifInterface.ORIENTATION_FLIP_VERTICAL
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> ExifInterface.ORIENTATION_TRANSPOSE
        ExifInterface.ORIENTATION_TRANSPOSE -> ExifInterface.ORIENTATION_FLIP_HORIZONTAL
        else -> ExifInterface.ORIENTATION_ROTATE_90
    }

    fun formatCoordinates(lat: Double, lon: Double): String {
        val latDir = if (lat >= 0.0) "N" else "S"
        val lonDir = if (lon >= 0.0) "E" else "W"
        return String.format(Locale.US, "%.4f° %s, %.4f° %s", abs(lat), latDir, abs(lon), lonDir)
    }

    fun formatAperture(raw: String?): String? {
        val value = parseExifDouble(raw) ?: return null
        if (value <= 0.0) return null
        val formatted = if (value % 1.0 == 0.0) {
            value.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
        return "f/$formatted"
    }

    fun formatExposureTime(raw: String?): String? {
        val value = parseExifDouble(raw) ?: return null
        if (value <= 0.0) return null
        return if (value >= 0.5) {
            val formatted = if (value % 1.0 == 0.0) "${value.toInt()}s" else String.format(Locale.US, "%.1fs", value)
            formatted
        } else {
            val denom = (1.0 / value).roundToInt().coerceAtLeast(1)
            "1/${denom}s"
        }
    }

    fun formatFocalLength(raw: String?): String? {
        val value = parseExifDouble(raw) ?: return null
        if (value <= 0.0) return null
        return if (abs(value - value.roundToInt()) < 0.05) {
            "${value.roundToInt()} mm"
        } else {
            String.format(Locale.US, "%.1f mm", value)
        }
    }

    private fun parseExifDouble(raw: String?): Double? {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return null
        return if (clean.contains('/')) {
            val parts = clean.split('/')
            if (parts.size != 2) return null
            val num = parts[0].trim().toDoubleOrNull() ?: return null
            val den = parts[1].trim().toDoubleOrNull() ?: return null
            if (den == 0.0) null else num / den
        } else {
            clean.toDoubleOrNull()
        }
    }

    suspend fun readExifDetails(context: Context, item: MediaItem): MediaExifDetails =
        withContext(Dispatchers.IO) {
            if (item.isVideo) return@withContext MediaExifDetails()
            runCatching {
                context.contentResolver.openInputStream(item.uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
                    val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
                    val cameraDisplay = when {
                        model.isNotEmpty() && make.isNotEmpty() && !model.startsWith(make, ignoreCase = true) -> "$make $model"
                        model.isNotEmpty() -> model
                        make.isNotEmpty() -> make
                        else -> null
                    }
                    val shotParts = buildList {
                        formatFocalLength(exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH))?.let(::add)
                        formatAperture(exif.getAttribute(ExifInterface.TAG_F_NUMBER))?.let(::add)
                        formatExposureTime(exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME))?.let(::add)
                        (exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)
                            ?: exif.getAttribute("PhotographicSensitivity"))
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                            ?.let { add("ISO $it") }
                    }
                    val latLon = FloatArray(2)
                    val coords = if (exif.getLatLong(latLon)) {
                        formatCoordinates(latLon[0].toDouble(), latLon[1].toDouble())
                    } else {
                        null
                    }
                    val orientation = exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                    MediaExifDetails(
                        cameraDisplay = cameraDisplay,
                        shotSettings = shotParts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
                        coordinatesText = coords,
                        orientationTag = orientation
                    )
                } ?: MediaExifDetails()
            }.getOrDefault(MediaExifDetails())
        }

    suspend fun readJpegOrientation(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    fun buildWriteRequest(context: Context, uris: List<Uri>): PendingIntent? {
        if (uris.isEmpty()) return null
        return runCatching {
            MediaStore.createWriteRequest(context.contentResolver, uris)
        }.getOrNull()
    }

    // Updates JPEG EXIF TAG_ORIENTATION in place without re-encoding pixels (100% lossless).
    suspend fun applyJpegOrientationInPlace(
        context: Context,
        uri: Uri,
        exifOrientation: Int
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                val exif = ExifInterface(pfd.fileDescriptor)
                exif.setAttribute(ExifInterface.TAG_ORIENTATION, exifOrientation.toString())
                exif.saveAttributes()
                true
            } ?: false
        }.getOrDefault(false)
    }

    // Saves a rotated copy for static non-JPEG formats (PNG/WebP/HEIC) without altering the original.
    suspend fun saveRotatedStaticCopy(
        context: Context,
        item: MediaItem,
        deltaDegrees: Int
    ): String? = withContext(Dispatchers.IO) {
        val turns = normalizeQuarterTurns(deltaDegrees)
        if (turns == 0) return@withContext null
        runCatching {
            val resolver = context.contentResolver
            val decoded = resolver.openInputStream(item.uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext null

            val matrix = Matrix().apply { postRotate(turns.toFloat()) }
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) decoded.recycle()

            val mimeLower = item.mimeType.lowercase(Locale.US)
            val usePng = mimeLower.contains("png")
            val format = if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            val ext = if (usePng) "png" else "jpg"
            val outMime = if (usePng) "image/png" else "image/jpeg"
            val baseName = item.displayName.substringBeforeLast('.').ifBlank { "Memory_photo" }
            val outName = "${baseName}_rotated.$ext"

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, outName)
                put(MediaStore.MediaColumns.MIME_TYPE, outMime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Memory")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val insertedUri = resolver.insert(collection, values) ?: run {
                rotated.recycle()
                return@withContext null
            }

            val savedOk = resolver.openOutputStream(insertedUri)?.use { out ->
                rotated.compress(format, 95, out)
            } ?: false
            rotated.recycle()

            if (!savedOk) {
                resolver.delete(insertedUri, null, null)
                return@withContext null
            }

            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(insertedUri, done, null, null)
            outName
        }.getOrNull()
    }
}
