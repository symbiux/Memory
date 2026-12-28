package com.symbiux.memory.data.trash

import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import com.symbiux.memory.data.db.TrashDao
import com.symbiux.memory.data.db.TrashItemEntity
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.security.Sha256Helper
import com.symbiux.memory.data.security.Sha256Helper.toHexStringLower
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

// Result of preparing safe SHA-256-verified Trash copies before asking Android to delete originals.
sealed interface PrepareTrashResult {
    data class Ready(val entries: List<TrashItemEntity>) : PrepareTrashResult
    data object NotEnoughSpace : PrepareTrashResult
    data object CopyOrVerifyFailed : PrepareTrashResult
}

// Manages Memory's safe 60-day Trash using a write-flush-readback SHA-256 protocol
// and a crash-safe journal in the encrypted Room database.
// Never deletes an original until its copy is verified on disk.
// Never logs file names, URIs, or paths.
class TrashManager(
    private val context: Context,
    private val trashDao: TrashDao,
    private val trashDir: File = File(context.filesDir, TRASH_FOLDER_NAME),
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val availableSpaceProvider: (File) -> Long = { dir ->
        dir.mkdirs()
        runCatching { StatFs(dir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)
    }
) {
    private val bufferBytes = 64 * 1024

    // Step 1: Verify free space, copy each item into private Trash storage, flush to disk,
    // read the written file back, and confirm its SHA-256 matches the original stream.
    suspend fun prepareSafeCopies(items: List<MediaItem>): PrepareTrashResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext PrepareTrashResult.CopyOrVerifyFailed
        trashDir.mkdirs()

        val requiredBytes = items.sumOf { it.sizeBytes.coerceAtLeast(0L) } + MIN_SPACE_HEADROOM_BYTES
        if (availableSpaceProvider(trashDir) < requiredBytes) {
            return@withContext PrepareTrashResult.NotEnoughSpace
        }

        val staged = mutableListOf<TrashItemEntity>()
        try {
            for (item in items) {
                val id = UUID.randomUUID().toString()
                val destFile = File(trashDir, "$id.bin")
                val entry = TrashItemEntity(
                    id = id,
                    originalMediaId = item.id,
                    originalUri = item.uri.toString(),
                    privateFilePath = destFile.absolutePath,
                    displayName = item.displayName,
                    mimeType = item.mimeType,
                    isVideo = item.isVideo,
                    dateMillis = item.dateMillis,
                    sizeBytes = item.sizeBytes,
                    width = item.width,
                    height = item.height,
                    durationMillis = item.durationMillis,
                    relativePath = item.relativePath,
                    sha256 = "",
                    state = TrashItemEntity.STATE_COPYING,
                    trashedAtMillis = 0L,
                    expiresAtMillis = 0L
                )
                trashDao.upsert(entry)

                val sourceDigest = copyAndFlushWithDigest(item.uri, destFile)
                    ?: run {
                        cleanupStaging(entry)
                        rollbackAll(staged)
                        return@withContext PrepareTrashResult.CopyOrVerifyFailed
                    }

                // Read the copied file back from disk and verify SHA-256 byte-for-byte.
                val readBackDigest = runCatching { Sha256Helper.digestFile(destFile) }.getOrNull()
                if (readBackDigest == null || readBackDigest != sourceDigest) {
                    cleanupStaging(entry)
                    rollbackAll(staged)
                    return@withContext PrepareTrashResult.CopyOrVerifyFailed
                }

                val verified = entry.copy(
                    sha256 = sourceDigest,
                    sizeBytes = destFile.length(),
                    state = TrashItemEntity.STATE_VERIFIED
                )
                trashDao.upsert(verified)
                staged.add(verified)
            }
            PrepareTrashResult.Ready(staged)
        } catch (_: Exception) {
            rollbackAll(staged)
            PrepareTrashResult.CopyOrVerifyFailed
        }
    }

    // Step 2: Build Android's system confirmation prompt to remove the originals from phone storage.
    fun buildDeleteRequest(uris: List<Uri>): PendingIntent =
        MediaStore.createDeleteRequest(context.contentResolver, uris)

    // Step 3a: Called ONLY when the user approves Android's delete prompt.
    suspend fun markDeleteApproved(entries: List<TrashItemEntity>) = withContext(Dispatchers.IO) {
        val now = clockMillis()
        val expires = now + RETENTION_MILLIS
        entries.forEach { entry ->
            trashDao.markDeleted(id = entry.id, trashedAt = now, expiresAt = expires)
        }
    }

    // Step 3b: Called when the user cancels/refuses or the prompt fails.
    // Deletes the temporary private copies so originals stay safely untouched.
    suspend fun discardPendingCopies(entries: List<TrashItemEntity>) = withContext(Dispatchers.IO) {
        rollbackAll(entries)
    }

    // Step 4: Restores Trash items back to MediaStore, verifies SHA-256 after writing,
    // and removes the Trash copy only after verification passes.
    suspend fun restoreItems(entries: List<TrashItemEntity>): Int = withContext(Dispatchers.IO) {
        var restored = 0
        for (entry in entries) {
            val privateFile = File(entry.privateFilePath)
            if (!privateFile.exists()) continue

            trashDao.updateState(entry.id, TrashItemEntity.STATE_RESTORING)
            val ok = restoreSingleFile(entry, privateFile)
            if (ok) {
                runCatching { privateFile.delete() }
                trashDao.deleteById(entry.id)
                restored++
            } else {
                // Keep the Trash copy safe if MediaStore restore fails.
                trashDao.updateState(entry.id, TrashItemEntity.STATE_DELETED)
            }
        }
        restored
    }

    private fun restoreSingleFile(entry: TrashItemEntity, privateFile: File): Boolean {
        val resolver = context.contentResolver
        val collection = if (entry.isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val fallbackFolder = if (entry.isVideo) {
            Environment.DIRECTORY_MOVIES + "/Memory"
        } else {
            Environment.DIRECTORY_PICTURES + "/Memory"
        }
        val targetPath = entry.relativePath.takeIf { it.isNotBlank() } ?: fallbackFolder

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, entry.displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, entry.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, targetPath)
            if (entry.dateMillis > 0L) {
                put(MediaStore.MediaColumns.DATE_TAKEN, entry.dateMillis)
                put(MediaStore.MediaColumns.DATE_MODIFIED, entry.dateMillis / 1000L)
            }
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val insertedUri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return false
        return try {
            val writeOk = resolver.openOutputStream(insertedUri, "w")?.use { output ->
                FileInputStream(privateFile).use { input ->
                    val buffer = ByteArray(bufferBytes)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
                true
            } ?: false
            if (!writeOk) {
                resolver.delete(insertedUri, null, null)
                return false
            }

            // Publish restored file and verify its SHA-256 against the Trash copy.
            val publishValues = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(insertedUri, publishValues, null, null)

            if (entry.sha256.isNotBlank()) {
                val restoredDigest = resolver.openInputStream(insertedUri)?.use { digestStream(it) }
                if (restoredDigest != entry.sha256) {
                    resolver.delete(insertedUri, null, null)
                    return false
                }
            }
            true
        } catch (_: Exception) {
            runCatching { resolver.delete(insertedUri, null, null) }
            false
        }
    }

    // Permanent delete (no Undo). Called only after user confirmation or 60-day expiration.
    suspend fun deletePermanently(entries: List<TrashItemEntity>): Int = withContext(Dispatchers.IO) {
        var count = 0
        entries.forEach { entry ->
            val file = File(entry.privateFilePath)
            if (file.exists()) {
                runCatching { file.delete() }
            }
            trashDao.deleteById(entry.id)
            count++
        }
        count
    }

    // Removes any items whose 60-day retention period has passed.
    suspend fun purgeExpired(): Int = withContext(Dispatchers.IO) {
        val expired = trashDao.getExpired(clockMillis())
        deletePermanently(expired)
    }

    // Reconciles interrupted Trash operations on app startup without losing photos.
    suspend fun reconcileOnStartup() = withContext(Dispatchers.IO) {
        val entries = trashDao.getAllJournalEntries()
        val now = clockMillis()
        for (entry in entries) {
            val privateFile = File(entry.privateFilePath)
            when (entry.state) {
                TrashItemEntity.STATE_COPYING -> {
                    // Copy never finished; safe to remove incomplete staging file. Original is untouched.
                    cleanupStaging(entry)
                }
                TrashItemEntity.STATE_VERIFIED -> {
                    // Check if the original still exists in MediaStore.
                    val originalExists = uriExists(Uri.parse(entry.originalUri))
                    if (originalExists) {
                        // Original is still safe on phone; remove redundant staging copy.
                        cleanupStaging(entry)
                    } else if (privateFile.exists()) {
                        // Original was already deleted right before crash; promote copy to active Trash!
                        trashDao.markDeleted(entry.id, now, now + RETENTION_MILLIS)
                    } else {
                        trashDao.deleteById(entry.id)
                    }
                }
                TrashItemEntity.STATE_RESTORING -> {
                    // Interrupted during restore: keep Trash copy active so user can retry safely.
                    if (privateFile.exists()) {
                        trashDao.updateState(entry.id, TrashItemEntity.STATE_DELETED)
                    } else {
                        trashDao.deleteById(entry.id)
                    }
                }
                TrashItemEntity.STATE_DELETED -> {
                    if (!privateFile.exists()) {
                        trashDao.deleteById(entry.id)
                    }
                }
            }
        }
        purgeExpired()
    }

    private fun uriExists(uri: Uri): Boolean = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns._ID),
            null,
            null,
            null
        )?.use { it.moveToFirst() } ?: false
    }.getOrDefault(false)

    private fun copyAndFlushWithDigest(sourceUri: Uri, destFile: File): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(bufferBytes)
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                    output.write(buffer, 0, read)
                }
                output.flush()
                // Force bytes onto physical storage before read-back check.
                output.fd.sync()
            }
        } ?: return null
        digest.digest().toHexStringLower()
    }.getOrNull()

    private fun digestStream(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(bufferBytes)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().toHexStringLower()
    }

    private suspend fun rollbackAll(entries: List<TrashItemEntity>) {
        entries.forEach { cleanupStaging(it) }
    }

    private suspend fun cleanupStaging(entry: TrashItemEntity) {
        val file = File(entry.privateFilePath)
        if (file.exists()) runCatching { file.delete() }
        trashDao.deleteById(entry.id)
    }

    companion object {
        const val TRASH_FOLDER_NAME = "trash"
        const val RETENTION_DAYS = 60L
        val RETENTION_MILLIS: Long = TimeUnit.DAYS.toMillis(RETENTION_DAYS)
        const val MIN_SPACE_HEADROOM_BYTES: Long = 16L * 1024L * 1024L

        fun daysRemaining(expiresAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
            val remaining = (expiresAtMillis - nowMillis).coerceAtLeast(0L)
            val days = ceil(remaining.toDouble() / TimeUnit.DAYS.toMillis(1).toDouble()).toInt()
            return days.coerceIn(0, RETENTION_DAYS.toInt())
        }
    }
}
