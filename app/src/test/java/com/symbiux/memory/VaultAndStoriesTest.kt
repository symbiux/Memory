package com.symbiux.memory

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.symbiux.memory.data.albums.EventStoriesGenerator
import com.symbiux.memory.data.db.MemoryDatabase
import com.symbiux.memory.data.db.VaultItemEntity
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.security.Sha256Helper
import com.symbiux.memory.data.share.ShareCrypto
import com.symbiux.memory.data.vault.VaultKeyManager
import com.symbiux.memory.data.vault.VaultManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset

// Tests offline EventStoriesGenerator, Argon2id VaultKeyManager (PIN, lockout, recovery code),
// and VaultManager reconciliation + decrypt-to-preview safety.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VaultAndStoriesTest {

    private fun sampleItem(
        id: Long,
        date: LocalDate,
        isVideo: Boolean = false
    ) = MediaItem(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = "sample_$id.${if (isVideo) "mp4" else "jpg"}",
        mimeType = if (isVideo) "video/mp4" else "image/jpeg",
        isVideo = isVideo,
        dateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        sizeBytes = 1024L,
        width = 800,
        height = 600,
        durationMillis = if (isVideo) 5000L else 0L,
        relativePath = "DCIM/Camera",
        folderName = "Camera"
    )

    @Test
    fun `event stories groups trips, date bursts, and video highlights offline`() {
        val items = listOf(
            sampleItem(1, LocalDate.of(2026, 5, 10)),
            sampleItem(2, LocalDate.of(2026, 5, 10)),
            sampleItem(3, LocalDate.of(2026, 5, 11)),
            sampleItem(4, LocalDate.of(2026, 6, 14)),
            sampleItem(5, LocalDate.of(2026, 6, 14)),
            sampleItem(6, LocalDate.of(2026, 6, 14)),
            sampleItem(7, LocalDate.of(2026, 7, 1), isVideo = true),
            sampleItem(8, LocalDate.of(2026, 7, 2), isVideo = true)
        )
        val places = mapOf(1L to "Goa", 2L to "Goa", 3L to "Goa")
        val stories = EventStoriesGenerator.generateStories(items, places, zoneId = ZoneOffset.UTC)

        assertTrue(stories.any { it.title == "Trip to Goa" && it.items.size == 3 })
        assertTrue(stories.any { it.id == "event_2026-06-14" && it.items.size == 3 })
        assertTrue(stories.any { it.id == "video_highlights" && it.items.size == 2 })
    }

    @Test
    fun `vault key manager Argon2id setup, unlock, recovery code, and 5-try lockout`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MemoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            // Fast test Argon2id parameters so Robolectric stays snappy while testing real Argon2id logic.
            val km = VaultKeyManager(db.coreDao(), memoryKb = 4096, iterations = 1)
            assertFalse(km.isConfigured())

            val setup = km.setupVault("123456")
            assertTrue(km.isConfigured())
            assertEquals(32, setup.masterKeyBytes.size)
            assertTrue(setup.recoveryCode.matches(Regex("^[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$")))

            val unlocked = km.unlockWithPin("123456")
            assertTrue(unlocked is VaultKeyManager.UnlockResult.Success)
            assertArrayEquals(setup.masterKeyBytes, (unlocked as VaultKeyManager.UnlockResult.Success).masterKeyBytes)

            // 5 wrong PIN attempts trigger lockout.
            var lastResult: VaultKeyManager.UnlockResult? = null
            repeat(5) {
                lastResult = km.unlockWithPin("000000", nowMillis = 10_000L)
            }
            assertTrue(lastResult is VaultKeyManager.UnlockResult.LockedOut)
            assertTrue(km.remainingLockoutSeconds(nowMillis = 10_000L) >= 29)

            // After lockout expires, recovery code still unlocks the exact same master key.
            val recUnlocked = km.unlockWithRecoveryCode(setup.recoveryCode, nowMillis = 60_000L)
            assertTrue(recUnlocked is VaultKeyManager.UnlockResult.Success)
            assertArrayEquals(setup.masterKeyBytes, (recUnlocked as VaultKeyManager.UnlockResult.Success).masterKeyBytes)
        } finally {
            db.close()
        }
    }

    @Test
    fun `vault manager decrypts verified copy and reconciles interrupted copying rows`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MemoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val vaultDir = File(context.cacheDir, "vault_unit_test").apply {
            deleteRecursively()
            mkdirs()
        }
        try {
            val manager = VaultManager(context, db.vaultDao(), vaultDir)
            val key = ByteArray(32) { (it * 7 + 3).toByte() }
            val plain = ByteArray(2048) { (it % 251).toByte() }
            val expectedSha = Sha256Helper.digestBytes(plain)

            val encFile = File(vaultDir, "locked1.menc")
            File.createTempFile("plain", ".jpg", vaultDir).apply {
                writeBytes(plain)
                ShareCrypto.encryptFile(this, encFile, key)
                delete()
            }
            val lockedEntry = VaultItemEntity(
                id = "locked1",
                vaultAlbumId = null,
                originalMediaId = 10L,
                originalUri = "content://media/10",
                encryptedFilePath = encFile.absolutePath,
                displayName = "sample.jpg",
                mimeType = "image/jpeg",
                isVideo = false,
                dateMillis = 1000L,
                sizeBytes = plain.size.toLong(),
                width = 100,
                height = 100,
                durationMillis = 0L,
                relativePath = "DCIM/Camera",
                plainSha256 = expectedSha,
                state = VaultItemEntity.STATE_LOCKED,
                addedAtMillis = 1000L
            )
            db.vaultDao().upsertItem(lockedEntry)

            val preview = manager.decryptToTempFile(lockedEntry, key)
            assertTrue(preview != null && preview.exists())
            assertArrayEquals(plain, preview!!.readBytes())

            // Interrupted COPYING row must be discarded on startup reconciliation.
            val staleFile = File(vaultDir, "stale.menc").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            db.vaultDao().upsertItem(
                lockedEntry.copy(
                    id = "stale",
                    encryptedFilePath = staleFile.absolutePath,
                    state = VaultItemEntity.STATE_COPYING
                )
            )
            manager.reconcileOnStartup()

            assertFalse(staleFile.exists())
            assertTrue(db.vaultDao().getLockedItems().any { it.id == "locked1" })
            assertFalse(db.vaultDao().getAllJournalEntries().any { it.id == "stale" })
        } finally {
            db.close()
            vaultDir.deleteRecursively()
        }
    }
}
