package com.symbiux.memory.data.editor

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import java.util.UUID

// Smart offline auto-enhancement presets matching 15-Edit-photo.
enum class AutoPreset(
    val label: String,
    val caption: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float
) {
    NATURAL("Natural", "Lifted the shadows, balanced colour", 6f, 8f, 10f, 3f),
    PEOPLE("People", "Softer contrast, warmer skin tones", 10f, -4f, 6f, 12f),
    SCENERY("Scenery", "Richer sky and sharper depth", 2f, 18f, 24f, -4f),
    FOOD("Food", "Warm glow and crisp appetite colour", 8f, 12f, 22f, 16f),
    NIGHT("Night", "Brighter dark areas, cleaner blacks", 26f, 16f, 4f, -6f)
}

enum class PhotoFilter(
    val label: String,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float,
    val brightness: Float
) {
    NONE("None", 0f, 0f, 0f, 0f),
    VIVID("Vivid", 18f, 35f, 4f, 4f),
    MONO("Mono", 22f, -100f, 0f, 4f),
    WARM("Warm", 6f, 14f, 28f, 6f),
    COOL("Cool", 8f, 6f, -26f, 2f),
    FILM("Film", -6f, -18f, 12f, 10f),
    FADE("Fade", -16f, -24f, 4f, 14f),
    CRISP("Crisp", 28f, 10f, -4f, 0f)
}

enum class AdjustTool(val label: String) {
    BRIGHTNESS("Brightness"),
    CONTRAST("Contrast"),
    SATURATION("Saturation"),
    WARMTH("Warmth")
}

enum class CropAspect(val label: String, val ratio: Float?) {
    FULL("Full", null),
    SQUARE("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    PORTRAIT_9_16("9:16", 9f / 16f),
    LANDSCAPE_16_9("16:9", 16f / 9f)
}

enum class TextFontStyle(val label: String) {
    CLEAN("Clean"),
    CLASSIC("Classic"),
    HAND("Hand"),
    POSTER("Poster")
}

@Immutable
data class TextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "Evening at the lake",
    val style: TextFontStyle = TextFontStyle.HAND,
    val colorArgb: Long = 0xFFFFFFFFL,
    val hasBox: Boolean = false,
    // Normalized 0..1 position inside the preview frame.
    val normX: Float = 0.5f,
    val normY: Float = 0.25f,
    // Relative size slider 0.5f .. 2.0f.
    val scale: Float = 1.0f
) {
    val color: Color get() = Color(colorArgb)
}

@Immutable
data class EraserStroke(
    val points: List<Offset>, // Normalized 0..1 image coordinates
    val brushFraction: Float  // Brush radius as fraction of image min dimension
)

@Immutable
data class PhotoEditState(
    val autoPreset: AutoPreset? = AutoPreset.NATURAL,
    val autoStrength: Float = 70f, // 0..100
    val brightness: Float = 0f,    // -100..100
    val contrast: Float = 0f,      // -100..100
    val saturation: Float = 0f,    // -100..100
    val warmth: Float = 0f,        // -100..100
    val filter: PhotoFilter = PhotoFilter.NONE,
    val cropAspect: CropAspect = CropAspect.FULL,
    val cropZoom: Float = 1.0f,    // 0.5..1.0 (frame fraction inside image)
    val rotationDegrees: Int = 0,  // 0, 90, 180, 270
    val textOverlays: List<TextOverlay> = emptyList(),
    val selectedTextId: String? = null
) {
    val hasChanges: Boolean
        get() = autoPreset != null ||
            brightness != 0f ||
            contrast != 0f ||
            saturation != 0f ||
            warmth != 0f ||
            filter != PhotoFilter.NONE ||
            cropAspect != CropAspect.FULL ||
            cropZoom < 0.99f ||
            rotationDegrees % 360 != 0 ||
            textOverlays.isNotEmpty()
}

@Immutable
data class VideoEditState(
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val cropAspect: CropAspect = CropAspect.FULL,
    val cropZoom: Float = 1.0f,
    val rotationDegrees: Int = 0,
    val speed: Float = 1.0f,
    val textOverlays: List<TextOverlay> = emptyList(),
    val selectedTextId: String? = null
) {
    fun hasChanges(totalDurationMs: Long): Boolean {
        val trimmed = totalDurationMs > 0L && (trimStartMs > 200L || (trimEndMs in 1 until (totalDurationMs - 200L)))
        return trimmed ||
            cropAspect != CropAspect.FULL ||
            cropZoom < 0.99f ||
            rotationDegrees % 360 != 0 ||
            speed != 1.0f ||
            textOverlays.isNotEmpty()
    }
}

val EDITOR_TEXT_SWATCHES: List<Long> = listOf(
    0xFFFFFFFFL, // White
    0xFF101820L, // Charcoal
    0xFFFFCC33L, // Amber
    0xFF1F4BFFL, // Cobalt
    0xFF0B7A4BL  // Emerald
)

val VIDEO_SPEED_OPTIONS: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

// Lightweight generic Undo/Redo history stack (pure Kotlin, zero external libs).
class EditHistory<T>(initial: T, private val maxEntries: Int = 25) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()
    var current: T = initial
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun push(next: T) {
        if (next == current) return
        undoStack.addLast(current)
        if (undoStack.size > maxEntries) undoStack.removeFirst()
        redoStack.clear()
        current = next
    }

    fun undo(): T {
        if (undoStack.isEmpty()) return current
        redoStack.addLast(current)
        current = undoStack.removeLast()
        return current
    }

    fun redo(): T {
        if (redoStack.isEmpty()) return current
        undoStack.addLast(current)
        current = redoStack.removeLast()
        return current
    }

    fun reset(base: T) {
        undoStack.clear()
        redoStack.clear()
        current = base
    }
}
