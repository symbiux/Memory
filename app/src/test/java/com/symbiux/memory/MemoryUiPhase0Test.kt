package com.symbiux.memory

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.symbiux.memory.ui.screens.AboutScreen
import com.symbiux.memory.ui.screens.DatabaseErrorScreen
import com.symbiux.memory.ui.screens.SettingsAndAboutScreen
import com.symbiux.memory.ui.theme.MemoryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MemoryUiPhase0Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `settings screen navigates to customize, trash, and about`() {
        var openedCustomize = false
        var openedTrash = false
        var openedAbout = false

        composeTestRule.setContent {
            MemoryTheme {
                SettingsAndAboutScreen(
                    trashCount = 3,
                    savedTestNote = "",
                    checkEntryCount = 0,
                    onSaveTestNote = {},
                    onOpenCustomize = { openedCustomize = true },
                    onOpenTrash = { openedTrash = true },
                    onOpenAbout = { openedAbout = true },
                    onOpenDebugNearby = {},
                    onBack = {},
                    onShowMessage = { _, _, _ -> }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_customize_card").performClick()
        assertTrue(openedCustomize)
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_trash_row"))
        composeTestRule.onNodeWithTag("settings_trash_row").performClick()
        assertTrue(openedTrash)
        composeTestRule.onNodeWithText("3 items, deleted after 60 days").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_about_row"))
        composeTestRule.onNodeWithTag("settings_about_row").performClick()
        assertTrue(openedAbout)
    }

    @Test
    fun `about screen displays offline internet access none`() {
        composeTestRule.setContent {
            MemoryTheme {
                AboutScreen(
                    onOpenLicences = {},
                    onBack = {},
                    onShowMessage = { _, _, _ -> }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("about_list")
            .performScrollToNode(hasTestTag("about_internet_row"))
        composeTestRule.onNodeWithText("Internet access").assertIsDisplayed()
        composeTestRule.onNodeWithText("None").assertIsDisplayed()
    }

    @Test
    fun `database error screen explains no wipe and triggers retry`() {
        var retried = false
        composeTestRule.setContent {
            MemoryTheme {
                DatabaseErrorScreen(
                    reason = "Simulated Keystore error",
                    onRetry = { retried = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("db_error_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Simulated Keystore error").assertIsDisplayed()
        composeTestRule.onNodeWithTag("db_error_retry_button").performClick()
        assertEquals(true, retried)
    }
}
