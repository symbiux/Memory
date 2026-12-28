package com.symbiux.memory

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.symbiux.memory.data.albums.AutoAlbumSummary
import com.symbiux.memory.data.albums.AutoAlbumType
import com.symbiux.memory.data.db.AlbumEntity
import com.symbiux.memory.data.db.TrashItemEntity
import com.symbiux.memory.data.media.MediaAccessState
import com.symbiux.memory.data.media.MediaCounts
import com.symbiux.memory.data.media.MediaFilter
import com.symbiux.memory.ui.components.FloatingBottomBar
import com.symbiux.memory.ui.components.MemoryTab
import com.symbiux.memory.ui.screens.AlbumsScreen
import com.symbiux.memory.ui.screens.CustomizeScreen
import com.symbiux.memory.ui.screens.GalleryScreen
import com.symbiux.memory.ui.screens.TrashScreen
import com.symbiux.memory.ui.theme.AccentOption
import com.symbiux.memory.ui.theme.CustomizeSettings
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
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MemoryPhase2UiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `floating bottom bar shows Photos, Albums, and Share pills`() {
        var tab = MemoryTab.PHOTOS
        composeTestRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                FloatingBottomBar(selectedTab = tab, onTabSelected = { tab = it })
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("floating_bottom_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_albums").performClick()
        assertEquals(MemoryTab.ALBUMS, tab)
        composeTestRule.onNodeWithTag("tab_share").performClick()
        assertEquals(MemoryTab.SHARE, tab)
    }

    @Test
    fun `albums screen renders auto albums, custom albums, and create button`() {
        composeTestRule.setContent {
            MemoryTheme(themeMode = ThemeMode.DARK) {
                AlbumsScreen(
                    autoAlbums = listOf(
                        AutoAlbumSummary(AutoAlbumType.CAMERA, emptyList()),
                        AutoAlbumSummary(AutoAlbumType.PLACES, emptyList(), cityCount = 4)
                    ),
                    customAlbums = listOf(AlbumEntity(id = 1L, name = "Trips", sortOrder = 0, createdAtMillis = 0L)),
                    albumItemsMap = emptyMap(),
                    onOpenSettings = {},
                    onOpenAlbum = {},
                    onCreateAlbum = {},
                    onRenameAlbum = { _, _ -> },
                    onMoveAlbum = { _, _ -> },
                    onDeleteAlbum = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Sorted for you").assertIsDisplayed()
        composeTestRule.onNodeWithText("4 cities").assertIsDisplayed()
        composeTestRule.onNodeWithText("My albums").assertIsDisplayed()
        composeTestRule.onNodeWithText("Trips").assertIsDisplayed()
        composeTestRule.onNodeWithTag("albums_create_button").assertIsDisplayed()
    }

    @Test
    fun `customize screen shows live preview and updates options`() {
        var accent = AccentOption.COBALT
        var cols = 3
        var corners = TileCornerStyle.ROUND
        var theme = ThemeMode.LIGHT

        composeTestRule.setContent {
            MemoryTheme(themeMode = theme, accent = accent) {
                CustomizeScreen(
                    settings = CustomizeSettings(
                        themeMode = theme,
                        accentOption = accent,
                        photosPerRow = cols,
                        cornerStyle = corners
                    ),
                    onSelectAccent = { accent = it },
                    onSelectTheme = { theme = it },
                    onSelectPhotosPerRow = { cols = it },
                    onSelectCornerStyle = { corners = it },
                    onToggleShowPlaceNames = {},
                    onToggleShowVideoLength = {},
                    onReset = {},
                    onBack = {},
                    onShowMessage = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("customize_live_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customize_list").performScrollToNode(hasTestTag("accent_option_green"))
        composeTestRule.onNodeWithTag("accent_option_green").performClick()
        assertEquals(AccentOption.GREEN, accent)
        composeTestRule.onNodeWithTag("customize_list").performScrollToNode(hasTestTag("theme_option_dark"))
        composeTestRule.onNodeWithTag("theme_option_dark").performClick()
        assertEquals(ThemeMode.DARK, theme)
        composeTestRule.onNodeWithTag("customize_list").performScrollToNode(hasTestTag("columns_option_4"))
        composeTestRule.onNodeWithTag("columns_option_4").performClick()
        assertEquals(4, cols)
        composeTestRule.onNodeWithTag("customize_list").performScrollToNode(hasTestTag("corners_option_soft"))
        composeTestRule.onNodeWithTag("corners_option_soft").performClick()
        assertEquals(TileCornerStyle.SOFT, corners)
    }

    @Test
    fun `trash screen shows days left countdown`() {
        val now = 1_700_000_000_000L
        val item = TrashItemEntity(
            id = "t1",
            originalMediaId = 1L,
            originalUri = "content://media/1",
            privateFilePath = "/nonexistent/t1.bin",
            displayName = "old.jpg",
            mimeType = "image/jpeg",
            isVideo = false,
            dateMillis = now,
            sizeBytes = 1024L,
            width = 100,
            height = 100,
            durationMillis = 0L,
            relativePath = "DCIM/Camera",
            sha256 = "abc",
            state = TrashItemEntity.STATE_DELETED,
            trashedAtMillis = now,
            expiresAtMillis = now + TimeUnit.DAYS.toMillis(5)
        )
        composeTestRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                TrashScreen(
                    items = listOf(item),
                    onRestore = {},
                    onDeletePermanently = {},
                    onEmptyAll = {},
                    onBack = {},
                    nowMillis = now
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("5 days left").assertIsDisplayed()
    }

    @Test
    fun `selection mode shows action bar with Album, Favourite, and Delete`() {
        var deleteClicked = false
        composeTestRule.setContent {
            MemoryTheme {
                GalleryScreen(
                    accessState = MediaAccessState.FULL,
                    items = emptyList(),
                    counts = MediaCounts(),
                    favouriteIds = emptySet(),
                    placeNames = emptyMap(),
                    activeFilter = MediaFilter.ALL,
                    searchQuery = "",
                    customize = CustomizeSettings(),
                    selectedIds = setOf(1L, 2L),
                    isLoading = false,
                    isLoadingMore = false,
                    hasMorePages = false,
                    onRequestAccess = {},
                    onFilterChange = {},
                    onSearchQueryChange = {},
                    onLoadMore = {},
                    onOpenSettings = {},
                    onOpenItem = { _, _ -> },
                    onSelectionChange = {},
                    onSelectionAddToAlbum = {},
                    onSelectionFavourite = {},
                    onSelectionDelete = { deleteClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("selection_top_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 selected").assertIsDisplayed()
        composeTestRule.onNodeWithTag("selection_album_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("selection_favourite_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("selection_delete_button").performClick()
        assertTrue(deleteClicked)
    }
}
