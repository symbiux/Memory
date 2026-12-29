package com.symbiux.memory

import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.share.NearbyPhone
import com.symbiux.memory.data.share.SharePairingSession
import com.symbiux.memory.data.share.TransferDirection
import com.symbiux.memory.data.share.TransferPhase
import com.symbiux.memory.data.share.TransferState
import com.symbiux.memory.ui.screens.ReceiveScreen
import com.symbiux.memory.ui.screens.ShareAppScreen
import com.symbiux.memory.ui.screens.ShareTabScreen
import com.symbiux.memory.ui.screens.TransferProgressScreen
import com.symbiux.memory.ui.theme.MemoryTheme
import com.symbiux.memory.ui.theme.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric Compose UI tests for Phase 3 Share screens in Light and Dark themes.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class MemoryPhase3UiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleItem(id: Long, size: Long = 1024L * 1024L) = MediaItem(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = "IMG_$id.jpg",
        mimeType = "image/jpeg",
        isVideo = false,
        dateMillis = 1_750_000_000_000L,
        sizeBytes = size,
        width = 1080,
        height = 1920,
        durationMillis = 0L,
        folderName = "Camera"
    )

    @Test
    fun shareTabShowsQueueNearbyPhonesAndActions() {
        var receiveClicked = false
        var scanClicked = false

        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                ShareTabScreen(
                    shareQueue = listOf(sampleItem(1), sampleItem(2), sampleItem(3), sampleItem(4)),
                    nearbyPhones = listOf(NearbyPhone("ep1", "Pixel 9", "abcdef012345")),
                    isDiscovering = true,
                    hasNearbyPermissions = true,
                    onRequestNearbyPermissions = {},
                    onChangeSelection = {},
                    onSelectPhone = {},
                    onScanQr = { scanClicked = true },
                    onReceiveOnThisPhone = { receiveClicked = true },
                    onShareOtherApps = {},
                    onOpenShareApp = {},
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNodeWithTag("screen_share").assertIsDisplayed()
        composeRule.onNodeWithText("Pixel 9").assertIsDisplayed()
        composeRule.onNodeWithText("+1").assertIsDisplayed()
        composeRule.onNodeWithTag("share_scan_qr_button").performClick()
        assertTrue(scanClicked)
        composeRule.onNodeWithTag("share_receive_button").performClick()
        assertTrue(receiveClicked)
    }

    @Test
    fun receiveScreenShowsQrAndSecurityAssurances() {
        val session = SharePairingSession.createNew(deviceName = "Test Phone")

        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                ReceiveScreen(
                    session = session,
                    hasNearbyPermissions = true,
                    onRequestNearbyPermissions = {},
                    onRefreshSession = {},
                    onSeeTransfer = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("screen_receive").assertIsDisplayed()
        composeRule.onNodeWithTag("receive_qr_image").assertIsDisplayed()
        composeRule.onNodeWithText("Encrypted on the sending phone").assertIsDisplayed()
        composeRule.onNodeWithTag("receive_see_transfer_button").assertIsDisplayed()
    }

    @Test
    fun transferScreenShowsVisualCodeAndProgressInDarkMode() {
        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.DARK) {
                TransferProgressScreen(
                    state = TransferState(
                        direction = TransferDirection.SENDING,
                        phase = TransferPhase.TRANSFERRING,
                        peerName = "Living room Pixel",
                        visualCode = "4827",
                        completedItems = 15,
                        totalItems = 24,
                        transferredBytes = 1_100_000_000L,
                        totalBytes = 1_800_000_000L
                    ),
                    previewItems = listOf(sampleItem(1)),
                    onCancel = {},
                    onDone = {}
                )
            }
        }

        composeRule.onNodeWithTag("screen_transfer").assertIsDisplayed()
        composeRule.onNodeWithText("4827").assertIsDisplayed()
        composeRule.onNodeWithText("To Living room Pixel").assertIsDisplayed()
        composeRule.onNodeWithTag("transfer_action_button").assertIsDisplayed()
    }

    @Test
    fun shareAppScreenShowsOfflineOptionsAndInstallSteps() {
        composeRule.setContent {
            MemoryTheme(themeMode = ThemeMode.LIGHT) {
                ShareAppScreen(
                    onOpenNearbyUpdate = {},
                    onShowMessage = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("screen_share_app").assertIsDisplayed()
        composeRule.onNodeWithTag("share_app_quick_share_row").assertIsDisplayed()
        composeRule.onNodeWithTag("share_app_whatsapp_row").assertIsDisplayed()
        composeRule.onNodeWithText("Open the file you received").assertIsDisplayed()
    }
}
