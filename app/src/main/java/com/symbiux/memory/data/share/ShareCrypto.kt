package com.symbiux.memory.data.share

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

// Standard JCA AES-256-GCM chunked file encryption for offline sharing.
// Format:
//   [4 bytes magic "MEM1"]
//   [8 bytes random nonce prefix]
//   Repeated chunks:
//     [4 bytes ciphertext length]
//     [1 byte isFinal flag: 0 or 1]
//     [ciphertext + 16-byte GCM tag]
// Each chunk derives a unique 12-byte IV (prefix + 4-byte chunk index) and binds
// the magic header, index, and isFinal flag as AAD so tampering or truncation fails.
object ShareCrypto {
    private val MAGIC = byteArrayOf('M'.code.toByte(), 'E'.code.toByte(), 'M'.code.toByte(), '1'.code.toByte())
    private const val NONCE_PREFIX_SIZE = 8
    private const val GCM_TAG_BITS = 128
    private const val CHUNK_SIZE = 64 * 1024 // 64 KB keeps memory flat even for huge videos
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private val secureRandom = SecureRandom()

    data class EncryptedResult(
        val plainBytes: Long,
        val plainSha256: String
    )

    data class DecryptedResult(
        val plainBytes: Long,
        val plainSha256: String
    )

    fun encryptStream(
        input: InputStream,
        output: OutputStream,
        keyBytes: ByteArray
    ): EncryptedResult {
        require(keyBytes.size == SharePairingSession.KEY_LENGTH_BYTES) { "AES-256 key required" }
        val secretKey = SecretKeySpec(keyBytes, "AES")
        val noncePrefix = ByteArray(NONCE_PREFIX_SIZE).also { secureRandom.nextBytes(it) }
        val md = MessageDigest.getInstance("SHA-256")
        val dataOut = DataOutputStream(output)

        dataOut.write(MAGIC)
        dataOut.write(noncePrefix)

        val readBuf = ByteArray(CHUNK_SIZE)
        var chunkIndex = 0
        var totalBytes = 0L

        // Read one byte ahead safely by keeping a pending buffer so we can tag the true last chunk.
        var currentLen = readFullyUpTo(input, readBuf)
        while (true) {
            val nextBuf = ByteArray(CHUNK_SIZE)
            val nextLen = if (currentLen == CHUNK_SIZE) readFullyUpTo(input, nextBuf) else 0
            val isFinal = nextLen == 0

            val chunkPlain = if (currentLen == 0) ByteArray(0) else readBuf.copyOf(currentLen)
            if (chunkPlain.isNotEmpty()) {
                md.update(chunkPlain)
                totalBytes += chunkPlain.size
            }

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.ENCRYPT_MODE,
                secretKey,
                GCMParameterSpec(GCM_TAG_BITS, buildIv(noncePrefix, chunkIndex))
            )
            cipher.updateAAD(buildAad(chunkIndex, isFinal))
            val encrypted = cipher.doFinal(chunkPlain)

            dataOut.writeInt(encrypted.size)
            dataOut.writeByte(if (isFinal) 1 else 0)
            dataOut.write(encrypted)

            if (isFinal) break
            System.arraycopy(nextBuf, 0, readBuf, 0, nextLen)
            currentLen = nextLen
            chunkIndex++
        }

