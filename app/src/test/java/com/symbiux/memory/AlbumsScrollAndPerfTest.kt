package com.symbiux.memory

import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.symbiux.memory.data.albums.AutoAlbumSummary
import com.symbiux.memory.data.albums.AutoAlbumType
import com.symbiux.memory.data.albums.EventStory
import com.symbiux.memory.data.albums.FolderSummary
import com.symbiux.memory.data.db.AlbumEntity
import com.symbiux.memory.data.media.GalleryRow
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.ui.components.SectionScrollMarker
import com.symbiux.memory.ui.components.applyScrollThrottle
import com.symbiux.memory.ui.components.buildDateScrollMarkers
import com.symbiux.memory.ui.components.findNearestScrollMarkerLabel
import com.symbiux.memory.ui.screens.AlbumDetailScreen
import com.symbiux.memory.ui.screens.AlbumsScreen
import com.symbiux.memory.ui.theme.MemoryTheme
import com.symbiux.memory.ui.theme.ThemeMode
import com.symbiux.memory.ui.theme.TileCornerStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class AlbumsScrollAndPerfTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleItem(id: Long, dateMillis: Long = 1_700_000_000_000L + id * 86_400_000L): MediaItem =
        MediaItem(
            id = id,
            uri = Uri.parse("content://media/external/images/media/$id"),
            displayName = "photo_$id.jpg",
            mimeType = "image/jpeg",
            isVideo = false,
            dateMillis = dateMillis,
            sizeBytes = 2048L,
            width = 800,
            height = 600,
            durationMillis = 0L,
            relativePath = "DCIM/Camera",
            folderName = "Camera"
        )

    @Test
    fun `findNearestScrollMarkerLabel handles empty, exact, between, and past-end indices`() {
        assertEquals("", findNearestScrollMarkerLabel(emptyList(), 0))
        val markers = listOf(
            SectionScrollMarker(0, "Stories"),
            SectionScrollMarker(4, "Sorted for you"),
            SectionScrollMarker(8, "Device folders"),
            SectionScrollMarker(14, "My albums"),
            SectionScrollMarker(20, "Trash")
        )
        assertEquals("Stories", findNearestScrollMarkerLabel(markers, -5))
        assertEquals("Stories", findNearestScrollMarkerLabel(markers, 0))
        assertEquals("Stories", findNearestScrollMarkerLabel(markers, 3))
        assertEquals("Sorted for you", findNearestScrollMarkerLabel(markers, 4))
        assertEquals("Device folders", findNearestScrollMarkerLabel(markers, 11))
        assertEquals("My albums", findNearestScrollMarkerLabel(markers, 14))
        assertEquals("Trash", findNearestScrollMarkerLabel(markers, 999))
    }

    @Test
    fun `buildDateScrollMarkers maps only dated headers`() {
        val item1 = sampleItem(1)
        val item2 = sampleItem(2)
        val rows = listOf(
            GalleryRow.Header(id = "h1", title = "Today", localDate = LocalDate.of(2026, 12, 3)),
            GalleryRow.Item(media = item1, globalIndex = 0),
            GalleryRow.Header(id = "h2", title = "Unknown", localDate = null),
            GalleryRow.Header(id = "h3", title = "Yesterday", localDate = LocalDate.of(2026, 11, 28)),
            GalleryRow.Item(media = item2, globalIndex = 1)
        )
        val markers = buildDateScrollMarkers(rows)
        assertEquals(2, markers.size)
        assertEquals(0, markers[0].rowIndex)
        assertEquals(3, markers[1].rowIndex)
    }

    @Test
    fun `applyScrollThrottle disables cold disk cache while keeping memory cache enabled`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val throttled = ImageRequest.Builder(context)
            .data("content://media/external/images/media/1")
            .applyScrollThrottle(true)
            .build()
        assertEquals(CachePolicy.ENABLED, throttled.memoryCachePolicy)
        assertEquals(CachePolicy.DISABLED, throttled.diskCachePolicy)
        assertEquals(CachePolicy.DISABLED, throttled.networkCachePolicy)

        val normal = ImageRequest.Builder(context)
            .data("content://media/external/images/media/1")
            .applyScrollThrottle(false)
            .build()
        assertEquals(CachePolicy.ENABLED, normal.memoryCachePolicy)
        assertEquals(CachePolicy.ENABLED, normal.diskCachePolicy)
    }

    @Test
    fun `albums screen renders section scrollbar and supports custom album multi-select`() {
        var selectedAlbums: Set<Long> = setOf(10L)
        val customAlbums = listOf(
            AlbumEntity(id = 10L, name = "Trips", sortOrder = 0, createdAtMillis = 100L),
            AlbumEntity(id = 11L, name = "Family", sortOrder = 1, createdAtMillis = 200L),
            AlbumEntity(id = 12L, name = "Work", sortOrder = 2, createdAtMillis = 300L)
        )
        val cover = sampleItem(1)
        val folders = (1..6).map { i ->
            FolderSummary(
                folderKey = "vol:DCIM/Folder$i",
                displayName = "Folder$i",
                relativePath = "DCIM/Folder$i",
                volumeName = "external_primary",
                items = listOf(sampleItem(100L + i)),
                isExternalVolume = false
            )
        }
        val stories = listOf(
            EventStory(
                id = "story_1",
                title = "Weekend",
                subtitle = "Dec 2026",
                coverItem = cover,
                items = listOf(cover)
            )
        )
        val autoAlbums = listOf(
            AutoAlbumSummary(AutoAlbumType.CAMERA, listOf(cover)),
            AutoAlbumSummary(AutoAlbumType.SCREENSHOTS, listOf(cover))
        )

        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                AlbumsScreen(
                    autoAlbums = autoAlbums,
                    customAlbums = customAlbums,
                    albumItemsMap = mapOf(10L to listOf(cover), 11L to listOf(cover)),
                    stories = stories,
                    deviceFolders = folders,
                    selectedAlbumIds = selectedAlbums,
                    onSelectedAlbumIdsChange = { selectedAlbums = it },
                    onOpenSettings = {},
                    onOpenAlbum = {},
                    onCreateAlbum = {},
                    onRenameAlbum = { _, _ -> },
                    onMoveAlbum = { _, _ -> },
                    onDeleteAlbum = {}
                )
            }
        }

        composeRule.onNodeWithTag("albums_section_scrollbar_track").assertExists()
        composeRule.onNodeWithTag("albums_list").performScrollToNode(hasTestTag("custom_album_11"))
        composeRule.onNodeWithTag("custom_album_11").performClick()
        assertTrue(selectedAlbums.contains(10L) && selectedAlbums.contains(11L))
    }

    @Test
    fun `album detail screen shows date scrollbar from 6 rows`() {
        val items = (1L..10L).map { sampleItem(it) }
        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                AlbumDetailScreen(
                    title = "Camera",
                    items = items,
                    columns = 3,
                    cornerStyle = TileCornerStyle.ROUND,
                    onOpenItem = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("date_scrollbar_track").assertExists()
    }

    @Test
    fun `places city grid shows alphabetical marker scrollbar when 4 or more cities`() {
        val cover = sampleItem(1)
        val cities = listOf("Agra", "Bengaluru", "Chennai", "Delhi", "Goa").map { city ->
            city to listOf(cover)
        }
        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                AlbumDetailScreen(
                    title = "Places",
                    items = emptyList(),
                    cities = cities,
                    showCityList = true,
                    columns = 2,
                    cornerStyle = TileCornerStyle.ROUND,
                    onOpenItem = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("grid_marker_scrollbar_track").assertExists()
        composeRule.onNodeWithTag("place_city_Agra").assertIsDisplayed()
    }
}
