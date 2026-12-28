package com.symbiux.memory

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.symbiux.memory.data.media.MediaAccessState
import com.symbiux.memory.data.media.MediaCounts
import com.symbiux.memory.data.media.MediaFilter
import com.symbiux.memory.ui.screens.FirstTimeGuideScreen
import com.symbiux.memory.ui.screens.GalleryScreen
import com.symbiux.memory.ui.theme.CustomizeSettings
import com.symbiux.memory.ui.theme.MemoryTheme
import com.symbiux.memory.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MemoryPhase1UiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `first time guide has no Skip button, supports Back, and completes on Start`() {
        var step = 1
        var completed = false

        composeTestRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                FirstTimeGuideScreen(
                    currentStep = step,
                    onStepChange = { step = it },
                    onComplete = { completed = true },
                    onPermissionResult = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("2 of 2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Skip").assertDoesNotExist()
        composeTestRule.onNodeWithTag("guide_start_button").performClick()
        assertTrue(completed)

        composeTestRule.onNodeWithTag("guide_back_button").performClick()
        assertEquals(0, step)
    }

    @Test
    fun `gallery screen shows partial access banner and filter pills with counts`() {
        composeTestRule.setContent {
            MemoryTheme(themeMode = ThemeMode.DARK) {
                GalleryScreen(
                    accessState = MediaAccessState.PARTIAL,
                    items = emptyList(),
                    counts = MediaCounts(photos = 12, videos = 3),
                    favouriteIds = setOf(1L, 2L),
                    placeNames = emptyMap(),
                    activeFilter = MediaFilter.ALL,
                    searchQuery = "",
                    customize = CustomizeSettings(themeMode = ThemeMode.DARK),
                    selectedIds = emptySet(),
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
                    onSelectionDelete = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("partial_access_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("filter_chip_all").assertIsDisplayed()
        composeTestRule.onNodeWithText("15").assertIsDisplayed()
        composeTestRule.onNodeWithText("12").assertIsDisplayed()
        composeTestRule.onNodeWithText("3").assertIsDisplayed()
        composeTestRule.onNodeWithText("2").assertIsDisplayed()
        // Outside selection mode, no floating Delete button is visible.
        composeTestRule.onNodeWithTag("selection_action_bar").assertDoesNotExist()
    }

    @Test
    fun `denied permission shows helpful access screen`() {
        composeTestRule.setContent {
            MemoryTheme {
                GalleryScreen(
                    accessState = MediaAccessState.DENIED,
                    items = emptyList(),
                    counts = MediaCounts(),
                    favouriteIds = emptySet(),
                    placeNames = emptyMap(),
                    activeFilter = MediaFilter.ALL,
                    searchQuery = "",
                    customize = CustomizeSettings(),
                    selectedIds = emptySet(),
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
                    onSelectionDelete = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("media_permission_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("allow_photo_access_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_app_settings_button").assertIsDisplayed()
    }
}
