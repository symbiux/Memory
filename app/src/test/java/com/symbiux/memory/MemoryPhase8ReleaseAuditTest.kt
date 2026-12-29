package com.symbiux.memory

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.symbiux.memory.data.settings.AppIconOption
import com.symbiux.memory.ui.screens.AboutScreen
import com.symbiux.memory.ui.screens.SettingsAndAboutScreen
import com.symbiux.memory.ui.theme.MemoryTheme
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Phase 8 final release audit & UI verification tests for Memory 1.0.0.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MemoryPhase8ReleaseAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aboutScreen_opensAndDismissesWhatsNewSheet() {
        composeRule.setContent {
            MemoryTheme {
                AboutScreen(
                    selectedIcon = AppIconOption.PHOTO_STACK,
                    onOpenLicences = {},
                    onBack = {},
                    onShowMessage = { _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("about_list").performScrollToNode(hasTestTag("about_whats_new_row"))
        composeRule.onNodeWithTag("about_whats_new_row").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("whats_new_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("What's new in 1.0.0").assertIsDisplayed()
        composeRule.onNodeWithTag("whats_new_done_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("whats_new_sheet").assertDoesNotExist()
    }

    @Test
    fun settingsScreen_showsAllCoreRowsAndNoVaultButton() {
        composeRule.setContent {
            MemoryTheme {
                SettingsAndAboutScreen(
                    trashCount = 3,
                    savedTestNote = "",
                    checkEntryCount = 0,
                    onSaveTestNote = {},
                    onOpenCustomize = {},
                    onOpenTrash = {},
                    onOpenAbout = {},
                    onOpenDebugNearby = {},
                    onBack = {},
                    onShowMessage = { _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_customize_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_cleanup_row"))
        composeRule.onNodeWithTag("settings_cleanup_row").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_new_photos_row"))
        composeRule.onNodeWithTag("settings_new_photos_row").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_trash_row"))
        composeRule.onNodeWithTag("settings_trash_row").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_encryption_row"))
        composeRule.onNodeWithTag("settings_encryption_row").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_backup_row"))
        composeRule.onNodeWithTag("settings_backup_row").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_internet_row"))
        composeRule.onNodeWithTag("settings_internet_row").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_share_app_row"))
        composeRule.onNodeWithTag("settings_share_app_row").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_about_row"))
        composeRule.onNodeWithTag("settings_about_row").assertIsDisplayed()

        // Vault must never have a visible Settings button; pull-down on Photos is the sole entry.
        composeRule.onNodeWithText("Open Vault").assertDoesNotExist()
        composeRule.onNodeWithText("Private Vault").assertDoesNotExist()
    }

    @Test
    fun appManifest_hasNoInternetPermissionAtRuntime() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(
            "android.permission.INTERNET must never be present in Memory",
            "android.permission.INTERNET" in perms
        )
    }
}
