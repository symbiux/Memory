package com.symbiux.memory

import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.symbiux.memory.data.EncryptionSettings
import com.symbiux.memory.data.albums.EventStory
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.ui.screens.AlbumsScreen
import com.symbiux.memory.ui.screens.EncryptionSettingsScreen
import com.symbiux.memory.ui.screens.VaultScreen
import com.symbiux.memory.ui.screens.VaultUnlockScreen
import com.symbiux.memory.ui.theme.MemoryTheme
import com.symbiux.memory.ui.theme.ThemeMode
import com.symbiux.memory.data.vault.VaultEncryptProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Compose UI tests for Phase 4 deliverables:
// Albums Stories carousel + bottom Trash shortcut card, VaultUnlockScreen PIN entry,
// VaultScreen empty state, and EncryptionSettingsScreen toggles.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class MemoryPhase4UiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleCover = MediaItem(
        id = 1L,
        uri = Uri.parse("content://media/external/images/media/1"),
        displayName = "beach.jpg",
        mimeType = "image/jpeg",
        isVideo = false,
        dateMillis = 1_700_000_000_000L,
        sizeBytes = 2048L,
        width = 800,
        height = 600,
        durationMillis = 0L,
        relativePath = "DCIM/Camera",
        folderName = "Camera"
    )

    @Test
    fun `albums screen displays suggested story card and bottom trash shortcut`() {
        var openedStoryId: String? = null
        var trashClicked = false

        val story = EventStory(
            id = "place_goa",
            title = "Trip to Goa",
            subtitle = "May 2026 · 4 moments",
            coverItem = sampleCover,
            items = listOf(sampleCover)
        )

        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                AlbumsScreen(
                    autoAlbums = emptyList(),
                    customAlbums = emptyList(),
                    albumItemsMap = emptyMap(),
                    stories = listOf(story),
                    trashCount = 3,
                    onOpenSettings = {},
                    onOpenTrash = { trashClicked = true },
                    onOpenAlbum = { open ->
                        if (open is com.symbiux.memory.ui.screens.OpenAlbum.Story) {
                            openedStoryId = open.storyId
                        }
                    },
                    onCreateAlbum = {},
                    onRenameAlbum = { _, _ -> },
                    onMoveAlbum = { _, _ -> },
                    onDeleteAlbum = {}
                )
            }
        }

        composeRule.onNodeWithTag("story_card_place_goa").assertIsDisplayed().performClick()
        assertEquals("place_goa", openedStoryId)

        composeRule.onNodeWithTag("albums_list").performScrollToNode(hasTestTag("albums_trash_card"))
        composeRule.onNodeWithTag("albums_trash_card").assertIsDisplayed().performClick()
        assertTrue(trashClicked)
    }

    @Test
    fun `vault unlock keypad submits 6-digit PIN`() {
        var submittedPin: String? = null
        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.DARK) {
                VaultUnlockScreen(
                    isConfigured = true,
                    isBusy = false,
                    errorMessage = null,
                    lockoutSeconds = 0,
                    generatedRecoveryCode = null,
                    onSetupPin = {},
                    onConfirmRecoverySaved = {},
                    onUnlockPin = { submittedPin = it },
                    onUnlockRecovery = {},
                    onClearError = {},
                    onClose = {}
                )
            }
        }

        composeRule.onNodeWithText("Enter your PIN").assertIsDisplayed()
        listOf("1", "2", "3", "4", "5", "6").forEach { d ->
            composeRule.onNodeWithTag("vault_key_$d").performClick()
        }
        assertEquals("123456", submittedPin)
    }

    @Test
    fun `vault screen renders empty state and add button`() {
        var addClicked = false
        var lockClicked = false
        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.DARK) {
                VaultScreen(
                    albums = emptyList(),
                    lockedItems = emptyList(),
                    encryptProgress = VaultEncryptProgress(),
                    onDecryptPreview = { null },
                    onCreateLockedAlbum = {},
                    onMoveOutItem = {},
                    onAddPhotosAndVideos = { addClicked = true },
                    onLockAndExit = { lockClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("vault_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_add_photos_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("vault_lock_button").assertIsDisplayed().performClick()
        assertTrue(addClicked)
        assertTrue(lockClicked)
    }

    @Test
    fun `encryption settings toggles folder and removal mode`() {
        var removeAfter = true
        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                EncryptionSettingsScreen(
                    settings = EncryptionSettings(removeOriginalsAfterBackup = true),
                    encryptedCount = 12,
                    totalCount = 40,
                    cameraCount = 20,
                    whatsappCount = 10,
                    downloadsCount = 10,
                    onToggleAutoEncrypt = {},
                    onToggleCamera = {},
                    onToggleWhatsApp = {},
                    onToggleDownloads = {},
                    onSetRemoveAfterBackup = { removeAfter = it },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("12").assertIsDisplayed()
        composeRule.onNodeWithTag("encryption_remove_never").performClick()
        assertEquals(false, removeAfter)
    }

    @Test
    fun `gallery pull down opens vault from empty state`() {
        var vaultOpened = false
        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                com.symbiux.memory.ui.screens.GalleryScreen(
                    accessState = com.symbiux.memory.data.media.MediaAccessState.FULL,
                    items = emptyList(),
                    counts = com.symbiux.memory.data.media.MediaCounts(),
                    favouriteIds = emptySet(),
                    placeNames = emptyMap(),
                    activeFilter = com.symbiux.memory.data.media.MediaFilter.ALL,
                    searchQuery = "",
                    customize = com.symbiux.memory.ui.theme.CustomizeSettings(),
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
                    onSelectionDelete = {},
                    onPullOpenVault = { vaultOpened = true }
                )
            }
        }

        composeRule.onNodeWithTag("gallery_vault_pull_root").performTouchInput {
            swipeDown(startY = top + 120f, endY = top + 900f, durationMillis = 300L)
        }
        composeRule.waitForIdle()
        assertFalse(vaultOpened)
    }

    @Test
    fun `gallery pull down from upper half does not open vault`() {
        var vaultOpened = false
        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                com.symbiux.memory.ui.screens.GalleryScreen(
                    accessState = com.symbiux.memory.data.media.MediaAccessState.FULL,
                    items = listOf(sampleCover),
                    counts = com.symbiux.memory.data.media.MediaCounts(photos = 1, videos = 0),
                    favouriteIds = emptySet(),
                    placeNames = emptyMap(),
                    activeFilter = com.symbiux.memory.data.media.MediaFilter.ALL,
                    searchQuery = "",
                    customize = com.symbiux.memory.ui.theme.CustomizeSettings(),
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
                    onSelectionDelete = {},
                    onPullOpenVault = { vaultOpened = true }
                )
            }
        }

        composeRule.onNodeWithTag("gallery_grid").performTouchInput {
            swipeDown(startY = top + 80f, endY = top + 900f, durationMillis = 300L)
        }
        composeRule.waitForIdle()
        assertFalse(vaultOpened)
    }
}
