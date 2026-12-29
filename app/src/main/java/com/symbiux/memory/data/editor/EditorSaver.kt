package com.symbiux.memory.data.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest

sealed interface SaveCopyResult {
    data class Success(val uri: Uri, val displayName: String, val note: String? = null) : SaveCopyResult
    data class Failed(val reason: String) : SaveCopyResult
}

// Saves edited photos and trimmed/rotated videos strictly as NEW copies in MediaStore.
// Never overwrites, modifies, or deletes the original file.
object EditorSaver {

    suspend fun saveEditedPhotoCopy(
        context: Context,
        bitmap: Bitmap,
        originalName: String
    ): SaveCopyResult = withContext(Dispatchers.IO) {
        val base = originalName.substringBeforeLast(".").ifBlank { "Memory" }
        val fileName = "${base}_edit_${System.currentTimeMillis()}.jpg"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Memory")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext SaveCopyResult.Failed("Could not create photo copy.")

        return@withContext try {
            val expectedHash = writeAndHashJpeg(context, uri, bitmap)
                ?: throw IllegalStateException("Could not write photo bytes.")

            // Read back written file to verify integrity before clearing IS_PENDING.
            val readBackHash = sha256OfUri(context, uri)
            if (readBackHash != expectedHash) {
                throw IllegalStateException("Saved copy failed SHA-256 verification.")
            }

            val finish = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, finish, null, null)
            SaveCopyResult.Success(uri = uri, displayName = fileName)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            SaveCopyResult.Failed(e.message ?: "Could not save photo copy.")
        }
    }

    // Losslessly trims and applies rotation hint to a new MP4 copy using Android MediaExtractor + MediaMuxer.
    // Keeps the original video untouched.
    suspend fun saveTrimmedVideoCopy(
        context: Context,
        sourceUri: Uri,
        originalName: String,
        editState: VideoEditState
    ): SaveCopyResult = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "memory_video_edit_${System.currentTimeMillis()}.mp4")
        val resolver = context.contentResolver
        val base = originalName.substringBeforeLast(".").ifBlank { "Memory" }
        val fileName = "${base}_edit_${System.currentTimeMillis()}.mp4"

        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        try {
            val pfd = resolver.openFileDescriptor(sourceUri, "r")
                ?: return@withContext SaveCopyResult.Failed("Could not open source video.")

            pfd.use { fd ->
                val ex = MediaExtractor().apply { setDataSource(fd.fileDescriptor) }
                extractor = ex
                val mx = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                muxer = mx

                val rotation = ((editState.rotationDegrees % 360) + 360) % 360
                if (rotation != 0) {
                    mx.setOrientationHint(rotation)
                }

                val trackMap = HashMap<Int, Int>()
                var maxBufSize = 256 * 1024
                for (i in 0 until ex.trackCount) {
                    val format = ex.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                        ex.selectTrack(i)
                        trackMap[i] = mx.addTrack(format)
                        if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                            maxBufSize = maxOf(maxBufSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                        }
                    }
                }
                if (trackMap.isEmpty()) {
                    throw IllegalStateException("No playable video or audio track found.")
                }

                val startUs = (editState.trimStartMs.coerceAtLeast(0L)) * 1000L
                val endUs = if (editState.trimEndMs > editState.trimStartMs) editState.trimEndMs * 1000L else Long.MAX_VALUE
                if (startUs > 0L) {
                    ex.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                }

                mx.start()
                val buffer = ByteBuffer.allocate(maxBufSize)
                val info = MediaCodec.BufferInfo()
                while (true) {
                    val trackIdx = ex.sampleTrackIndex
                    if (trackIdx < 0) break
                    val sampleTime = ex.sampleTime
                    if (sampleTime > endUs) break
                    val outTrack = trackMap[trackIdx]
                    if (outTrack == null) {
                        ex.advance()
                        continue
                    }
                    info.offset = 0
                    info.size = ex.readSampleData(buffer, 0)
                    if (info.size < 0) break
                    info.presentationTimeUs = (sampleTime - startUs).coerceAtLeast(0L)
                    info.flags = ex.sampleFlags
                    mx.writeSampleData(outTrack, buffer, info)
                    ex.advance()
                }
                mx.stop()
            }

            // Copy verified temp MP4 into MediaStore Movies/Memory.
            val expectedHash = sha256OfFile(tempFile)
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Memory")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val destUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext SaveCopyResult.Failed("Could not create video copy.")

            try {
                resolver.openOutputStream(destUri)?.use { out ->
                    tempFile.inputStream().use { input -> input.copyTo(out) }
                    out.flush()
                } ?: throw IllegalStateException("Could not write video copy.")

                if (sha256OfUri(context, destUri) != expectedHash) {
                    throw IllegalStateException("Saved video copy failed SHA-256 verification.")
                }
                resolver.update(
                    destUri,
                    ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) },
                    null,
                    null
                )
                val note = if (editState.speed != 1.0f || editState.cropAspect != CropAspect.FULL || editState.textOverlays.isNotEmpty()) {
                    "Saved trimmed copy. Crop, speed, and text preview stay offline without re-encoding."
                } else {
                    null
                }
                SaveCopyResult.Success(uri = destUri, displayName = fileName, note = note)
            } catch (e: Exception) {
                runCatching { resolver.delete(destUri, null, null) }
                throw e
            }
        } catch (e: Exception) {
            SaveCopyResult.Failed(e.message ?: "Could not save video copy.")
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor?.release() }
            runCatching { tempFile.delete() }
        }
    }

    private fun writeAndHashJpeg(context: Context, uri: Uri, bitmap: Bitmap): String? {
        val temp = File(context.cacheDir, "memory_photo_edit_${System.currentTimeMillis()}.jpg")
        return try {
            FileOutputStream(temp).use { fos ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)) return null
                fos.flush()
                fos.fd.sync()
            }
            val hash = sha256OfFile(temp)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                temp.inputStream().use { it.copyTo(out) }
                out.flush()
            } ?: return null
            hash
        } finally {
            runCatching { temp.delete() }
        }
    }

    private fun sha256OfFile(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun sha256OfUri(context: Context, uri: Uri): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    digest.update(buf, 0, read)
                }
            } ?: return@runCatching null
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }
}
