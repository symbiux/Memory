package com.symbiux.memory

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.symbiux.memory.data.backup.BackupResult
import com.symbiux.memory.data.backup.RestoreResult
import com.symbiux.memory.data.settings.AppIconOption
import com.symbiux.memory.ui.screens.AppIconScreen
import com.symbiux.memory.ui.screens.AppPermissionsScreen
import com.symbiux.memory.ui.screens.EncryptedBackupScreen
import com.symbiux.memory.ui.theme.MemoryTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Compose UI tests for Phase 7: Encrypted backup, App permissions, and App icon picker.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MemoryPhase7UiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun encryptedBackupScreen_validatesPassphraseBeforeEnablingActions() {
        composeRule.setContent {
            MemoryTheme {
                EncryptedBackupScreen(
                    lastBackupMillis = 0L,
                    lastBackupCount = 0,
                    vaultUnlocked = false,
                    lockedVaultCount = 0,
                    onCreateBackup = { _, _, _ -> BackupResult.Failed("noop") },
                    onRestoreBackup = { _, _ -> RestoreResult.Failed("noop") },
                    onShowMessage = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("screen_encrypted_backup").assertIsDisplayed()
        composeRule.onNodeWithText("No backup yet").assertIsDisplayed()
        composeRule.onNodeWithTag("backup_save_button").performScrollTo().assertIsNotEnabled()

        // Short passphrase stays disabled.
        composeRule.onNodeWithTag("backup_create_passphrase_input").performScrollTo().performTextInput("short")
        composeRule.onNodeWithTag("backup_confirm_passphrase_input").performScrollTo().performTextInput("short")
        composeRule.onNodeWithTag("backup_save_button").performScrollTo().assertIsNotEnabled()

        // Matching 8+ character passphrase enables Save.
        composeRule.onNodeWithTag("backup_create_passphrase_input").performScrollTo().performTextInput("12345")
        composeRule.onNodeWithTag("backup_confirm_passphrase_input").performScrollTo().performTextInput("12345")
        composeRule.onNodeWithTag("backup_save_button").performScrollTo().assertIsEnabled()

        // Restore button enables once passphrase is typed.
        composeRule.onNodeWithTag("backup_list").performScrollToNode(hasTestTag("backup_restore_button"))
        composeRule.onNodeWithTag("backup_restore_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("backup_list").performScrollToNode(hasTestTag("backup_restore_passphrase_input"))
        composeRule.onNodeWithTag("backup_restore_passphrase_input").performTextInput("abc")
        composeRule.onNodeWithTag("backup_restore_button").assertIsEnabled()
    }

    @Test
    fun appPermissionsScreen_displaysOfflineGuaranteeAndRows() {
        composeRule.setContent {
            MemoryTheme {
                AppPermissionsScreen(onBack = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("screen_app_permissions").assertIsDisplayed()
        composeRule.onNodeWithText("No internet access").assertIsDisplayed()
        composeRule.onNodeWithText("Photos & videos").assertIsDisplayed()
        composeRule.onNodeWithText("Media location").assertIsDisplayed()
        composeRule.onNodeWithText("Nearby sharing").assertIsDisplayed()
        composeRule.onNodeWithTag("permissions_list").performScrollToNode(hasText("Camera"))
        composeRule.onNodeWithText("Camera").assertIsDisplayed()
        composeRule.onNodeWithTag("permissions_list").performScrollToNode(hasTestTag("permissions_open_system_button"))
        composeRule.onNodeWithTag("permissions_open_system_button").assertIsDisplayed()
    }

    @Test
    fun appIconScreen_rendersAllFourOptionsAndSelectsChoice() {
        var chosen: AppIconOption? = null
        composeRule.setContent {
            MemoryTheme {
                AppIconScreen(
                    selectedIcon = AppIconOption.PHOTO_STACK,
                    onSelectIcon = { chosen = it },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("screen_app_icon").assertIsDisplayed()
        composeRule.onNodeWithTag("app_icon_option_letter_m").assertIsDisplayed()
        composeRule.onNodeWithTag("app_icon_option_photo_stack").assertIsDisplayed()
        composeRule.onNodeWithTag("app_icon_option_private_lens").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("app_icon_option_ribbon_m").assertIsDisplayed()
        assertEquals(AppIconOption.PRIVATE_LENS, chosen)

        composeRule.onNodeWithText("On the home screen").performScrollTo().assertIsDisplayed()
    }
}
