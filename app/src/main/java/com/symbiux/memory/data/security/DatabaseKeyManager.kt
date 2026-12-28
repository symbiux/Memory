package com.symbiux.memory.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// Result of loading the random 256-bit SQLCipher database key.
sealed interface KeyLoadResult {
    data class Ready(val keyBytes: ByteArray) : KeyLoadResult {
        override fun equals(other: Any?): Boolean =
            other is Ready && keyBytes.contentEquals(other.keyBytes)

        override fun hashCode(): Int = keyBytes.contentHashCode()
    }

    data class Error(val reason: String) : KeyLoadResult
}

// Wraps and unwraps the database key with an AES-256-GCM key stored in hardware/OS Keystore.
interface KeyWrapper {
    fun encrypt(plainBytes: ByteArray): ByteArray
    fun decrypt(blob: ByteArray): ByteArray
}

// Default KeyWrapper backed by Android Keystore. The wrapping key never leaves the Keystore.
class AndroidKeystoreWrapper(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : KeyWrapper {

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun getExistingSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return keyStore.getKey(keyAlias, null) as? SecretKey
            ?: throw IllegalStateException("Android Keystore key is missing.")
    }

    override fun encrypt(plainBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        require(iv.size == GCM_IV_LENGTH_BYTES) { "Unexpected GCM IV length." }
        val ciphertext = cipher.doFinal(plainBytes)
        // Stored layout: [1 byte version][12 bytes IV][ciphertext + 16-byte GCM tag]
        return ByteArray(1 + iv.size + ciphertext.size).apply {
            this[0] = ENVELOPE_VERSION
            System.arraycopy(iv, 0, this, 1, iv.size)
            System.arraycopy(ciphertext, 0, this, 1 + iv.size, ciphertext.size)
        }
    }

    override fun decrypt(blob: ByteArray): ByteArray {
        val minSize = 1 + GCM_IV_LENGTH_BYTES + GCM_TAG_LENGTH_BYTES
        if (blob.size < minSize) {
            throw IllegalStateException("Encrypted key file is damaged or truncated.")
        }
        if (blob[0] != ENVELOPE_VERSION) {
            throw IllegalStateException("Unsupported encrypted key format.")
        }
        val iv = blob.copyOfRange(1, 1 + GCM_IV_LENGTH_BYTES)
        val ciphertext = blob.copyOfRange(1 + GCM_IV_LENGTH_BYTES, blob.size)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        val spec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        cipher.init(Cipher.DECRYPT_MODE, getExistingSecretKey(), spec)
        return cipher.doFinal(ciphertext)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val DEFAULT_KEY_ALIAS = "memory_db_wrap_key_v1"
        private const val ENVELOPE_VERSION: Byte = 1
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val GCM_TAG_LENGTH_BYTES = GCM_TAG_LENGTH_BITS / 8
    }
}

// Manages Memory's random 256-bit SQLCipher database key.
// Never logs key bytes and NEVER silently replaces a key when a database already exists.
class DatabaseKeyManager(
    private val keyFile: File,
    private val databaseFile: File,
    private val wrapper: KeyWrapper = AndroidKeystoreWrapper()
) {
    private val secureRandom = SecureRandom()

    fun loadOrCreateKey(): KeyLoadResult {
        return try {
            when {
                keyFile.exists() -> {
                    val wrapped = keyFile.readBytes()
                    val plainKey = wrapper.decrypt(wrapped)
                    if (plainKey.size != DB_KEY_LENGTH_BYTES) {
                        KeyLoadResult.Error("Stored database key has an unexpected length.")
                    } else {
                        KeyLoadResult.Ready(plainKey)
                    }
                }
                databaseFile.exists() -> {
                    // Refuse to generate a brand-new key if an encrypted database is already on disk.
                    KeyLoadResult.Error(
                        "The database exists, but its key file is missing. Memory did not recreate the database."
                    )
                }
                else -> {
                    val newKey = ByteArray(DB_KEY_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
                    val wrapped = wrapper.encrypt(newKey)
                    writeFileAtomically(keyFile, wrapped)
                    KeyLoadResult.Ready(newKey)
                }
            }
        } catch (e: Exception) {
            // Do not delete keyFile or databaseFile; report a clear, non-sensitive error.
            KeyLoadResult.Error(
                e.message?.takeIf { it.isNotBlank() }
                    ?: "Android Keystore could not unlock the database key."
            )
        }
    }

    private fun writeFileAtomically(target: File, data: ByteArray) {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmp = File(target.parentFile, "${target.name}.tmp")
        FileOutputStream(tmp).use { out ->
            out.write(data)
            out.fd.sync()
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    companion object {
        const val DB_KEY_LENGTH_BYTES = 32 // 256 bits
        const val KEY_FILE_NAME = "memory_db_key.bin"
    }
}
