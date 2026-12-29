package com.symbiux.memory.data.backup

import android.content.Context
import android.net.Uri
import com.symbiux.memory.data.MemoryRepository
import com.symbiux.memory.data.db.AlbumEntity
import com.symbiux.memory.data.db.AlbumMediaEntity
import com.symbiux.memory.data.db.FavouriteEntity
import com.symbiux.memory.data.db.VaultAlbumEntity
import com.symbiux.memory.data.db.VaultItemEntity
import com.symbiux.memory.data.security.Sha256Helper
import com.symbiux.memory.data.share.ShareCrypto
import com.symbiux.memory.data.vault.VaultKeyManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

sealed interface BackupResult {
    data class Success(
        val fileName: String,
        val totalItems: Int,
        val vaultItemCount: Int,
        val albumCount: Int,
        val favouriteCount: Int,
        val bytesWritten: Long,
        val includedVault: Boolean
    ) : BackupResult

    data class Failed(val reason: String) : BackupResult
}

sealed interface RestoreResult {
    data class Success(
        val totalRestored: Int,
        val vaultItemCount: Int,
        val albumCount: Int,
        val favouriteCount: Int,
        val preferencesCount: Int,
        val skippedVaultReason: String? = null
    ) : RestoreResult

    data class Failed(val reason: String) : RestoreResult
}

