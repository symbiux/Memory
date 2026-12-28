package com.symbiux.memory

import android.net.Uri
import com.symbiux.memory.data.albums.AlbumClassifier
import com.symbiux.memory.data.albums.AutoAlbumType
import com.symbiux.memory.data.media.MediaDateGrouper
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.media.formatSelectionSummary
import com.symbiux.memory.data.places.PlacesLookup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlacesAndAlbumsTest {

    @Test
    fun `offline GeoNames lookup resolves nearest city and falls back to No location`() {
        val sampleTsv = """
            # comment line
            Pune	18.5204	73.8567
            Mumbai	19.0760	72.8777
            London	51.5074	-0.1278
        """.trimIndent()
        val cities = PlacesLookup.parseCities(sampleTsv)
        assertEquals(3, cities.size)
        // Near Pune
        assertEquals("Pune", PlacesLookup.nearestCity(18.53, 73.86, cities))
        // Near Mumbai
        assertEquals("Mumbai", PlacesLookup.nearestCity(19.10, 72.88, cities))
        // Middle of ocean -> No location
        assertEquals(MediaDateGrouper.UNKNOWN_PLACE, PlacesLookup.nearestCity(0.0, 0.0, cities))
    }

    @Test
    fun `automatic albums classify Camera, Screenshots, WhatsApp, Downloads, Large videos, and Places`() {
        val items = listOf(
            MediaItem(1L, Uri.EMPTY, "IMG_1.jpg", "image/jpeg", false, 100L, 2_000_000L, 1000, 1000, 0L, "Camera", "DCIM/Camera"),
            MediaItem(2L, Uri.EMPTY, "Screenshot_1.png", "image/png", false, 100L, 500_000L, 1000, 1000, 0L, "Screenshots", "Pictures/Screenshots"),
            MediaItem(3L, Uri.EMPTY, "WA_1.jpg", "image/jpeg", false, 100L, 400_000L, 1000, 1000, 0L, "WhatsApp Images", "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images"),
            MediaItem(4L, Uri.EMPTY, "clip.mp4", "video/mp4", true, 100L, 65L * 1024L * 1024L, 1920, 1080, 30_000L, "Download", "Download")
        )
        val places = mapOf(1L to "Pune", 3L to "Alibag", 2L to "No location")
        val albums = AlbumClassifier.classifyAutoAlbums(items, places).associateBy { it.type }

        assertEquals(1, albums[AutoAlbumType.CAMERA]?.items?.size)
        assertEquals(1, albums[AutoAlbumType.SCREENSHOTS]?.items?.size)
        assertEquals(1, albums[AutoAlbumType.WHATSAPP]?.items?.size)
        assertEquals(1, albums[AutoAlbumType.DOWNLOADS]?.items?.size)
        assertEquals(1, albums[AutoAlbumType.LARGE_VIDEOS]?.items?.size)
        assertEquals(2, albums[AutoAlbumType.PLACES]?.cityCount)
        assertEquals(2, albums[AutoAlbumType.PLACES]?.items?.size)
        assertTrue(formatSelectionSummary(listOf(items[0])).startsWith("1 photo,"))
    }
}
