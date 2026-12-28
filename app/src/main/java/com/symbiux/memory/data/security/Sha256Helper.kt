package com.symbiux.memory.data.security

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

// Computes SHA-256 digests in small chunks so even huge videos use very little memory.
object Sha256Helper {
    private const val BUFFER_BYTES = 64 * 1024 // 64 KB buffer

    fun digestFile(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_BYTES)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHexStringLower()
    }

    fun digestBytes(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHexStringLower()

    fun ByteArray.toHexStringLower(): String {
        val hexChars = CharArray(size * 2)
        val digits = "0123456789abcdef"
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            hexChars[i * 2] = digits[v ushr 4]
            hexChars[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(hexChars)
    }
}
