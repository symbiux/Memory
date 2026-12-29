package com.symbiux.memory

import com.symbiux.memory.data.share.ShareCrypto
import com.symbiux.memory.data.share.SharePairingSession
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.security.SecureRandom

// Verifies Phase 3 QR pairing expiry/parsing and AES-256-GCM chunked file encryption & tamper rejection.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShareCryptoAndPairingTest {

    @Test
    fun pairingSessionRoundTripsValidQrPayloadAndRejectsExpired() {
        val now = 1_750_000_000_000L
        val session = SharePairingSession.createNew(deviceName = "Pixel 9", nowMillis = now)
        val qr = session.toQrPayload()

        val parsed = SharePairingSession.parseQrPayload(qr, nowMillis = now + 30_000L)
        assertNotNull(parsed)
        assertEquals(session.token, parsed!!.token)
        assertEquals(session.deviceName, parsed.deviceName)
        assertEquals(session.visualCode, parsed.visualCode)
        assertArrayEquals(session.keyBytes, parsed.keyBytes)

        // Past the 2-minute window the pairing QR must be rejected.
        assertNull(SharePairingSession.parseQrPayload(qr, nowMillis = now + SharePairingSession.EXPIRY_MILLIS + 1L))

        // Malformed QR strings must be rejected safely.
        assertNull(SharePairingSession.parseQrPayload("https://example.com/not-memory", nowMillis = now))
        assertNull(SharePairingSession.parseQrPayload("memory-share://pair/v1?id=bad&key=abc&code=1234&exp=${now + 60_000}", nowMillis = now))
    }

    @Test
    fun encryptAndDecryptMultiChunkFileMatchesBytesAndSha256() {
        val dir = Files.createTempDirectory("memory_share_crypto_test").toFile()
        try {
            val plainFile = dir.resolve("sample.bin")
            val encFile = dir.resolve("sample.enc")
            val decFile = dir.resolve("sample_out.bin")

            // 180 KB spans 3 full/partial 64 KB AES-GCM chunks.
            val original = ByteArray(180 * 1024).also { SecureRandom().nextBytes(it) }
            plainFile.writeBytes(original)

            val session = SharePairingSession.createNew()
            val encResult = ShareCrypto.encryptFile(plainFile, encFile, session.keyBytes)
            assertEquals(original.size.toLong(), encResult.plainBytes)
            assertTrue(encFile.length() > original.size)

            val decResult = ShareCrypto.decryptFile(encFile, decFile, session.keyBytes, expectedSha256 = encResult.plainSha256)
            assertEquals(encResult.plainSha256, decResult.plainSha256)
            assertArrayEquals(original, decFile.readBytes())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun wrongKeyOrTamperedByteIsRejected() {
        val sessionA = SharePairingSession.createNew()
        val sessionB = SharePairingSession.createNew()
        val payload = "Private memory test payload".toByteArray(Charsets.UTF_8)

        val encOut = ByteArrayOutputStream()
        ShareCrypto.encryptStream(payload.inputStream(), encOut, sessionA.keyBytes)
        val encrypted = encOut.toByteArray()

        // Wrong key must throw SecurityException / AEADBadTagException.
        try {
            ShareCrypto.decryptStream(encrypted.inputStream(), ByteArrayOutputStream(), sessionB.keyBytes)
            fail("Expected failure when decrypting with a different key")
        } catch (_: Exception) {
            // Expected
        }

        // Flipping one ciphertext byte must fail GCM authentication.
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex - 4] = (tampered[tampered.lastIndex - 4].toInt() xor 0xFF).toByte()
        try {
            ShareCrypto.decryptStream(tampered.inputStream(), ByteArrayOutputStream(), sessionA.keyBytes)
            fail("Expected failure when decrypting tampered ciphertext")
        } catch (_: Exception) {
            // Expected
        }
    }

    @Test
    fun encryptAndDecryptManifestUtf8RoundTrips() {
        val session = SharePairingSession.createNew()
        val manifest = """{"type":"manifest","items":[{"i":0,"n":"photo.jpg"}]}"""
        val cipher = ShareCrypto.encryptUtf8(manifest, session.keyBytes)
        val decoded = ShareCrypto.decryptUtf8(cipher, session.keyBytes)
        assertEquals(manifest, decoded)
    }
}
