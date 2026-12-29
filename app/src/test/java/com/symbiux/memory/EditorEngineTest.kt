package com.symbiux.memory

import com.symbiux.memory.data.editor.AutoPreset
import com.symbiux.memory.data.editor.CropAspect
import com.symbiux.memory.data.editor.EditHistory
import com.symbiux.memory.data.editor.PhotoEditState
import com.symbiux.memory.data.editor.PhotoEditorEngine
import com.symbiux.memory.data.editor.PhotoFilter
import com.symbiux.memory.data.editor.TextOverlay
import com.symbiux.memory.data.editor.VideoEditState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Unit tests for Phase 6 offline photo/video editor logic.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EditorEngineTest {

    @Test
    fun editHistory_supportsPushUndoRedoAndReset() {
        val history = EditHistory(PhotoEditState(autoPreset = null), maxEntries = 3)
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)

        history.push(PhotoEditState(autoPreset = AutoPreset.NATURAL))
        history.push(PhotoEditState(autoPreset = AutoPreset.PEOPLE))
        history.push(PhotoEditState(autoPreset = AutoPreset.SCENERY))
        history.push(PhotoEditState(autoPreset = AutoPreset.FOOD))

        assertTrue(history.canUndo)
        assertEquals(AutoPreset.FOOD, history.current.autoPreset)
        assertEquals(AutoPreset.SCENERY, history.undo().autoPreset)
        assertEquals(AutoPreset.PEOPLE, history.undo().autoPreset)
        assertTrue(history.canRedo)
        assertEquals(AutoPreset.SCENERY, history.redo().autoPreset)

        // New push clears redo stack.
        history.push(PhotoEditState(autoPreset = AutoPreset.NIGHT))
        assertFalse(history.canRedo)
        assertEquals(AutoPreset.NIGHT, history.current.autoPreset)

        history.reset(PhotoEditState(autoPreset = null))
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
        assertEquals(null, history.current.autoPreset)
    }

    @Test
    fun editHistory_ignoresDuplicatePush() {
        val base = PhotoEditState(brightness = 12f)
        val history = EditHistory(base)
        history.push(base)
        assertFalse(history.canUndo)
    }

    @Test
    fun colorMatrix_neutralStateIsIdentity() {
        val neutral = PhotoEditorEngine.buildColorMatrix(
            PhotoEditState(autoPreset = null, autoStrength = 0f, filter = PhotoFilter.NONE)
        )
        val vals = neutral.array
        assertEquals(1f, vals[0], 0.001f)
        assertEquals(1f, vals[6], 0.001f)
        assertEquals(1f, vals[12], 0.001f)
        assertEquals(0f, vals[4], 0.001f)
        assertEquals(0f, vals[9], 0.001f)
        assertEquals(0f, vals[14], 0.001f)
    }

    @Test
    fun colorMatrix_warmthRaisesRedAndLowersBlueOffset() {
        val warm = PhotoEditorEngine.composeColorMatrix(
            brightness = 0f,
            contrast = 0f,
            saturation = 0f,
            warmth = 80f
        ).array
        assertTrue("Red offset should increase for warm", warm[4] > 0f)
        assertTrue("Blue offset should decrease for warm", warm[14] < 0f)
    }

    @Test
    fun computeCropRect_respectsAspectRatiosAndZoom() {
        val full = PhotoEditorEngine.computeCropRect(1600, 1200, CropAspect.FULL, 1f)
        assertEquals(1600, full.width())
        assertEquals(1200, full.height())

        val square = PhotoEditorEngine.computeCropRect(1600, 1200, CropAspect.SQUARE, 1f)
        assertEquals(1200, square.width())
        assertEquals(1200, square.height())

        val zoomed = PhotoEditorEngine.computeCropRect(1000, 1000, CropAspect.SQUARE, 0.5f)
        assertEquals(500, zoomed.width())
        assertEquals(500, zoomed.height())

        val portrait = PhotoEditorEngine.computeCropRect(1600, 900, CropAspect.PORTRAIT_4_5, 1f)
        val ratio = portrait.width().toFloat() / portrait.height().toFloat()
        assertEquals(4f / 5f, ratio, 0.02f)
    }

    @Test
    fun inpaintMaskIterative_fillsMaskedCenterWithoutChangingOuterPixels() {
        val size = 12
        val blue = (0xFF shl 24) or (20 shl 16) or (80 shl 8) or 220
        val red = (0xFF shl 24) or (240 shl 16) or (20 shl 8) or 20
        val src = IntArray(size * size) { blue }
        val mask = BooleanArray(size * size)

        // Paint a 4x4 red object in the center to erase.
        for (y in 4..7) {
            for (x in 4..7) {
                val idx = y * size + x
                src[idx] = red
                mask[idx] = true
            }
        }

        val healed = PhotoEditorEngine.inpaintMaskIterative(src, mask, size, size)

        // Outer pixel stays completely untouched.
        assertEquals(blue, healed[0])
        assertEquals(blue, healed[size * size - 1])

        // Masked center is now blended closely to surrounding blue rather than red.
        val center = healed[5 * size + 5]
        val centerR = (center shr 16) and 0xFF
        val centerB = center and 0xFF
        assertTrue("Expected healed red channel near 20, got $centerR", centerR < 50)
        assertTrue("Expected healed blue channel near 220, got $centerB", centerB > 180)
    }

    @Test
    fun videoEditState_detectsChangesAccurately() {
        val base = VideoEditState(trimStartMs = 0L, trimEndMs = 10_000L)
        assertFalse(base.hasChanges(10_000L))
        assertTrue(base.copy(trimStartMs = 1_500L).hasChanges(10_000L))
        assertTrue(base.copy(trimEndMs = 7_000L).hasChanges(10_000L))
        assertTrue(base.copy(rotationDegrees = 90).hasChanges(10_000L))
        assertTrue(base.copy(speed = 1.5f).hasChanges(10_000L))
        assertTrue(base.copy(cropAspect = CropAspect.SQUARE).hasChanges(10_000L))
        assertTrue(base.copy(textOverlays = listOf(TextOverlay(text = "Trip"))).hasChanges(10_000L))
    }

    @Test
    fun photoEditState_hasChangesTracksDefaults() {
        assertTrue(PhotoEditState().hasChanges) // Defaults to AutoPreset.NATURAL
        assertFalse(PhotoEditState(autoPreset = null).hasChanges)
        assertTrue(PhotoEditState(autoPreset = null, filter = PhotoFilter.MONO).hasChanges)
    }
}