        dataOut.flush()
        return EncryptedResult(
            plainBytes = totalBytes,
            plainSha256 = md.digest().toHexLower()
        )
    }

    fun decryptStream(
        input: InputStream,
        output: OutputStream,
        keyBytes: ByteArray
    ): DecryptedResult {
        require(keyBytes.size == SharePairingSession.KEY_LENGTH_BYTES) { "AES-256 key required" }
        val secretKey = SecretKeySpec(keyBytes, "AES")
        val dataIn = DataInputStream(input)
        val md = MessageDigest.getInstance("SHA-256")

        val magic = ByteArray(MAGIC.size)
        dataIn.readFully(magic)
        if (!magic.contentEquals(MAGIC)) {
            throw SecurityException("Invalid encrypted share header")
        }

        val noncePrefix = ByteArray(NONCE_PREFIX_SIZE)
        dataIn.readFully(noncePrefix)

        var chunkIndex = 0
        var totalBytes = 0L
        var sawFinal = false

        while (!sawFinal) {
            val cipherLen = dataIn.readInt()
            if (cipherLen < 16 || cipherLen > CHUNK_SIZE + 1024) {
                throw SecurityException("Invalid encrypted chunk size")
            }
            val finalByte = dataIn.readUnsignedByte()
            val isFinal = when (finalByte) {
                0 -> false
                1 -> true
                else -> throw SecurityException("Invalid chunk marker")
            }
            val cipherBytes = ByteArray(cipherLen)
            dataIn.readFully(cipherBytes)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                secretKey,
                GCMParameterSpec(GCM_TAG_BITS, buildIv(noncePrefix, chunkIndex))
            )
            cipher.updateAAD(buildAad(chunkIndex, isFinal))
            val plain = cipher.doFinal(cipherBytes)
            if (plain.isNotEmpty()) {
                output.write(plain)
                md.update(plain)
                totalBytes += plain.size
            }
            sawFinal = isFinal
            chunkIndex++
        }

        // Reject trailing unexpected bytes after the final authenticated chunk.
        if (dataIn.read() != -1) {
            throw SecurityException("Unexpected trailing data after encrypted stream")
        }

        output.flush()
        return DecryptedResult(
            plainBytes = totalBytes,
            plainSha256 = md.digest().toHexLower()
        )
    }

    fun encryptFile(source: File, destination: File, keyBytes: ByteArray): EncryptedResult {
        FileInputStream(source).use { input ->
            FileOutputStream(destination).use { output ->
                val result = encryptStream(input, output, keyBytes)
                output.fd.sync()
                return result
            }
        }
    }

    fun decryptFile(
        source: File,
        destination: File,
        keyBytes: ByteArray,
        expectedSha256: String? = null
    ): DecryptedResult {
        val result = FileInputStream(source).use { input ->
            FileOutputStream(destination).use { output ->
                val dec = decryptStream(input, output, keyBytes)
                output.fd.sync()
                dec
            }
        }
        if (expectedSha256 != null && !result.plainSha256.equals(expectedSha256, ignoreCase = true)) {
            destination.delete()
            throw SecurityException("Decrypted file SHA-256 mismatch")
        }
        return result
    }

    fun encryptUtf8(plainText: String, keyBytes: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        encryptStream(plainText.toByteArray(Charsets.UTF_8).inputStream(), out, keyBytes)
        return out.toByteArray()
    }

    fun decryptUtf8(cipherBytes: ByteArray, keyBytes: ByteArray): String {
        val out = java.io.ByteArrayOutputStream()
        decryptStream(cipherBytes.inputStream(), out, keyBytes)
        return out.toByteArray().toString(Charsets.UTF_8)
    }

    private fun buildIv(prefix: ByteArray, chunkIndex: Int): ByteArray =
        ByteBuffer.allocate(NONCE_PREFIX_SIZE + 4)
            .put(prefix)
            .putInt(chunkIndex)
            .array()

    private fun buildAad(chunkIndex: Int, isFinal: Boolean): ByteArray =
        ByteBuffer.allocate(MAGIC.size + 4 + 1)
            .put(MAGIC)
            .putInt(chunkIndex)
            .put(if (isFinal) 1.toByte() else 0.toByte())
            .array()

    private fun readFullyUpTo(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read <= 0) break
            total += read
        }
        return total
    }

    private fun ByteArray.toHexLower(): String {
        val hex = CharArray(size * 2)
        val digits = "0123456789abcdef"
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            hex[i * 2] = digits[v ushr 4]
            hex[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(hex)
    }
}
