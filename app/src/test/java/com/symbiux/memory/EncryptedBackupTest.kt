package com.symbiux.memory

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.symbiux.memory.data.MemoryRepository
import com.symbiux.memory.data.backup.EncryptedBackupManager
import com.symbiux.memory.data.db.MemoryDatabase
import com.symbiux.memory.data.settings.AppIconOption
import com.symbiux.memory.data.vault.VaultKeyManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Unit tests for Phase 7 Encrypted backup envelope, safe preference allow-list, and AppIconOption.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EncryptedBackupTest {

    private fun makeTestManager(): EncryptedBackupManager {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, MemoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = MemoryRepository(
            dao = db.coreDao(),
            favouriteDao = db.favouriteDao(),
            albumDao = db.albumDao(),
            mediaPlaceDao = db.mediaPlaceDao(),
            trashDao = db.trashDao(),
            vaultDao = db.vaultDao()
        )
        // Fast Argon2id parameters strictly for unit test speed; production uses 32 MiB x 3.
        return EncryptedBackupManager(
            context = context,
            repository = repo,
            argonMemoryKb = 1024,
            argonIterations = 1
        )
    }

    @Test
    fun backupEnvelope_encryptsAndDecryptsRoundTrip() {
        val manager = makeTestManager()
        val payload = """{"albums":["Trips"],"favourites":[1,2,3]}""".toByteArray(Charsets.UTF_8)
        val encrypted = manager.encryptArchiveBytes(payload, "correct horse battery staple")
        assertTrue(encrypted.size > payload.size + 41)

        val decrypted = manager.decryptArchiveBytes(encrypted, "correct horse battery staple")
        assertNotNull(decrypted)
        assertArrayEquals(payload, decrypted)
    }

    @Test
    fun backupEnvelope_rejectsWrongPassphrase() {
        val manager = makeTestManager()
        val payload = "secret-vault-data".toByteArray(Charsets.UTF_8)
        val encrypted = manager.encryptArchiveBytes(payload, "StrongPassphrase!1")
        assertNull(manager.decryptArchiveBytes(encrypted, "WrongPassphrase!2"))
    }

    @Test
    fun backupEnvelope_rejectsTamperedCiphertextAndBadMagic() {
        val manager = makeTestManager()
        val payload = "verified-content".toByteArray(Charsets.UTF_8)
        val encrypted = manager.encryptArchiveBytes(payload, "StrongPassphrase!1")

        // Flip one byte in the ciphertext payload.
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex - 4] = (tampered[tampered.lastIndex - 4].toInt() xor 0xFF).toByte()
        assertNull(manager.decryptArchiveBytes(tampered, "StrongPassphrase!1"))

        // Corrupt magic header.
        val badMagic = encrypted.copyOf()
        badMagic[0] = 'X'.code.toByte()
        assertNull(manager.decryptArchiveBytes(badMagic, "StrongPassphrase!1"))

        // Truncated input.
        assertNull(manager.decryptArchiveBytes(encrypted.copyOf(16), "StrongPassphrase!1"))
    }

    @Test
    fun safePrefAllowList_neverExportsVaultSecretsOrDbCheckNote() {
        val safe = MemoryRepository.BACKUP_SAFE_PREF_KEYS
        assertFalse(safe.contains(VaultKeyManager.KEY_PIN_SALT))
        assertFalse(safe.contains(VaultKeyManager.KEY_PIN_WRAPPED_VMK))
        assertFalse(safe.contains(VaultKeyManager.KEY_REC_SALT))
        assertFalse(safe.contains(VaultKeyManager.KEY_REC_WRAPPED_VMK))
        assertFalse(safe.contains(VaultKeyManager.KEY_LOCKOUT_UNTIL))
        assertFalse(safe.contains(MemoryRepository.KEY_TEST_NOTE))
        assertTrue(safe.contains(MemoryRepository.KEY_THEME_MODE))
        assertTrue(safe.contains(MemoryRepository.KEY_APP_ICON))
    }

    @Test
    fun appIconOption_resolvesKeysAndDefaultsToPhotoStack() {
        assertEquals(AppIconOption.PHOTO_STACK, AppIconOption.fromKey(null))
        assertEquals(AppIconOption.PHOTO_STACK, AppIconOption.fromKey("unknown"))
        assertEquals(AppIconOption.LETTER_M, AppIconOption.fromKey("letter_m"))
        assertEquals(AppIconOption.PRIVATE_LENS, AppIconOption.fromKey("private_lens"))
        assertEquals(AppIconOption.RIBBON_M, AppIconOption.fromKey("ribbon_m"))
    }
}
