package com.symbiux.memory

import com.symbiux.memory.data.security.Sha256Helper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.io.FileOutputStream

// Verifies the streaming SHA-256 helper against known values and multi-chunk files.
class Sha256HelperTest {

    @Test
    fun `empty bytes match standard SHA-256`() {
        val actual = Sha256Helper.digestBytes(ByteArray(0))
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            actual
        )
    }

    @Test
    fun `hello string matches standard SHA-256`() {
        val actual = Sha256Helper.digestBytes("hello".toByteArray(Charsets.UTF_8))
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            actual
        )
    }

    @Test
    fun `multi chunk temp file matches whole byte digest`() {
        val temp = File.createTempFile("memory_sha_test", ".bin")
        try {
            // 192 KB spans three 64 KB streaming chunks.
            val data = ByteArray(192 * 1024) { index -> ((index * 31) and 0xFF).toByte() }
            FileOutputStream(temp).use { it.write(data) }
            assertEquals(Sha256Helper.digestBytes(data), Sha256Helper.digestFile(temp))
        } finally {
            temp.delete()
        }
    }
}
