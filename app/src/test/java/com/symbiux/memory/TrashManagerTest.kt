package com.symbiux.memory

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.symbiux.memory.data.db.MemoryDatabase
import com.symbiux.memory.data.db.TrashItemEntity
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.security.Sha256Helper
import com.symbiux.memory.data.trash.PrepareTrashResult
import com.symbiux.memory.data.trash.TrashManager
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.TimeUnit

// Tests the safe Trash copy/verify/discard/expire/reconcile rules using generated sample files only.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrashManagerTest {

    private lateinit var context: Context
    private lateinit var db: MemoryDatabase
    private lateinit var tempRoot: File
    private lateinit var trashDir: File
    private var fakeClock: Long = 1_700_000_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MemoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tempRoot = java.nio.file.Files.createTempDirectory("memory_trash_test").toFile()
        trashDir = File(tempRoot, "trash").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        db.close()
        tempRoot.deleteRecursively()
    }

    private fun createSampleMedia(name: String, bytes: ByteArray): Pair<File, MediaItem> {
        val file = File(tempRoot, name)
        file.writeBytes(bytes)
        val item = MediaItem(
            id = name.hashCode().toLong(),
            uri = Uri.fromFile(file),
            displayName = name,
            mimeType = "image/jpeg",
            isVideo = false,
            dateMillis = fakeClock,
            sizeBytes = bytes.size.toLong(),
            width = 100,
            height = 100,
            durationMillis = 0L,
            folderName = "Camera",
            relativePath = "DCIM/Camera"
        )
        return file to item
    }

    @Test
    fun `prepare creates verified SHA-256 copy and discard keeps original intact`() = runTest {
        val content = "sample-photo-bytes-12345".repeat(200).toByteArray()
        val (origFile, item) = createSampleMedia("sample1.jpg", content)
        val manager = TrashManager(
            context = context,
            trashDao = db.trashDao(),
            trashDir = trashDir,
            clockMillis = { fakeClock },
            availableSpaceProvider = { Long.MAX_VALUE }
        )

        val result = manager.prepareSafeCopies(listOf(item))
        assertTrue(result is PrepareTrashResult.Ready)
        val staged = (result as PrepareTrashResult.Ready).entries
        assertEquals(1, staged.size)

        val entry = staged.first()
        val copyFile = File(entry.privateFilePath)
        assertTrue(copyFile.exists())
        assertEquals(TrashItemEntity.STATE_VERIFIED, entry.state)
        assertEquals(Sha256Helper.digestBytes(content), entry.sha256)
        assertEquals(Sha256Helper.digestFile(copyFile), entry.sha256)

        // Simulate user refusing/cancelling Android delete prompt.
        manager.discardPendingCopies(staged)
        assertFalse(copyFile.exists())
        assertTrue(origFile.exists())
        assertTrue(db.trashDao().getAllJournalEntries().isEmpty())
    }

    @Test
    fun `insufficient free space aborts cleanly without touching original`() = runTest {
        val (origFile, item) = createSampleMedia("sample_big.jpg", ByteArray(4096))
        val manager = TrashManager(
            context = context,
            trashDao = db.trashDao(),
            trashDir = trashDir,
            clockMillis = { fakeClock },
            availableSpaceProvider = { 1024L } // far below headroom
        )

        val result = manager.prepareSafeCopies(listOf(item))
        assertTrue(result is PrepareTrashResult.NotEnoughSpace)
        assertTrue(origFile.exists())
        assertTrue(trashDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun `60 day expiration purges only expired items`() = runTest {
        val (_, itemA) = createSampleMedia("old.jpg", "old".toByteArray())
        val (_, itemB) = createSampleMedia("recent.jpg", "recent".toByteArray())
        val manager = TrashManager(
            context = context,
            trashDao = db.trashDao(),
            trashDir = trashDir,
            clockMillis = { fakeClock },
            availableSpaceProvider = { Long.MAX_VALUE }
        )

        val stagedA = (manager.prepareSafeCopies(listOf(itemA)) as PrepareTrashResult.Ready).entries
        manager.markDeleteApproved(stagedA)

        // Advance 30 days and trash itemB.
        fakeClock += TimeUnit.DAYS.toMillis(30)
        val stagedB = (manager.prepareSafeCopies(listOf(itemB)) as PrepareTrashResult.Ready).entries
        manager.markDeleteApproved(stagedB)

        // Advance another 31 days (itemA is 61 days old, itemB is 31 days old).
        fakeClock += TimeUnit.DAYS.toMillis(31)
        val purged = manager.purgeExpired()
        assertEquals(1, purged)
        val remaining = db.trashDao().getActiveTrash()
        assertEquals(1, remaining.size)
        assertEquals("recent.jpg", remaining.first().displayName)
        assertEquals(29, TrashManager.daysRemaining(remaining.first().expiresAtMillis, fakeClock))
    }

    @Test
    fun `startup reconciliation cleans stuck COPYING entries safely`() = runTest {
        val stuckFile = File(trashDir, "stuck.bin").apply { writeText("partial") }
        db.trashDao().upsert(
            TrashItemEntity(
                id = "stuck",
                originalMediaId = 1L,
                originalUri = "content://media/1",
                privateFilePath = stuckFile.absolutePath,
                displayName = "stuck.jpg",
                mimeType = "image/jpeg",
                isVideo = false,
                dateMillis = fakeClock,
                sizeBytes = 7L,
                width = 1,
                height = 1,
                durationMillis = 0L,
                relativePath = "DCIM/Camera",
                sha256 = "",
                state = TrashItemEntity.STATE_COPYING,
                trashedAtMillis = 0L,
                expiresAtMillis = 0L
            )
        )
        val manager = TrashManager(
            context = context,
            trashDao = db.trashDao(),
            trashDir = trashDir,
            clockMillis = { fakeClock }
        )
        manager.reconcileOnStartup()
        assertFalse(stuckFile.exists())
        assertTrue(db.trashDao().getAllJournalEntries().isEmpty())
    }
}
