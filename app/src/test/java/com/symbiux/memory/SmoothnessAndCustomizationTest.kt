package com.symbiux.memory

import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.symbiux.memory.data.MemoryRepository
import com.symbiux.memory.data.db.AlbumEntity
import com.symbiux.memory.data.media.MediaDateGrouper
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.media.MediaMetadataScrubber
import com.symbiux.memory.ui.screens.AlbumDetailScreen
import com.symbiux.memory.ui.screens.AlbumsScreen
import com.symbiux.memory.ui.screens.AppPermissionsScreen
import com.symbiux.memory.ui.theme.CustomizeSettings
import com.symbiux.memory.ui.theme.MediaSortOrder
import com.symbiux.memory.ui.theme.MemoryTheme
import com.symbiux.memory.ui.theme.TileAspect
import com.symbiux.memory.ui.theme.TileCornerStyle
import com.symbiux.memory.ui.theme.TileSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmoothnessAndCustomizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleItem(
        id: Long,
        name: String = "IMG_$id.jpg",
        mime: String = "image/jpeg",
        isVideo: Boolean = false,
        dateMillis: Long = id * 1000L,
        sizeBytes: Long = id * 512L
    ) = MediaItem(
        id = id,
        uri = Uri.parse("content://media/${MediaStore.VOLUME_EXTERNAL_PRIMARY}/${if (isVideo) "video" else "images"}/media/$id"),
        displayName = name,
        mimeType = mime,
        isVideo = isVideo,
        dateMillis = dateMillis,
        sizeBytes = sizeBytes,
        width = 1080,
        height = 1920,
        durationMillis = if (isVideo) 5000L else 0L,
        folderName = "Camera",
        relativePath = "DCIM/Camera",
        volumeName = MediaStore.VOLUME_EXTERNAL_PRIMARY
    )

    @Test
    fun sortItemsOrdersCorrectlyAcrossAllModes() {
        val a = sampleItem(1L, name = "charlie.jpg", dateMillis = 1000L, sizeBytes = 300L)
        val b = sampleItem(2L, name = "alpha.jpg", dateMillis = 3000L, sizeBytes = 100L)
        val c = sampleItem(3L, name = "bravo.jpg", dateMillis = 2000L, sizeBytes = 500L)
        val list = listOf(a, b, c)

        assertEquals(listOf(2L, 3L, 1L), MediaDateGrouper.sortItems(list, MediaSortOrder.NEWEST).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), MediaDateGrouper.sortItems(list, MediaSortOrder.OLDEST).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), MediaDateGrouper.sortItems(list, MediaSortOrder.NAME_ASC).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), MediaDateGrouper.sortItems(list, MediaSortOrder.SIZE_DESC).map { it.id })
    }

    @Test
    fun customizeEnumsAndBackupSafeKeysStayInSync() {
        val defaults = CustomizeSettings()
        assertFalse(defaults.amoledBlack)
        assertEquals(TileSpacing.NORMAL, defaults.tileSpacing)
        assertEquals(TileAspect.SQUARE, defaults.tileAspect)
        assertEquals(MediaSortOrder.NEWEST, defaults.sortOrder)
        assertFalse(defaults.showFilenames)
        assertTrue(defaults.showFavouriteBadge)
        assertTrue(defaults.showItemCounts)
        assertEquals(3, defaults.slideshowIntervalSec)
        assertTrue(defaults.slideshowLoop)

        val keys = MemoryRepository.BACKUP_SAFE_PREF_KEYS
        assertTrue(MemoryRepository.KEY_AMOLED_BLACK in keys)
        assertTrue(MemoryRepository.KEY_TILE_SPACING in keys)
        assertTrue(MemoryRepository.KEY_TILE_ASPECT in keys)
        assertTrue(MemoryRepository.KEY_SORT_ORDER in keys)
        assertTrue(MemoryRepository.KEY_SHOW_FILENAMES in keys)
        assertTrue(MemoryRepository.KEY_SHOW_FAVOURITE_BADGE in keys)
        assertTrue(MemoryRepository.KEY_SHOW_ITEM_COUNTS in keys)
        assertTrue(MemoryRepository.KEY_SLIDESHOW_INTERVAL_SEC in keys)
        assertTrue(MemoryRepository.KEY_SLIDESHOW_LOOP in keys)
    }

    @Test
    fun metadataScrubberClassifiesFormatsAndContainsPrivacyTags() {
        val jpeg = sampleItem(1L, name = "photo.jpg", mime = "image/jpeg")
        val png = sampleItem(2L, name = "screen.png", mime = "image/png")
        val gif = sampleItem(3L, name = "anim.gif", mime = "image/gif")
        val video = sampleItem(4L, name = "clip.mp4", mime = "video/mp4", isVideo = true)

        assertTrue(MediaMetadataScrubber.canScrubInPlace(jpeg))
        assertTrue(MediaMetadataScrubber.canScrubAsCopy(jpeg))
        assertFalse(MediaMetadataScrubber.canScrubInPlace(png))
        assertTrue(MediaMetadataScrubber.canScrubAsCopy(png))
        assertFalse(MediaMetadataScrubber.canScrubInPlace(gif))
        assertFalse(MediaMetadataScrubber.canScrubAsCopy(gif))
        assertFalse(MediaMetadataScrubber.canScrubInPlace(video))
        assertFalse(MediaMetadataScrubber.canScrubAsCopy(video))
        assertTrue(MediaMetadataScrubber.ALL_SCRUB_TAGS.size >= 30)
    }

    @Test
    fun albumsScreenShowsSelectionBarWhenAlbumsAreSelected() {
        val album1 = AlbumEntity(id = 10L, name = "Trips", sortOrder = 0, createdAtMillis = 1000L)
        val album2 = AlbumEntity(id = 11L, name = "Family", sortOrder = 1, createdAtMillis = 2000L)
        var cleared = false

        composeRule.setContent {
            MemoryTheme(amoledBlack = true) {
                AlbumsScreen(
                    autoAlbums = emptyList(),
                    customAlbums = listOf(album1, album2),
                    albumItemsMap = mapOf(10L to listOf(sampleItem(1L))),
                    selectedAlbumIds = setOf(10L),
                    onSelectedAlbumIdsChange = { if (it.isEmpty()) cleared = true },
                    onOpenSettings = {},
                    onOpenAlbum = {},
                    onCreateAlbum = {},
                    onRenameAlbum = { _, _ -> },
                    onMoveAlbum = { _, _ -> },
                    onDeleteAlbum = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("albums_selection_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("albums_selection_action_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("albums_selection_share_button").assertIsDisplayed()
        composeRule.onNodeWithTag("albums_selection_delete_button").assertIsDisplayed()

        composeRule.onNodeWithTag("albums_selection_close").performClick()
        assertTrue(cleared)
    }

    @Test
    fun albumDetailScreenShowsSlideshowAndSelectionControls() {
        val items = listOf(sampleItem(1L), sampleItem(2L))
        var slideshowStarted = false

        composeRule.setContent {
            MemoryTheme {
                AlbumDetailScreen(
                    title = "Camera",
                    items = items,
                    columns = 3,
                    cornerStyle = TileCornerStyle.ROUND,
                    selectedIds = emptySet(),
                    onStartSlideshow = { slideshowStarted = true },
                    onOpenItem = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_detail_slideshow_button").assertIsDisplayed().performClick()
        assertTrue(slideshowStarted)
    }

    @Test
    fun appPermissionsScreenDisplaysDirectClickableRows() {
        composeRule.setContent {
            MemoryTheme {
                AppPermissionsScreen(onBack = {})
            }
        }
        composeRule.waitForIdle()
        listOf(
            "permission_row_photos",
            "permission_row_location",
            "permission_row_nearby",
            "permission_row_camera"
        ).forEach { tag ->
            composeRule.onNodeWithTag("permissions_list").performScrollToNode(hasTestTag(tag))
            composeRule.onNodeWithTag(tag).assertIsDisplayed()
        }
    }
}
