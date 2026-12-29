package com.symbiux.memory

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.ui.screens.MediaViewerScreen
import com.symbiux.memory.ui.screens.PhotoEditorScreen
import com.symbiux.memory.ui.screens.VideoEditorScreen
import com.symbiux.memory.ui.theme.MemoryTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Compose UI tests for Phase 6: Photo Editor, Eraser, Video Editor, and Viewer Edit button.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MemoryPhase6UiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun samplePhoto(): MediaItem = MediaItem(
        id = 101L,
        uri = Uri.parse("content://media/external/images/media/101"),
        displayName = "lake_sunset.jpg",
        mimeType = "image/jpeg",
        isVideo = false,
        dateMillis = 1_760_000_000_000L,
        sizeBytes = 2_400_000L,
        width = 1600,
        height = 1200,
        durationMillis = 0L,
        folderName = "Camera",
        relativePath = "DCIM/Camera/"
    )

    private fun sampleVideo(): MediaItem = MediaItem(
        id = 202L,
        uri = Uri.parse("content://media/external/video/media/202"),
        displayName = "road_trip.mp4",
        mimeType = "video/mp4",
        isVideo = true,
        dateMillis = 1_760_000_000_000L,
        sizeBytes = 12_000_000L,
        width = 1920,
        height = 1080,
        durationMillis = 15_000L,
        folderName = "Camera",
        relativePath = "DCIM/Camera/"
    )

    private fun makePreviewBitmap(): Bitmap =
        Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(60, 120, 180))
        }

    @Test
    fun photoEditor_switchesTabs_opensEraser_andSupportsUndoRedo() {
        val bitmap = makePreviewBitmap()
        composeRule.setContent {
            MemoryTheme {
                PhotoEditorScreen(
                    item = samplePhoto(),
                    onSavedCopy = {},
                    onShowMessage = {},
                    onClose = {},
                    previewBitmapForTest = bitmap
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("screen_photo_editor").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_save_copy_button").assertIsDisplayed().assertIsEnabled()

        // Pick an Auto preset and verify Undo works.
        composeRule.onNodeWithTag("editor_auto_Scenery").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_undo_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_redo_button").assertIsEnabled()

        // Open Crop tab and rotate.
        composeRule.onNodeWithTag("photo_tab_Crop").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_crop_1:1").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("editor_rotate_button").performClick()

        // Open Text tab and add text overlay.
        composeRule.onNodeWithTag("photo_tab_Text").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_text_add_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Open Eraser sub-screen and close back to Photo Editor.
        composeRule.onNodeWithTag("photo_tab_Auto").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_open_eraser_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("screen_eraser_editor").assertIsDisplayed()
        composeRule.onNodeWithTag("eraser_apply_button").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("screen_photo_editor").assertIsDisplayed()
    }

    @Test
    fun videoEditor_switchesTrimCropTextAndSpeedTabs() {
        composeRule.setContent {
            MemoryTheme {
                VideoEditorScreen(
                    item = sampleVideo(),
                    onSavedCopy = { _, _ -> },
                    onShowMessage = {},
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("screen_video_editor").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_save_copy_button").assertIsDisplayed().assertIsEnabled()

        composeRule.onNodeWithTag("video_tab_Trim").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_trim_slider").assertIsDisplayed()

        composeRule.onNodeWithTag("video_tab_Speed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_speed_1.5×").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_undo_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_redo_button").assertIsEnabled()

        composeRule.onNodeWithTag("video_tab_Crop").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_crop_16:9").assertIsDisplayed()

        composeRule.onNodeWithTag("video_tab_Text").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_text_add_button").assertIsDisplayed()
    }

    @Test
    fun mediaViewer_displaysEditButtonAndInvokesCallback() {
        var editedId: Long? = null
        val photo = samplePhoto()
        composeRule.setContent {
            MemoryTheme {
                MediaViewerScreen(
                    items = listOf(photo),
                    initialIndex = 0,
                    sourceBounds = null,
                    favouriteIds = emptySet(),
                    onSetFavourite = { _, _ -> },
                    onDeleteItem = {},
                    onEditItem = { editedId = it.id },
                    onShowMessage = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("viewer_edit_button").assertIsDisplayed().performClick()
        assertEquals(photo.id, editedId)
    }
}