// Offline, passphrase-encrypted .membackup archive engine.
// Format:
//   [0..3]   Magic "MEMB"
//   [4]      Format version (1)
//   [5..8]   Argon2id memoryKiB (int32 BE)
//   [9..12]  Argon2id iterations (int32 BE)
//   [13..28] Random 16-byte salt
//   [29..40] Random 12-byte AES-256-GCM IV
//   [41..]   AES-256-GCM ciphertext + 128-bit tag of a ZIP payload:
//              - manifest.json (safe preferences, favourites, albums, vault metadata, SHA-256 digests)
//              - vault/<id>.bin (decrypted Vault bytes re-protected by the outer backup AES-GCM layer)
// Never exports Vault PINs, salts, recovery codes, or raw database keys.
class EncryptedBackupManager(
    private val context: Context,
    private val repository: MemoryRepository,
    private val argonMemoryKb: Int = VaultKeyManager.DEFAULT_ARGON2_MEMORY_KB,
    private val argonIterations: Int = VaultKeyManager.DEFAULT_ARGON2_ITERATIONS
) {
    private val rng = SecureRandom()

    suspend fun createBackup(
        targetUri: Uri,
        passphrase: String,
        vaultMasterKey: ByteArray?,
        fileNameHint: String = "memory_backup.membackup"
    ): BackupResult = withContext(Dispatchers.IO) {
        if (passphrase.length < MIN_PASSPHRASE_LENGTH) {
            return@withContext BackupResult.Failed("Passphrase must be at least $MIN_PASSPHRASE_LENGTH characters.")
        }

        val includeVault = vaultMasterKey != null && vaultMasterKey.size == 32
        try {
            // 1. Gather safe preferences, favourites, custom albums, and optional Vault items.
            val safePrefs = repository.exportSafePreferences()
            val favourites = repository.getAllFavourites()
            val albums = repository.getAllAlbums()
            val albumLinks = repository.getAllAlbumMedia()
            val vaultAlbums = if (includeVault) repository.getAllVaultAlbums() else emptyList()
            val vaultItems = if (includeVault) repository.getLockedVaultItems() else emptyList()

            // 2. Build the inner ZIP payload in memory / temp file for OOM-safe streaming.
            val zipTemp = File.createTempFile("membak_", ".zip", context.cacheDir)
            val encryptedTemp = File.createTempFile("membak_", ".membackup", context.cacheDir)
            try {
                var exportedVaultCount = 0
                val vaultManifestArray = JSONArray()

                ZipOutputStream(FileOutputStream(zipTemp).buffered()).use { zos ->
                    if (includeVault) {
                        for (entry in vaultItems) {
                            val encFile = File(entry.encryptedFilePath)
                            if (!encFile.exists()) continue
                            val plainOut = File.createTempFile("vplain_", ".tmp", context.cacheDir)
                            try {
                                val decOk = runCatching {
                                    val decResult = FileInputStream(encFile).use { input ->
                                        FileOutputStream(plainOut).use { output ->
                                            ShareCrypto.decryptStream(
                                                input = input,
                                                output = output,
                                                keyBytes = vaultMasterKey
                                            )
                                        }
                                    }
                                    decResult.plainSha256.equals(entry.plainSha256, ignoreCase = true)
                                }.getOrDefault(false)

                                if (!decOk) continue

                                val actualSha = Sha256Helper.digestFile(plainOut)
                                val zipPath = "vault/${entry.id}.bin"
                                zos.putNextEntry(ZipEntry(zipPath))
                                FileInputStream(plainOut).use { it.copyTo(zos) }
                                zos.closeEntry()

                                vaultManifestArray.put(JSONObject().apply {
                                    put("id", entry.id)
                                    put("vaultAlbumId", entry.vaultAlbumId ?: JSONObject.NULL)
                                    put("displayName", entry.displayName)
                                    put("mimeType", entry.mimeType)
                                    put("isVideo", entry.isVideo)
                                    put("dateMillis", entry.dateMillis)
                                    put("sizeBytes", plainOut.length())
                                    put("width", entry.width)
                                    put("height", entry.height)
                                    put("durationMillis", entry.durationMillis)
                                    put("relativePath", entry.relativePath)
                                    put("plainSha256", actualSha)
                                    put("addedAtMillis", entry.addedAtMillis)
                                    put("zipPath", zipPath)
                                })
                                exportedVaultCount++
                            } finally {
                                plainOut.delete()
                            }
                        }
                    }

                    val manifestJson = buildManifestJson(
                        safePrefs = safePrefs,
                        favourites = favourites,
                        albums = albums,
                        albumLinks = albumLinks,
                        vaultAlbums = vaultAlbums,
                        vaultItemsJson = vaultManifestArray,
                        includedVault = includeVault
                    )
                    val manifestBytes = manifestJson.toByteArray(Charsets.UTF_8)
                    zos.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                    zos.write(manifestBytes)
                    zos.closeEntry()
                }

                // 3. Encrypt the ZIP bytes using Argon2id + AES-256-GCM.
                val plainZipBytes = zipTemp.readBytes()
                val archiveBytes = encryptArchiveBytes(
                    plainPayload = plainZipBytes,
                    passphrase = passphrase,
                    memKb = argonMemoryKb,
                    iter = argonIterations
                )
                encryptedTemp.writeBytes(archiveBytes)
                val expectedArchiveSha = Sha256Helper.digestBytes(archiveBytes)

                // 4. Write to the user-selected SAF URI and flush.
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    out.write(archiveBytes)
                    out.flush()
                } ?: return@withContext BackupResult.Failed("Could not open backup destination.")

                // 5. Read back from the destination URI and verify SHA-256 matches byte-for-byte.
                val readBackSha = context.contentResolver.openInputStream(targetUri)?.use { input ->
                    val digest = java.security.MessageDigest.getInstance("SHA-256")
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        digest.update(buf, 0, r)
                    }
                    with(Sha256Helper) { digest.digest().toHexStringLower() }
                } ?: return@withContext BackupResult.Failed("Could not verify saved backup file.")

                if (!readBackSha.equals(expectedArchiveSha, ignoreCase = true)) {
                    return@withContext BackupResult.Failed("Backup verification failed. Please try saving again.")
                }

                val totalItems = favourites.size + albums.size + exportedVaultCount
                repository.recordBackupCompleted(System.currentTimeMillis(), totalItems)

                BackupResult.Success(
                    fileName = fileNameHint,
                    totalItems = totalItems,
                    vaultItemCount = exportedVaultCount,
                    albumCount = albums.size,
                    favouriteCount = favourites.size,
                    bytesWritten = archiveBytes.size.toLong(),
                    includedVault = includeVault
                )
            } finally {
                zipTemp.delete()
                encryptedTemp.delete()
            }
        } catch (e: Exception) {
            BackupResult.Failed("Could not create encrypted backup.")
        }
    }

    suspend fun restoreBackup(
        sourceUri: Uri,
        passphrase: String,
        vaultMasterKey: ByteArray?
    ): RestoreResult = withContext(Dispatchers.IO) {
        if (passphrase.isEmpty()) {
            return@withContext RestoreResult.Failed("Enter your backup passphrase first.")
        }

        try {
            val archiveBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: return@withContext RestoreResult.Failed("Could not read selected backup file.")

            val plainZipBytes = decryptArchiveBytes(archiveBytes, passphrase)
                ?: return@withContext RestoreResult.Failed("Wrong passphrase or damaged backup file.")

            // First pass: extract manifest and vault blobs into temp directory to validate ALL checksums before mutating DB.
            val stagingDir = File(context.cacheDir, "restore_${UUID.randomUUID()}").apply { mkdirs() }
            try {
                var manifestText: String? = null
                val extractedFiles = HashMap<String, File>()

                ZipInputStream(ByteArrayInputStream(plainZipBytes)).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        val safeName = entry.name
                        if (safeName == MANIFEST_ENTRY) {
                            val out = ByteArrayOutputStream()
                            zis.copyTo(out)
                            manifestText = out.toString(Charsets.UTF_8.name())
                        } else if (safeName.startsWith("vault/") && !safeName.contains("..")) {
                            val target = File(stagingDir, safeName.substringAfterLast('/'))
                            FileOutputStream(target).use { out -> zis.copyTo(out) }
                            extractedFiles[safeName] = target
                        }
                        zis.closeEntry()
                    }
                }

                val manifest = manifestText?.let { JSONObject(it) }
                    ?: return@withContext RestoreResult.Failed("Backup manifest is missing or damaged.")

                // Validate SHA-256 of every staged Vault blob before restoring anything.
                val vaultItemsArray = manifest.optJSONArray("vaultItems") ?: JSONArray()
                for (i in 0 until vaultItemsArray.length()) {
                    val obj = vaultItemsArray.getJSONObject(i)
                    val zipPath = obj.optString("zipPath")
                    val expectedSha = obj.optString("plainSha256")
                    val staged = extractedFiles[zipPath]
                        ?: return@withContext RestoreResult.Failed("Backup is missing an encrypted Vault file.")
                    val actualSha = Sha256Helper.digestFile(staged)
                    if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                        return@withContext RestoreResult.Failed("Backup integrity check failed. Nothing was changed.")
                    }
                }

                // 1. Restore safe preferences.
                val prefsObj = manifest.optJSONObject("preferences") ?: JSONObject()
                val prefMap = HashMap<String, String>()
                val keys = prefsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    prefMap[k] = prefsObj.optString(k)
                }
                val prefsCount = repository.importSafePreferences(prefMap)

                // 2. Restore favourites.
                val favsArray = manifest.optJSONArray("favourites") ?: JSONArray()
                var favCount = 0
                for (i in 0 until favsArray.length()) {
                    val obj = favsArray.getJSONObject(i)
                    val mediaId = obj.optLong("mediaId", -1L)
                    val uriStr = obj.optString("contentUri")
                    if (mediaId >= 0L && uriStr.isNotBlank()) {
                        repository.setFavourite(mediaId, uriStr, true)
                        favCount++
                    }
                }

                // 3. Restore custom albums and memberships.
                val albumsArray = manifest.optJSONArray("albums") ?: JSONArray()
                val oldToNewAlbumId = HashMap<Long, Long>()
                val existingAlbums = repository.getAllAlbums().associateBy { it.name.lowercase() }
                var restoredAlbumCount = 0
                for (i in 0 until albumsArray.length()) {
                    val obj = albumsArray.getJSONObject(i)
                    val oldId = obj.optLong("id", -1L)
                    val name = obj.optString("name").trim()
                    if (name.isEmpty()) continue
                    val targetId = existingAlbums[name.lowercase()]?.id ?: repository.createAlbum(name)
                    if (targetId != null && oldId >= 0L) {
                        oldToNewAlbumId[oldId] = targetId
                        restoredAlbumCount++
                    }
                }

                val linksArray = manifest.optJSONArray("albumLinks") ?: JSONArray()
                val linksToInsert = mutableListOf<AlbumMediaEntity>()
                for (i in 0 until linksArray.length()) {
                    val obj = linksArray.getJSONObject(i)
                    val oldAlbumId = obj.optLong("albumId", -1L)
                    val newAlbumId = oldToNewAlbumId[oldAlbumId] ?: continue
                    val mediaId = obj.optLong("mediaId", -1L)
                    val uriStr = obj.optString("contentUri")
                    val addedAt = obj.optLong("addedAtMillis", System.currentTimeMillis())
                    if (mediaId >= 0L && uriStr.isNotBlank()) {
                        linksToInsert.add(AlbumMediaEntity(newAlbumId, mediaId, uriStr, addedAt))
                    }
                }
                if (linksToInsert.isNotEmpty()) {
                    repository.insertAlbumLinksRaw(linksToInsert)
                }

                // 4. Restore Vault albums and encrypted items if Vault is currently unlocked.
                var restoredVaultCount = 0
                var skippedVaultReason: String? = null
                if (vaultItemsArray.length() > 0) {
                    if (vaultMasterKey == null || vaultMasterKey.size != 32) {
                        skippedVaultReason = "Vault items were verified but skipped because Vault is locked. Pull down on Photos to unlock Vault and restore again."
                    } else {
                        val vaultDir = File(context.noBackupFilesDir, "vault").apply { mkdirs() }
                        val vaultAlbumsArray = manifest.optJSONArray("vaultAlbums") ?: JSONArray()
                        val existingVaultAlbums = repository.getAllVaultAlbums().associateBy { it.name.lowercase() }
                        val oldToNewVaultAlbum = HashMap<Long, Long>()
                        for (i in 0 until vaultAlbumsArray.length()) {
                            val obj = vaultAlbumsArray.getJSONObject(i)
                            val oldId = obj.optLong("id", -1L)
                            val name = obj.optString("name").trim()
                            if (name.isEmpty()) continue
                            val newId = existingVaultAlbums[name.lowercase()]?.id ?: repository.createVaultAlbum(name)
                            if (newId != null && oldId >= 0L) oldToNewVaultAlbum[oldId] = newId
                        }

                        val vaultDao = repository.vaultDao
                        if (vaultDao != null) {
                            for (i in 0 until vaultItemsArray.length()) {
                                val obj = vaultItemsArray.getJSONObject(i)
                                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                                val zipPath = obj.optString("zipPath")
                                val staged = extractedFiles[zipPath] ?: continue
                                val encFile = File(vaultDir, "$id.menc")
                                val encResult = FileInputStream(staged).use { input ->
                                    FileOutputStream(encFile).use { output ->
                                        val r = ShareCrypto.encryptStream(input, output, vaultMasterKey)
                                        output.fd.sync()
                                        r
                                    }
                                }
                                val oldVaultAlbumId = if (obj.isNull("vaultAlbumId")) null else obj.optLong("vaultAlbumId")
                                val mappedVaultAlbum = oldVaultAlbumId?.let { oldToNewVaultAlbum[it] }
                                vaultDao.upsertItem(
                                    VaultItemEntity(
                                        id = id,
                                        vaultAlbumId = mappedVaultAlbum,
                                        originalMediaId = 0L,
                                        originalUri = "",
                                        encryptedFilePath = encFile.absolutePath,
                                        displayName = obj.optString("displayName", "restored_item"),
                                        mimeType = obj.optString("mimeType", "application/octet-stream"),
                                        isVideo = obj.optBoolean("isVideo", false),
                                        dateMillis = obj.optLong("dateMillis", System.currentTimeMillis()),
                                        sizeBytes = encResult.plainBytes,
                                        width = obj.optInt("width", 0),
                                        height = obj.optInt("height", 0),
                                        durationMillis = obj.optLong("durationMillis", 0L),
                                        relativePath = obj.optString("relativePath", "DCIM/Memory/"),
                                        plainSha256 = encResult.plainSha256,
                                        state = VaultItemEntity.STATE_LOCKED,
                                        addedAtMillis = obj.optLong("addedAtMillis", System.currentTimeMillis())
                                    )
                                )
                                restoredVaultCount++
                            }
                        }
                    }
                }

                RestoreResult.Success(
                    totalRestored = restoredVaultCount + restoredAlbumCount + favCount + prefsCount,
                    vaultItemCount = restoredVaultCount,
                    albumCount = restoredAlbumCount,
                    favouriteCount = favCount,
                    preferencesCount = prefsCount,
                    skippedVaultReason = skippedVaultReason
                )
            } finally {
                stagingDir.deleteRecursively()
            }
        } catch (_: Exception) {
            RestoreResult.Failed("Could not restore backup file.")
        }
    }

    // Pure JVM-testable encryption envelope (Argon2id + AES-256-GCM).
    internal fun encryptArchiveBytes(
        plainPayload: ByteArray,
        passphrase: String,
        memKb: Int = argonMemoryKb,
        iter: Int = argonIterations
    ): ByteArray {
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val key = deriveKey(passphrase, salt, memKb, iter)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            val cipherText = cipher.doFinal(plainPayload)

            val buffer = ByteBuffer.allocate(HEADER_SIZE + cipherText.size)
            buffer.put(MAGIC)
            buffer.put(FORMAT_VERSION)
            buffer.putInt(memKb)
            buffer.putInt(iter)
            buffer.put(salt)
            buffer.put(iv)
            buffer.put(cipherText)
            return buffer.array()
        } finally {
            key.fill(0)
        }
    }

    // Pure JVM-testable decryption envelope; returns null on bad magic, wrong passphrase, or tampering.
    internal fun decryptArchiveBytes(archiveBytes: ByteArray, passphrase: String): ByteArray? = runCatching {
        if (archiveBytes.size <= HEADER_SIZE + 16) return null
        val buffer = ByteBuffer.wrap(archiveBytes)
        val magic = ByteArray(4)
        buffer.get(magic)
        if (!magic.contentEquals(MAGIC)) return null
        val version = buffer.get()
        if (version != FORMAT_VERSION) return null
        val memKb = buffer.int
        val iter = buffer.int
        if (memKb <= 0 || iter <= 0 || memKb > 256 * 1024 || iter > 20) return null
        val salt = ByteArray(16).also { buffer.get(it) }
        val iv = ByteArray(12).also { buffer.get(it) }
        val cipherText = ByteArray(buffer.remaining()).also { buffer.get(it) }

        val key = deriveKey(passphrase, salt, memKb, iter)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            cipher.doFinal(cipherText)
        } finally {
            key.fill(0)
        }
    }.getOrNull()

    private fun deriveKey(passphrase: String, salt: ByteArray, memKb: Int, iter: Int): ByteArray {
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withIterations(iter)
            .withMemoryAsKB(memKb)
            .withParallelism(1)
            .withSalt(salt)
            .build()
        val gen = Argon2BytesGenerator()
        gen.init(params)
        val out = ByteArray(32)
        gen.generateBytes(passphrase.toByteArray(Charsets.UTF_8), out, 0, out.size)
        return out
    }

    private fun buildManifestJson(
        safePrefs: Map<String, String>,
        favourites: List<FavouriteEntity>,
        albums: List<AlbumEntity>,
        albumLinks: List<AlbumMediaEntity>,
        vaultAlbums: List<VaultAlbumEntity>,
        vaultItemsJson: JSONArray,
        includedVault: Boolean
    ): String {
        val root = JSONObject()
        root.put("formatVersion", FORMAT_VERSION.toInt())
        root.put("createdAtMillis", System.currentTimeMillis())
        root.put("includedVault", includedVault)

        val prefsObj = JSONObject()
        safePrefs.forEach { (k, v) -> prefsObj.put(k, v) }
        root.put("preferences", prefsObj)

        val favArray = JSONArray()
        favourites.forEach { f ->
            favArray.put(JSONObject().apply {
                put("mediaId", f.mediaId)
                put("contentUri", f.contentUri)
                put("addedAtMillis", f.addedAtMillis)
            })
        }
        root.put("favourites", favArray)

        val albumsArray = JSONArray()
        albums.forEach { a ->
            albumsArray.put(JSONObject().apply {
                put("id", a.id)
                put("name", a.name)
                put("sortOrder", a.sortOrder)
                put("createdAtMillis", a.createdAtMillis)
            })
        }
        root.put("albums", albumsArray)

        val linksArray = JSONArray()
        albumLinks.forEach { l ->
            linksArray.put(JSONObject().apply {
                put("albumId", l.albumId)
                put("mediaId", l.mediaId)
                put("contentUri", l.contentUri)
                put("addedAtMillis", l.addedAtMillis)
            })
        }
        root.put("albumLinks", linksArray)

        val vaultAlbumsArray = JSONArray()
        vaultAlbums.forEach { va ->
            vaultAlbumsArray.put(JSONObject().apply {
                put("id", va.id)
                put("name", va.name)
                put("createdAtMillis", va.createdAtMillis)
            })
        }
        root.put("vaultAlbums", vaultAlbumsArray)
        root.put("vaultItems", vaultItemsJson)
        return root.toString()
    }

    companion object {
        const val MIN_PASSPHRASE_LENGTH = 8
        const val DEFAULT_FILE_EXTENSION = ".membackup"
        private const val MANIFEST_ENTRY = "manifest.json"
        private val MAGIC = byteArrayOf('M'.code.toByte(), 'E'.code.toByte(), 'M'.code.toByte(), 'B'.code.toByte())
        private const val FORMAT_VERSION: Byte = 1
        // 4 magic + 1 ver + 4 mem + 4 iter + 16 salt + 12 iv = 41 bytes
        private const val HEADER_SIZE = 41
    }
}
