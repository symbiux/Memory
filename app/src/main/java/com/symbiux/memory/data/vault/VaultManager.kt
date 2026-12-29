package com.symbiux.memory.data.vault

import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import com.symbiux.memory.data.db.VaultDao
import com.symbiux.memory.data.db.VaultItemEntity
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.security.Sha256Helper
import com.symbiux.memory.data.share.ShareCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

sealed interface PrepareVaultResult {
    data class Ready(val entries: List<VaultItemEntity>) : PrepareVaultResult
    data object NotEnoughSpace : PrepareVaultResult
    data object VaultLocked : PrepareVaultResult
    data object Failed : PrepareVaultResult
}

data class VaultEncryptProgress(
    val active: Boolean = false,
    val doneBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val label: String = ""
)

// Safely encrypts selected photos/videos into noBackupFilesDir/vault/<id>.menc using AES-256-GCM.
// Never asks Android to delete an original until its encrypted copy is written, flushed,
// decrypted back, and verified by exact SHA-256 match.
class VaultManager(
    private val context: Context,
    private val vaultDao: VaultDao,
    private val vaultDir: File = File(context.noBackupFilesDir, "vault")
) {
    private val minHeadroomBytes = 16L * 1024L * 1024L

    suspend fun prepareEncryptedCopies(
        items: List<MediaItem>,
        masterKeyBytes: ByteArray?,
        vaultAlbumId: Long? = null,
        onProgress: (VaultEncryptProgress) -> Unit = {}
    ): PrepareVaultResult = withContext(Dispatchers.IO) {
        if (masterKeyBytes == null || masterKeyBytes.size != 32) return@withContext PrepareVaultResult.VaultLocked
        if (items.isEmpty()) return@withContext PrepareVaultResult.Failed

        vaultDir.mkdirs()
        val totalNeeded = items.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val available = runCatching { StatFs(vaultDir.absolutePath).availableBytes }.getOrDefault(0L)
        if (available < totalNeeded + minHeadroomBytes) {
            return@withContext PrepareVaultResult.NotEnoughSpace
        }

        val verified = mutableListOf<VaultItemEntity>()
        var doneBytes = 0L
        onProgress(VaultEncryptProgress(true, 0L, totalNeeded, "Encrypting..."))

        try {
            for (item in items) {
                val id = UUID.randomUUID().toString()
                val encFile = File(vaultDir, "$id.menc")
                val entry = VaultItemEntity(
                    id = id,
                    vaultAlbumId = vaultAlbumId,
                    originalMediaId = item.id,
                    originalUri = item.uri.toString(),
                    encryptedFilePath = encFile.absolutePath,
                    displayName = item.displayName,
                    mimeType = item.mimeType,
                    isVideo = item.isVideo,
                    dateMillis = item.dateMillis,
                    sizeBytes = item.sizeBytes,
                    width = item.width,
                    height = item.height,
                    durationMillis = item.durationMillis,
                    relativePath = item.relativePath,
                    plainSha256 = "",
                    state = VaultItemEntity.STATE_COPYING,
                    addedAtMillis = System.currentTimeMillis()
                )
                vaultDao.upsertItem(entry)

                val encResult = context.contentResolver.openInputStream(item.uri)?.use { input ->
                    FileOutputStream(encFile).use { output ->
                        val r = ShareCrypto.encryptStream(input, output, masterKeyBytes)
                        output.fd.sync()
                        r
                    }
                } ?: run {
                    encFile.delete()
                    vaultDao.deleteById(id)
                    throw IllegalStateException("Could not open source item")
                }

                // Read back and verify decrypted SHA-256 matches original before approving deletion.
                val verifySha = verifyEncryptedCopySha256(encFile, masterKeyBytes)
                if (!verifySha.equals(encResult.plainSha256, ignoreCase = true)) {
                    encFile.delete()
                    vaultDao.deleteById(id)
                    throw SecurityException("Encrypted copy verification failed")
                }

                val verifiedEntry = entry.copy(
                    plainSha256 = encResult.plainSha256,
                    sizeBytes = encResult.plainBytes,
                    state = VaultItemEntity.STATE_VERIFIED
                )
                vaultDao.upsertItem(verifiedEntry)
                verified.add(verifiedEntry)

                doneBytes += item.sizeBytes.coerceAtLeast(0L)
                onProgress(VaultEncryptProgress(true, doneBytes, totalNeeded, "Encrypting..."))
            }
            onProgress(VaultEncryptProgress(false))
            PrepareVaultResult.Ready(verified)
        } catch (_: Exception) {
            onProgress(VaultEncryptProgress(false))
            discardPendingCopies(verified)
            PrepareVaultResult.Failed
        }
    }

    fun buildDeleteRequest(uris: List<Uri>): PendingIntent? {
        if (uris.isEmpty()) return null
        return runCatching {
            MediaStore.createDeleteRequest(context.contentResolver, uris)
        }.getOrNull()
    }

    suspend fun markLockedAfterDeleteApproved(entries: List<VaultItemEntity>) = withContext(Dispatchers.IO) {
        entries.forEach { vaultDao.updateState(it.id, VaultItemEntity.STATE_LOCKED) }
    }

    suspend fun discardPendingCopies(entries: List<VaultItemEntity>) = withContext(Dispatchers.IO) {
        entries.forEach { entry ->
            runCatching { File(entry.encryptedFilePath).delete() }
            vaultDao.deleteById(entry.id)
        }
    }

    // Decrypts a Vault item to a temporary file strictly in private cache for viewing while unlocked.
    suspend fun decryptToTempFile(
        entry: VaultItemEntity,
        masterKeyBytes: ByteArray
    ): File? = withContext(Dispatchers.IO) {
        val encFile = File(entry.encryptedFilePath)
        val vaultBase = vaultDir.canonicalPath + File.separator
        if (!encFile.exists() || !encFile.canonicalPath.startsWith(vaultBase)) return@withContext null
        val previewDir = File(context.cacheDir, "vault_view").apply { mkdirs() }
        val ext = entry.displayName.substringAfterLast('.', if (entry.isVideo) "mp4" else "jpg")
            .filter { it.isLetterOrDigit() }
            .take(8)
            .ifEmpty { if (entry.isVideo) "mp4" else "jpg" }
        val outFile = File(previewDir, "${entry.id}.$ext")
        val previewBase = previewDir.canonicalPath + File.separator
        if (!outFile.canonicalPath.startsWith(previewBase)) return@withContext null
        if (outFile.exists() && outFile.length() > 0L) return@withContext outFile
        runCatching {
            ShareCrypto.decryptFile(encFile, outFile, masterKeyBytes, expectedSha256 = entry.plainSha256)
            outFile
        }.getOrNull()
    }

    // Moves locked items back to Photos safely (decrypt -> MediaStore -> SHA-256 check -> remove Vault copy).
    suspend fun moveOutToPhotos(
        entries: List<VaultItemEntity>,
        masterKeyBytes: ByteArray
    ): Int = withContext(Dispatchers.IO) {
        var restored = 0
        for (entry in entries) {
            val encFile = File(entry.encryptedFilePath)
            if (!encFile.exists()) continue
            vaultDao.updateState(entry.id, VaultItemEntity.STATE_RESTORING)
            val tempDec = File(context.cacheDir, "vault_restore_${entry.id}.tmp")
            val ok = try {
                val dec = ShareCrypto.decryptFile(encFile, tempDec, masterKeyBytes, expectedSha256 = entry.plainSha256)
                val inserted = writeRestoredToMediaStore(tempDec, entry)
                inserted && dec.plainSha256.equals(entry.plainSha256, ignoreCase = true)
            } catch (_: Exception) {
                false
            } finally {
                tempDec.delete()
            }

            if (ok) {
                encFile.delete()
                vaultDao.deleteById(entry.id)
                restored++
            } else {
                vaultDao.updateState(entry.id, VaultItemEntity.STATE_LOCKED)
            }
        }
        restored
    }

    fun clearPreviewCache() {
        val dir = File(context.cacheDir, "vault_view")
        dir.listFiles()?.forEach { file ->
            runCatching {
                if (file.isFile) {
                    val wipeLen = file.length().coerceAtMost(4096L).toInt()
                    if (wipeLen > 0) {
                        java.io.RandomAccessFile(file, "rw").use { raf ->
                            raf.seek(0L)
                            raf.write(ByteArray(wipeLen))
                        }
                    }
                }
                file.delete()
            }
        }
        context.cacheDir.listFiles { f -> f.name.startsWith("vault_restore_") }
            ?.forEach { runCatching { it.delete() } }
    }

    suspend fun reconcileOnStartup() = withContext(Dispatchers.IO) {
        clearPreviewCache()
        val all = vaultDao.getAllJournalEntries()
        all.forEach { entry ->
            when (entry.state) {
                VaultItemEntity.STATE_COPYING, VaultItemEntity.STATE_VERIFIED -> {
                    runCatching { File(entry.encryptedFilePath).delete() }
                    vaultDao.deleteById(entry.id)
                }
                VaultItemEntity.STATE_RESTORING -> {
                    vaultDao.updateState(entry.id, VaultItemEntity.STATE_LOCKED)
                }
            }
        }
    }

    private fun verifyEncryptedCopySha256(encFile: File, masterKeyBytes: ByteArray): String {
        val digestOut = java.security.MessageDigest.getInstance("SHA-256")
        val sink = object : java.io.OutputStream() {
            override fun write(b: Int) { digestOut.update(b.toByte()) }
            override fun write(b: ByteArray, off: Int, len: Int) { digestOut.update(b, off, len) }
        }
        FileInputStream(encFile).use { input ->
            ShareCrypto.decryptStream(input, sink, masterKeyBytes)
        }
        return with(Sha256Helper) { digestOut.digest().toHexStringLower() }
    }

    private fun writeRestoredToMediaStore(plainFile: File, entry: VaultItemEntity): Boolean {
        val resolver = context.contentResolver
        val collection = if (entry.isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val relFolder = entry.relativePath.ifBlank {
            if (entry.isVideo) "${Environment.DIRECTORY_MOVIES}/Memory" else "${Environment.DIRECTORY_PICTURES}/Memory"
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, entry.displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, entry.mimeType.ifBlank { if (entry.isVideo) "video/mp4" else "image/jpeg" })
            put(MediaStore.MediaColumns.RELATIVE_PATH, relFolder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: return false
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(plainFile).use { input -> input.copyTo(out) }
            } ?: run {
                resolver.delete(uri, null, null)
                return false
            }
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            true
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            false
        }
    }
}
