package com.symbiux.memory

import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.symbiux.memory.data.albums.AlbumClassifier
import com.symbiux.memory.data.media.MediaAccessState
import com.symbiux.memory.data.media.MediaCounts
import com.symbiux.memory.data.media.MediaDateGrouper
import com.symbiux.memory.data.media.MediaExifAndRotationHelper
import com.symbiux.memory.data.media.MediaFilter
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.media.MediaStoreReader
import com.symbiux.memory.data.media.MonthGridRow
import com.symbiux.memory.data.media.RotationSupport
import com.symbiux.memory.ui.screens.GalleryScreen
import com.symbiux.memory.ui.theme.CustomizeSettings
import com.symbiux.memory.ui.theme.GridDensity
import com.symbiux.memory.ui.theme.MemoryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MissingPhotosAndGesturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleItem(
        id: Long,
        name: String = "IMG_$id.jpg",
        mime: String = "image/jpeg",
        isVideo: Boolean = false,
        dateMillis: Long = LocalDate.of(2026, 12, 10)
            .atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli(),
        folder: String = "Camera",
        relPath: String = "DCIM/Camera",
        volume: String = MediaStore.VOLUME_EXTERNAL_PRIMARY
    ) = MediaItem(
        id = id,
        uri = Uri.parse("content://media/$volume/images/media/$id"),
        displayName = name,
        mimeType = mime,
        isVideo = isVideo,
        dateMillis = dateMillis,
        sizeBytes = 1024L,
        width = 1080,
        height = 1920,
        durationMillis = if (isVideo) 5000L else 0L,
        folderName = folder,
        relativePath = relPath,
        volumeName = volume
    )

    @Test
    fun mediaStoreSelectionIncludesNullPendingAndNullTrashed() {
        val pageSel = MediaStoreReader.buildMediaSelection()
        val countSel = MediaStoreReader.buildCountSelection()
        assertTrue(pageSel.contains("IS NULL"))
        assertTrue(pageSel.contains(MediaStore.MediaColumns.IS_PENDING))
        assertTrue(pageSel.contains(MediaStore.MediaColumns.IS_TRASHED))
        assertTrue(countSel.contains("IS NULL"))
        assertTrue(countSel.contains(MediaStore.MediaColumns.IS_PENDING))
        assertTrue(countSel.contains(MediaStore.MediaColumns.IS_TRASHED))
    }

    @Test
    fun buildItemUriRespectsInternalAndSdCardVolumes() {
        val internal = MediaStoreReader.buildItemUri(
            isVideo = false,
            id = 42L,
            volumeName = MediaStore.VOLUME_EXTERNAL_PRIMARY
        )
        val sdCard = MediaStoreReader.buildItemUri(
            isVideo = true,
            id = 99L,
            volumeName = "1234-5678"
        )
        val fallback = MediaStoreReader.buildItemUri(isVideo = false, id = 7L, volumeName = "")

        assertTrue(internal.toString().contains("external_primary"))
        assertTrue(internal.toString().endsWith("/42"))
        assertTrue(sdCard.toString().contains("1234-5678"))
        assertTrue(sdCard.toString().contains("video"))
        assertTrue(sdCard.toString().endsWith("/99"))
        assertTrue(fallback.toString().endsWith("/7"))
    }

    @Test
    fun deviceFoldersAggregatorIncludesAllFoldersAndMarksSdDuplicates() {
        val items = listOf(
            sampleItem(1, folder = "Camera", relPath = "DCIM/Camera", volume = "external_primary"),
            sampleItem(2, folder = "Camera", relPath = "DCIM/Camera", volume = "external_primary"),
            sampleItem(3, folder = "Camera", relPath = "DCIM/Camera", volume = "1a2b-3c4d"),
            sampleItem(4, folder = "Screenshots", relPath = "Pictures/Screenshots"),
            sampleItem(5, folder = "WhatsApp Images", relPath = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images"),
            sampleItem(6, folder = "Instagram", relPath = "Pictures/Instagram"),
            sampleItem(7, folder = "Telegram", relPath = "Pictures/Telegram"),
            sampleItem(8, folder = "Download", relPath = "Download")
        )

        val folders = AlbumClassifier.buildDeviceFolders(items)
        assertEquals(7, folders.size)
        assertEquals(2, folders.first().itemCount)
        assertTrue(folders.any { it.displayName == "Instagram" && it.itemCount == 1 })
        assertTrue(folders.any { it.displayName == "Telegram" && it.itemCount == 1 })
        assertTrue(folders.any { it.displayName == "WhatsApp Images" && it.itemCount == 1 })
        assertTrue(folders.any { it.displayName == "Screenshots" && it.itemCount == 1 })
        assertTrue(folders.any { it.displayName == "Download" && it.itemCount == 1 })
        assertTrue(folders.any { it.isExternalVolume && it.displayName.contains("SD") })
    }

    @Test
    fun groupByYearAndMonthProducesYearHeadersAndMonthTiles() {
        val utc = ZoneId.of("UTC")
        val items = listOf(
            sampleItem(10, dateMillis = LocalDate.of(2026, 12, 15).atStartOfDay(utc).toInstant().toEpochMilli()),
            sampleItem(11, dateMillis = LocalDate.of(2026, 12, 2).atStartOfDay(utc).toInstant().toEpochMilli()),
            sampleItem(12, dateMillis = LocalDate.of(2026, 1, 5).atStartOfDay(utc).toInstant().toEpochMilli()),
            sampleItem(13, dateMillis = LocalDate.of(2025, 8, 20).atStartOfDay(utc).toInstant().toEpochMilli())
        )

        val rows = MediaDateGrouper.groupByYearAndMonth(items, zoneId = utc)
        assertEquals(5, rows.size)
        val y2026 = rows[0] as MonthGridRow.YearHeader
        val m2026Dec = rows[1] as MonthGridRow.MonthTile
        val m2026Jan = rows[2] as MonthGridRow.MonthTile
        val y2025 = rows[3] as MonthGridRow.YearHeader
        val m2025Aug = rows[4] as MonthGridRow.MonthTile

        assertEquals(2026, y2026.year)
        assertEquals(3, y2026.itemCount)
        assertEquals(12, m2026Dec.month)
        assertEquals(2, m2026Dec.itemCount)
        assertEquals(10L, m2026Dec.firstMediaId)
        assertEquals(1, m2026Jan.month)
        assertEquals(2025, y2025.year)
        assertEquals(1, y2025.itemCount)
        assertEquals(8, m2025Aug.month)
    }

    @Test
    fun gridDensitySteppingCovers2Through7AndMonth() {
        assertEquals(GridDensity.COL_3, GridDensity.COL_2.stepDenser())
        assertEquals(GridDensity.COL_4, GridDensity.COL_3.stepDenser())
        assertEquals(GridDensity.COL_5, GridDensity.COL_4.stepDenser())
        assertEquals(GridDensity.COL_7, GridDensity.COL_5.stepDenser())
        assertEquals(GridDensity.MONTH, GridDensity.COL_7.stepDenser())
        assertEquals(GridDensity.MONTH, GridDensity.MONTH.stepDenser())

        assertEquals(GridDensity.COL_7, GridDensity.MONTH.stepLarger())
        assertEquals(GridDensity.COL_5, GridDensity.COL_7.stepLarger())
        assertEquals(GridDensity.COL_4, GridDensity.COL_5.stepLarger())
        assertEquals(GridDensity.COL_3, GridDensity.COL_4.stepLarger())
        assertEquals(GridDensity.COL_2, GridDensity.COL_3.stepLarger())
        assertEquals(GridDensity.COL_2, GridDensity.COL_2.stepLarger())

        assertEquals(7, GridDensity.normalizeColumns(8))
        assertEquals(7, GridDensity.normalizeColumns(7))
        assertEquals(5, GridDensity.normalizeColumns(6))
        assertEquals(2, GridDensity.normalizeColumns(1))
    }

    @Test
    fun exifRotationHelpersSnapClassifyAndFormatCorrectly() {
        assertEquals(RotationSupport.LOSSLESS_JPEG, MediaExifAndRotationHelper.classifyRotationSupport(sampleItem(1, "a.jpg", "image/jpeg")))
        assertEquals(RotationSupport.COPY_ONLY_STATIC, MediaExifAndRotationHelper.classifyRotationSupport(sampleItem(2, "a.png", "image/png")))
        assertEquals(RotationSupport.COPY_ONLY_STATIC, MediaExifAndRotationHelper.classifyRotationSupport(sampleItem(3, "a.webp", "image/webp")))
        assertEquals(RotationSupport.UNSUPPORTED_GIF, MediaExifAndRotationHelper.classifyRotationSupport(sampleItem(4, "a.gif", "image/gif")))
        assertEquals(RotationSupport.UNSUPPORTED_VIDEO, MediaExifAndRotationHelper.classifyRotationSupport(sampleItem(5, "a.mp4", "video/mp4", isVideo = true)))

        assertEquals(0, MediaExifAndRotationHelper.snapRotationDegrees(12f))
        assertEquals(90, MediaExifAndRotationHelper.snapRotationDegrees(78f))
        assertEquals(180, MediaExifAndRotationHelper.snapRotationDegrees(170f))
        assertEquals(270, MediaExifAndRotationHelper.snapRotationDegrees(-85f))

        val r90 = MediaExifAndRotationHelper.computeRotatedOrientation(ExifInterface.ORIENTATION_NORMAL, 90)
        val r180 = MediaExifAndRotationHelper.computeRotatedOrientation(r90, 90)
        val r270 = MediaExifAndRotationHelper.computeRotatedOrientation(r180, 90)
        val r360 = MediaExifAndRotationHelper.computeRotatedOrientation(r270, 90)
        assertEquals(ExifInterface.ORIENTATION_ROTATE_90, r90)
        assertEquals(ExifInterface.ORIENTATION_ROTATE_180, r180)
        assertEquals(ExifInterface.ORIENTATION_ROTATE_270, r270)
        assertEquals(ExifInterface.ORIENTATION_NORMAL, r360)

        assertEquals("f/1.8", MediaExifAndRotationHelper.formatAperture("1.8"))
        assertEquals("1/500s", MediaExifAndRotationHelper.formatExposureTime("0.002"))
        assertEquals("24 mm", MediaExifAndRotationHelper.formatFocalLength("2400/100"))
        assertEquals("19.0760° N, 72.8777° E", MediaExifAndRotationHelper.formatCoordinates(19.076, 72.8777))
    }

    @Test
    fun partialAccessBannerShowsAllowAllPhotosButton() {
        var requested = false
        composeRule.setContent {
            MemoryTheme {
                GalleryScreen(
                    accessState = MediaAccessState.PARTIAL,
                    items = listOf(sampleItem(1)),
                    counts = MediaCounts(photos = 1, videos = 0),
                    favouriteIds = emptySet(),
                    placeNames = emptyMap(),
                    activeFilter = MediaFilter.ALL,
                    searchQuery = "",
                    customize = CustomizeSettings(),
                    selectedIds = emptySet(),
                    isLoading = false,
                    isLoadingMore = false,
                    hasMorePages = false,
                    onRequestAccess = { requested = true },
                    onFilterChange = {},
                    onSearchQueryChange = {},
                    onLoadMore = {},
                    onOpenSettings = {},
                    onOpenItem = { _, _ -> },
                    onSelectionChange = {},
                    onSelectionAddToAlbum = {},
                    onSelectionFavourite = {},
                    onSelectionDelete = {}
                )
            }
        }
        composeRule.onNodeWithTag("partial_access_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Allow all photos").assertIsDisplayed()
        composeRule.onNodeWithTag("partial_access_open_settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("partial_access_allow_all_button").performClick()
        assertTrue(requested)
    }

    @Test
    fun encryptionSettingsDefaultsToVaultOnlyOff() {
        val defaults = com.symbiux.memory.data.EncryptionSettings()
        org.junit.Assert.assertFalse(defaults.autoEncryptNewItems)
        org.junit.Assert.assertFalse(defaults.encryptCamera)
        org.junit.Assert.assertFalse(defaults.encryptWhatsApp)
        org.junit.Assert.assertFalse(defaults.encryptDownloads)
        org.junit.Assert.assertFalse(defaults.removeOriginalsAfterBackup)
    }

    @Test
    fun resolveFolderNamePrefersBucketDisplayNameThenRelativePath() {
        assertEquals(
            "WhatsApp Images",
            MediaStoreReader.resolveFolderName("WhatsApp Images", "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/")
        )
        assertEquals(
            "Screenshots",
            MediaStoreReader.resolveFolderName("   ", "DCIM/Screenshots/")
        )
        assertEquals(
            "Download",
            MediaStoreReader.resolveFolderName(null, "Download")
        )
        assertEquals(
            "Device",
            MediaStoreReader.resolveFolderName("", "")
        )
    }

    @Test
    fun albumsScreenShowsPartialAccessBannerWithAllowAllAndSettings() {
        var requested = false
        var openedSettings = false
        composeRule.setContent {
            MemoryTheme {
                com.symbiux.memory.ui.screens.AlbumsScreen(
                    autoAlbums = emptyList(),
                    customAlbums = emptyList(),
                    albumItemsMap = emptyMap(),
                    accessState = MediaAccessState.PARTIAL,
                    onRequestAccess = { requested = true },
                    onOpenAppSettings = { openedSettings = true },
                    onOpenSettings = {},
                    onOpenAlbum = {},
                    onCreateAlbum = {},
                    onRenameAlbum = { _, _ -> },
                    onMoveAlbum = { _, _ -> },
                    onDeleteAlbum = {}
                )
            }
        }
        composeRule.onNodeWithTag("albums_partial_access_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("albums_partial_allow_all_button").performClick()
        composeRule.onNodeWithTag("albums_partial_open_settings_button").performClick()
        assertTrue(requested)
        assertTrue(openedSettings)
    }
}
