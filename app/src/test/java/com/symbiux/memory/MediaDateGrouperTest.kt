package com.symbiux.memory

import android.net.Uri
import com.symbiux.memory.data.media.GalleryRow
import com.symbiux.memory.data.media.MediaDateGrouper
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.media.formatDuration
import com.symbiux.memory.data.media.formatFileSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MediaDateGrouperTest {

    private fun fakeItem(id: Long, date: LocalDate, isVideo: Boolean = false): MediaItem {
        val millis = date.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli() + 12_000L
        return MediaItem(
            id = id,
            uri = Uri.parse("content://media/external/images/media/$id"),
            displayName = if (isVideo) "VID_$id.mp4" else "IMG_$id.jpg",
            mimeType = if (isVideo) "video/mp4" else "image/jpeg",
            isVideo = isVideo,
            dateMillis = millis,
            sizeBytes = 1024L,
            width = 1080,
            height = 1920,
            durationMillis = if (isVideo) 65_000L else 0L,
            folderName = "Camera"
        )
    }

    @Test
    fun `groups media items by Today, Yesterday, and older dates`() {
        val today = LocalDate.of(2026, 12, 28)
        val items = listOf(
            fakeItem(1, today),
            fakeItem(2, today.minusDays(1)),
            fakeItem(3, LocalDate.of(2025, 5, 10))
        )

        val rows = MediaDateGrouper.groupByDayMonthYear(
            items = items,
            today = today,
            zoneId = ZoneId.of("UTC"),
            todayLabel = "Today",
            yesterdayLabel = "Yesterday"
        )

        val headers = rows.filterIsInstance<GalleryRow.Header>()
        assertEquals(3, headers.size)
        assertEquals("Today", headers[0].title)
        assertEquals("Yesterday", headers[1].title)
        assertTrue(headers[2].title.contains("2025"))
    }

    @Test
    fun `formats durations and file sizes cleanly`() {
        assertEquals("0:42", formatDuration(42_000L))
        assertEquals("1:05:18", formatDuration(3_918_000L))
        assertEquals("500 B", formatFileSize(500L))
        assertEquals("1.5 MB", formatFileSize((1.5 * 1024 * 1024).toLong()))
    }
}
