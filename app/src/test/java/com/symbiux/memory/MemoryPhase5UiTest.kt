package com.symbiux.memory

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.symbiux.memory.data.cleanup.CleanupGroup
import com.symbiux.memory.data.cleanup.CleanupGroupKind
import com.symbiux.memory.data.cleanup.CleanupScanResult
import com.symbiux.memory.data.cleanup.EventSuggestion
import com.symbiux.memory.data.cleanup.PoorPhotoItem
import com.symbiux.memory.data.cleanup.PoorPhotoReason
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.ui.screens.AlbumsScreen
import com.symbiux.memory.ui.screens.CleanUpScreen
import com.symbiux.memory.ui.screens.NewPhotosScreen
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
class MemoryPhase5UiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun fakeItem(id: Long, folder: String = "Camera", sizeBytes: Long = 10_000_000L): MediaItem =
        MediaItem(
            id = id,
            uri = Uri.parse("content://media/external/images/media/$id"),
            displayName = "IMG_$id.jpg",
            mimeType = "image/jpeg",
            isVideo = false,
            dateMillis = 1_735_400_000_000L + id * 1_000L,
            sizeBytes = sizeBytes,
            width = 1920,
            height = 1080,
            durationMillis = 0L,
            folderName = folder,
            relativePath = "Pictures/$folder/"
        )

    @Test
    fun `clean up screen shows duplicates, toggles auto-clean, switches to blurry tab, and triggers safe trash`() {
        val keep = fakeItem(1L, folder = "Camera")
        val copy = fakeItem(2L, folder = "WhatsApp")
        val blurry = fakeItem(3L, folder = "Camera")
        val result = CleanupScanResult(
            exactGroups = listOf(
                CleanupGroup(
                    id = "exact_0_1",
                    kind = CleanupGroupKind.EXACT_PHOTOS,
                    items = listOf(keep, copy),
                    keepItemId = 1L,
                    defaultDeleteIds = setOf(2L)
                )
            ),
            poorItems = listOf(
                PoorPhotoItem(blurry, PoorPhotoReason.BLURRY, sharpnessScore = 18.0, avgBrightness = 120.0)
            ),
            scannedCount = 3
        )

        var autoClean by mutableStateOf(true)
        var trashedIds: List<Long> = emptyList()

        composeTestRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                CleanUpScreen(
                    scanResult = result,
                    isScanning = false,
                    scanDone = 3,
                    scanTotal = 3,
                    autoCleanExactCopies = autoClean,
                    onToggleAutoClean = { autoClean = it },
                    onRescan = {},
                    onMoveToTrash = { items -> trashedIds = items.map { it.id } },
                    onBack = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("2 same photos").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cleanup_move_trash_button").performClick()
        assertEquals(listOf(2L), trashedIds)

        // Switch to Blurry or poor tab and verify flagged photo badge renders.
        composeTestRule.onNodeWithTag("cleanup_tab_blurry").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("1 flagged photos").assertIsDisplayed()
        composeTestRule.onNodeWithText("Blurry").assertIsDisplayed()

        // Toggle auto-clean switch off.
        composeTestRule.onNodeWithTag("cleanup_tab_duplicates").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cleanup_auto_clean_switch").performClick()
        composeTestRule.waitForIdle()
        assertEquals(false, autoClean)
    }

    @Test
    fun `new photos screen expands suggestion, switches chip, creates album, and dismisses`() {
        val items1 = listOf(fakeItem(10L), fakeItem(11L), fakeItem(12L))
        val items2 = listOf(fakeItem(20L), fakeItem(21L))
        val s1 = EventSuggestion(
            id = "e1",
            fingerprint = "fp1",
            suggestedTitle = "Looks like a celebration",
            defaultAlbumName = "Wedding, 28 Dec",
            reasonNote = "Grouped by evening time.",
            chips = listOf("Wedding", "Birthday", "Festival"),
            selectedChip = "Wedding",
            timePlaceSummary = "Today, 6:00 PM to 11:00 PM, Pune",
            sourceSummary = "Your camera, 3 items",
            items = items1
        )
        val s2 = EventSuggestion(
            id = "e2",
            fingerprint = "fp2",
            suggestedTitle = "Looks like a morning run",
            defaultAlbumName = "Run, 27 Dec",
            reasonNote = "Grouped by morning burst.",
            chips = listOf("Run", "Walk"),
            selectedChip = "Run",
            timePlaceSummary = "Yesterday, 7:00 AM",
            sourceSummary = "Your camera, 2 items",
            items = items2
        )

        var createdName = ""
        var createdCount = 0
        var dismissedFp = ""

        composeTestRule.setContent {
            MemoryTheme(themeMode = ThemeMode.DARK) {
                NewPhotosScreen(
                    suggestions = listOf(s1, s2),
                    onCreateAlbum = { name, items ->
                        createdName = name
                        createdCount = items.size
                    },
                    onDismissSuggestion = { dismissedFp = it.fingerprint },
                    onBack = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Looks like a celebration").assertIsDisplayed()
        composeTestRule.onNodeWithTag("new_photos_chip_Birthday").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("new_photos_create_button").performScrollTo().performClick()
        assertTrue("Expected album starting with Birthday, got '$createdName'", createdName.startsWith("Birthday"))
        assertEquals(3, createdCount)

        composeTestRule.onNodeWithTag("new_photos_not_now_button").performScrollTo().performClick()
        assertEquals("fp1", dismissedFp)
    }

    @Test
    fun `albums screen displays Clean up and New photos tool cards`() {
        var openedCleanUp = false
        var openedNewPhotos = false
        composeTestRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                AlbumsScreen(
                    autoAlbums = emptyList(),
                    customAlbums = emptyList(),
                    albumItemsMap = emptyMap(),
                    cleanupIssueCount = 4,
                    newEventCount = 2,
                    onOpenSettings = {},
                    onOpenCleanUp = { openedCleanUp = true },
                    onOpenNewPhotos = { openedNewPhotos = true },
                    onOpenAlbum = {},
                    onCreateAlbum = {},
                    onRenameAlbum = { _, _ -> },
                    onMoveAlbum = { _, _ -> },
                    onDeleteAlbum = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("albums_list").performScrollToNode(hasTestTag("albums_cleanup_card"))
        composeTestRule.onNodeWithTag("albums_cleanup_card").performClick()
        composeTestRule.onNodeWithTag("albums_new_photos_card").performClick()
        assertTrue(openedCleanUp)
        assertTrue(openedNewPhotos)
    }
}
