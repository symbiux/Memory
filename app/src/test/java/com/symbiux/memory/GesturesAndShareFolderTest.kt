package com.symbiux.memory

import android.os.Environment
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.symbiux.memory.data.MemoryRepository
import com.symbiux.memory.data.share.ShareReceiveFolder
import com.symbiux.memory.ui.components.SelectionRangeHelper
import com.symbiux.memory.ui.screens.ReceiveScreen
import com.symbiux.memory.ui.screens.ShareTabScreen
import com.symbiux.memory.ui.screens.VaultUnlockScreen
import com.symbiux.memory.ui.theme.MemoryTheme
import com.symbiux.memory.ui.theme.ThemeMode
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
class GesturesAndShareFolderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `range selection selects forward and backward across mixed items`() {
        val ordered = listOf(10L, 20L, 30L, 40L, 50L)

        // Forward (swipe down)
        val forward = SelectionRangeHelper.computeRangeSelection(
            orderedIds = ordered,
            baseSelection = setOf(10L),
            anchorId = 10L,
            currentId = 40L
        )
        assertEquals(setOf(10L, 20L, 30L, 40L), forward)

        // Backward (swipe up)
        val backward = SelectionRangeHelper.computeRangeSelection(
            orderedIds = ordered,
            baseSelection = setOf(50L),
            anchorId = 40L,
            currentId = 20L
        )
        assertEquals(setOf(50L, 20L, 30L, 40L), backward)
    }

    @Test
    fun `vault pull gesture rejects upper half and requires full 1s hold`() {
        val height = 1000f
        assertFalse(SelectionRangeHelper.isVaultPullStartAllowed(downY = 0f, containerHeightPx = height))
        assertFalse(SelectionRangeHelper.isVaultPullStartAllowed(downY = 499f, containerHeightPx = height))
        assertTrue(SelectionRangeHelper.isVaultPullStartAllowed(downY = 500f, containerHeightPx = height))
        assertTrue(SelectionRangeHelper.isVaultPullStartAllowed(downY = 920f, containerHeightPx = height))
        assertEquals(1000L, SelectionRangeHelper.VAULT_PULL_HOLD_MILLIS)
    }

    @Test
    fun `share receive folder normalizes presets custom names and traversal safely`() {
        assertEquals("Pictures/Memory", ShareReceiveFolder.normalize(null))
        assertEquals("Pictures/Trips 2026", ShareReceiveFolder.normalize("  Trips 2026  "))
        assertEquals("Pictures/Trips", ShareReceiveFolder.normalize("../Trips"))
        assertEquals("DCIM/Memory", ShareReceiveFolder.normalize("DCIM/Memory"))
        assertEquals("Download/Memory", ShareReceiveFolder.normalize("Download/Memory"))

        // Scoped Storage safety: videos under Pictures/* route to Movies/*
        assertEquals(
            "${Environment.DIRECTORY_PICTURES}/Trips 2026",
            ShareReceiveFolder.resolveRelativePath("Pictures/Trips 2026", isVideo = false)
        )
        assertEquals(
            "${Environment.DIRECTORY_MOVIES}/Trips 2026",
            ShareReceiveFolder.resolveRelativePath("Pictures/Trips 2026", isVideo = true)
        )
        assertEquals(
            "${Environment.DIRECTORY_DCIM}/Memory",
            ShareReceiveFolder.resolveRelativePath("DCIM/Memory", isVideo = true)
        )
        assertTrue(MemoryRepository.BACKUP_SAFE_PREF_KEYS.contains(MemoryRepository.KEY_SHARE_SAVE_FOLDER))
    }

    @Test
    fun `share tab displays save folder selector and updates chosen folder`() {
        var chosenFolder = ShareReceiveFolder.DEFAULT_KEY
        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                ShareTabScreen(
                    shareQueue = emptyList(),
                    nearbyPhones = emptyList(),
                    isDiscovering = false,
                    hasNearbyPermissions = false,
                    onRequestNearbyPermissions = {},
                    onChangeSelection = {},
                    onSelectPhone = {},
                    onScanQr = {},
                    onReceiveOnThisPhone = {},
                    onShareOtherApps = {},
                    onOpenShareApp = {},
                    onOpenSettings = {},
                    shareSaveFolder = chosenFolder,
                    onShareSaveFolderChange = { chosenFolder = it }
                )
            }
        }

        composeRule.onNodeWithTag("share_save_folder_card").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("share_folder_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("share_folder_preset_dcim__memory").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("DCIM/Memory", chosenFolder)
    }

    @Test
    fun `receive screen shows save folder selector`() {
        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                ReceiveScreen(
                    session = null,
                    hasNearbyPermissions = false,
                    onRequestNearbyPermissions = {},
                    onRefreshSession = {},
                    onSeeTransfer = {},
                    onBack = {},
                    shareSaveFolder = "Download/Memory",
                    onShareSaveFolderChange = {}
                )
            }
        }
        composeRule.onNodeWithTag("receive_save_folder_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `vault recovery code screen displays share code button`() {
        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.DARK) {
                VaultUnlockScreen(
                    isConfigured = false,
                    isBusy = false,
                    errorMessage = null,
                    lockoutSeconds = 0,
                    generatedRecoveryCode = "ABCD-EFGH-IJKL-MNOP",
                    onSetupPin = {},
                    onConfirmRecoverySaved = {},
                    onUnlockPin = {},
                    onUnlockRecovery = {},
                    onClearError = {},
                    onClose = {}
                )
            }
        }

        composeRule.onNodeWithTag("vault_recovery_code_text").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_share_recovery_button").assertIsDisplayed()
    }
}
