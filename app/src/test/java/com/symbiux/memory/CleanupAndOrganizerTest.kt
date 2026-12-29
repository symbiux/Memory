package com.symbiux.memory

import android.net.Uri
import com.symbiux.memory.data.cleanup.CleanupGroupKind
import com.symbiux.memory.data.cleanup.CleanupScanner
import com.symbiux.memory.data.cleanup.NewPhotosOrganizer
import com.symbiux.memory.data.cleanup.PoorPhotoReason
import com.symbiux.memory.data.media.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CleanupAndOrganizerTest {

    private fun fakeItem(
        id: Long,
        folder: String = "Camera",
        isVideo: Boolean = false,
        sizeBytes: Long = 2_000_000L,
        width: Int = 1920,
        height: Int = 1080,
        dateMillis: Long = 1_735_400_000_000L
    ): MediaItem = MediaItem(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = if (isVideo) "VID_$id.mp4" else "IMG_$id.jpg",
        mimeType = if (isVideo) "video/mp4" else "image/jpeg",
        isVideo = isVideo,
        dateMillis = dateMillis,
        sizeBytes = sizeBytes,
        width = width,
        height = height,
        durationMillis = if (isVideo) 12_000L else 0L,
        folderName = folder,
        relativePath = if (folder == "Camera") "DCIM/Camera/" else "Pictures/$folder/"
    )

    @Test
    fun `exact duplicate grouping keeps highest priority Camera copy and marks rest for review`() {
        val whatsappCopy = fakeItem(1L, folder = "WhatsApp", width = 1080, height = 1080)
        val cameraOriginal = fakeItem(2L, folder = "Camera", width = 1920, height = 1080)
        val downloadCopy = fakeItem(3L, folder = "Downloads", width = 1920, height = 1080)
        val uniqueItem = fakeItem(4L, folder = "Camera")

        val hashes = mapOf(
            1L to "aaa111",
            2L to "aaa111",
            3L to "aaa111",
            4L to "bbb222"
        )

        val groups = CleanupScanner.buildExactGroups(
            listOf(whatsappCopy, cameraOriginal, downloadCopy, uniqueItem),
            hashes
        )
        assertEquals(1, groups.size)
        val group = groups.first()
        assertEquals(CleanupGroupKind.EXACT_PHOTOS, group.kind)
        assertEquals(2L, group.keepItemId)
        assertEquals(setOf(1L, 3L), group.defaultDeleteIds)
    }

    @Test
    fun `similar shots group by dHash distance and never pre-select for deletion`() {
        val baseTime = 1_735_400_000_000L
        val a = fakeItem(10L, dateMillis = baseTime, width = 1280, height = 960)
        val b = fakeItem(11L, dateMillis = baseTime + 60_000L, width = 1920, height = 1440)
        val far = fakeItem(12L, dateMillis = baseTime + 120_000L)

        val dHashes = mapOf(
            10L to 0b10101010L,
            11L to 0b10101011L, // Hamming distance 1
            12L to 0x7FFF_FFFF_FFFF_0000L
        )
        val groups = CleanupScanner.buildSimilarGroups(
            items = listOf(a, b, far),
            dHashById = dHashes,
            alreadyExactIds = emptySet(),
            sharpnessById = mapOf(10L to 120.0, 11L to 220.0)
        )
        assertEquals(1, groups.size)
        assertEquals(CleanupGroupKind.SIMILAR_SHOTS, groups.first().kind)
        assertEquals(11L, groups.first().keepItemId)
        assertTrue(groups.first().defaultDeleteIds.isEmpty())
    }

    @Test
    fun `quality metrics distinguish blurry, dark, overexposed, and sharp images`() {
        val flat = IntArray(8 * 8) { 120 }
        assertEquals(0.0, CleanupScanner.computeLaplacianVariance(flat, 8, 8), 0.001)
        assertEquals(PoorPhotoReason.BLURRY, CleanupScanner.classifyPoorReason(sharpness = 20.0, avgBrightness = 120.0))
        assertEquals(PoorPhotoReason.TOO_DARK, CleanupScanner.classifyPoorReason(sharpness = 200.0, avgBrightness = 12.0))
        assertEquals(PoorPhotoReason.OVEREXPOSED, CleanupScanner.classifyPoorReason(sharpness = 200.0, avgBrightness = 248.0))
        assertNull(CleanupScanner.classifyPoorReason(sharpness = 180.0, avgBrightness = 128.0))
    }

    @Test
    fun `dHash computes deterministic 64-bit gradient signature`() {
        val leftBright = IntArray(72) { idx ->
            val col = idx % 9
            255 - col * 20
        }
        val hash = CleanupScanner.computeDHashFrom9x8(leftBright)
        assertEquals(-1L, hash) // All 64 left > right comparisons are true.
    }

    @Test
    fun `new photos organizer clusters evening celebration, respects organized and dismissed items`() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val eveningBase = cal.timeInMillis
        val eventItems = (1L..9L).map { idx ->
            fakeItem(id = idx, folder = "Camera", dateMillis = eveningBase + idx * 5 * 60_000L)
        }
        val places = eventItems.associate { it.id to "Pune" }

        val suggestions = NewPhotosOrganizer.buildSuggestions(
            items = eventItems,
            placeNames = places,
            alreadyOrganizedIds = emptySet(),
            dismissedFingerprints = emptySet()
        )
        assertEquals(1, suggestions.size)
        val first = suggestions.first()
        assertEquals("Looks like a celebration", first.suggestedTitle)
        assertTrue(first.chips.contains("Wedding"))
        assertTrue(first.timePlaceSummary.contains("Pune"))

        // Dismissing hides the event suggestion cleanly.
        val afterDismiss = NewPhotosOrganizer.buildSuggestions(
            items = eventItems,
            placeNames = places,
            alreadyOrganizedIds = emptySet(),
            dismissedFingerprints = setOf(first.fingerprint)
        )
        assertTrue(afterDismiss.isEmpty())

        // Adding all items to an album also clears the suggestion.
        val afterOrganized = NewPhotosOrganizer.buildSuggestions(
            items = eventItems,
            placeNames = places,
            alreadyOrganizedIds = eventItems.map { it.id }.toSet(),
            dismissedFingerprints = emptySet()
        )
        assertTrue(afterOrganized.isEmpty())
    }
}
