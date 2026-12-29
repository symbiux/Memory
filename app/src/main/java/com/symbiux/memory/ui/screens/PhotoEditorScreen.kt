package com.symbiux.memory.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import java.util.Locale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.symbiux.memory.data.editor.AdjustTool
import com.symbiux.memory.data.editor.AutoPreset
import com.symbiux.memory.data.editor.EditHistory
import com.symbiux.memory.data.editor.EditorSaver
import com.symbiux.memory.data.editor.EraserStroke
import com.symbiux.memory.data.editor.PhotoEditState
import com.symbiux.memory.data.editor.PhotoEditorEngine
import com.symbiux.memory.data.editor.PhotoFilter
import com.symbiux.memory.data.editor.SaveCopyResult
import com.symbiux.memory.data.editor.TextOverlay
import com.symbiux.memory.data.media.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class PhotoEditorTab {
    AUTO,
    ADJUST,
    FILTERS,
    CROP,
    TEXT
}

private enum class EraserMode {
    BRUSH,
    TAP_OBJECT
}

// Photo Editor matching 15-Edit-photo, 17-Eraser, and 18-Add-text mockups.
// Always saves a verified brand-new copy in MediaStore; never alters the original photo.
@Composable
fun PhotoEditorScreen(
    item: MediaItem,
    onSavedCopy: (displayName: String) -> Unit,
    onShowMessage: (String) -> Unit,
    onClose: () -> Unit,
    previewBitmapForTest: Bitmap? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var originalBitmap by remember { mutableStateOf(previewBitmapForTest) }
    var workingBitmap by remember { mutableStateOf(previewBitmapForTest) }
    var isLoading by remember { mutableStateOf(previewBitmapForTest == null) }
    var isSaving by remember { mutableStateOf(false) }

    val history = remember { EditHistory(PhotoEditState()) }
    var editState by remember { mutableStateOf(history.current) }
    var historyTick by remember { mutableIntStateOf(0) } // Forces recomposition on undo/redo availability

    var activeTab by remember { mutableStateOf(PhotoEditorTab.AUTO) }
    var activeAdjust by remember { mutableStateOf(AdjustTool.BRIGHTNESS) }
    var comparingOriginal by remember { mutableStateOf(false) }

    // Eraser sub-screen state matching 17-Eraser.
    var eraserOpen by remember { mutableStateOf(false) }
    var eraserMode by remember { mutableStateOf(EraserMode.BRUSH) }
    var eraserSizeFraction by remember { mutableFloatStateOf(0.055f) }
    var viewZoom by remember { mutableFloatStateOf(1f) }
    var viewPan by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var isErasing by remember { mutableStateOf(false) }
    val pendingStrokes = remember { mutableStateListOf<EraserStroke>() }
    var currentStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    val erasedBitmapUndo = remember { ArrayDeque<Bitmap>() }

    fun clampPan(raw: Offset, zoom: Float): Offset {
        if (zoom <= 1.02f || canvasSize.width == 0 || canvasSize.height == 0) return Offset.Zero
        val maxX = (canvasSize.width * (zoom - 1f)) / 2f
        val maxY = (canvasSize.height * (zoom - 1f)) / 2f
        return Offset(raw.x.coerceIn(-maxX, maxX), raw.y.coerceIn(-maxY, maxY))
    }

    fun resetViewZoom() {
        viewZoom = 1f
        viewPan = Offset.Zero
    }

    LaunchedEffect(item.uri) {
        if (previewBitmapForTest == null) {
            isLoading = true
            val decoded = withContext(Dispatchers.IO) {
                PhotoEditorEngine.decodeWorkingBitmap(context, item.uri, maxEdge = 1400)
            }
            originalBitmap = decoded
            workingBitmap = decoded
            isLoading = false
        }
    }

    fun commitState(next: PhotoEditState) {
        history.push(next)
        editState = history.current
        historyTick++
    }

    fun handleBack() {
        if (eraserOpen) {
            pendingStrokes.clear()
            currentStrokePoints = emptyList()
            eraserOpen = false
        } else {
            onClose()
        }
    }

    BackHandler(onBack = ::handleBack)

    fun saveCopy() {
        val base = workingBitmap ?: return
        isSaving = true
        scope.launch {
            val rendered = withContext(Dispatchers.Default) {
                PhotoEditorEngine.renderEditedBitmap(base, editState)
            }
            val result = EditorSaver.saveEditedPhotoCopy(context, rendered, item.displayName)
            rendered.recycle()
            isSaving = false
            when (result) {
                is SaveCopyResult.Success -> onSavedCopy(result.displayName)
                is SaveCopyResult.Failed -> onShowMessage(result.reason)
            }
        }
    }

    val liveColorMatrix = remember(editState, comparingOriginal) {
        if (comparingOriginal) {
            ColorMatrix()
        } else {
            val androidMatrix = PhotoEditorEngine.buildColorMatrix(editState)
            ColorMatrix(androidMatrix.array)
        }
    }

    val canUndo = historyTick >= 0 && (if (eraserOpen) pendingStrokes.isNotEmpty() || erasedBitmapUndo.isNotEmpty() else history.canUndo)
    val canRedo = historyTick >= 0 && (!eraserOpen && history.canRedo)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorBg)
            .testTag(if (eraserOpen) "screen_eraser_editor" else "screen_photo_editor")
    ) {
        EditorTopBar(
            title = stringResource(if (eraserOpen) R.string.editor_eraser else R.string.editor_photo_title),
            canUndo = canUndo,
            canRedo = canRedo,
            isSaving = isSaving || isErasing,
            saveEnabled = workingBitmap != null,
            onClose = ::handleBack,
            onUndo = {
                if (eraserOpen) {
                    if (pendingStrokes.isNotEmpty()) {
                        pendingStrokes.removeAt(pendingStrokes.lastIndex)
                    } else if (erasedBitmapUndo.isNotEmpty()) {
                        workingBitmap = erasedBitmapUndo.removeLast()
                    }
                    historyTick++
                } else {
                    editState = history.undo()
                    historyTick++
                }
            },
            onRedo = {
                if (!eraserOpen) {
                    editState = history.redo()
                    historyTick++
                }
            },
            onSaveCopy = ::saveCopy
        )

        // Central photo preview canvas with pinch-to-zoom, double-tap, and clamped pan.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(EditorBg)
                .clip(RoundedCornerShape(0.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    // Use Initial pass so two-finger pinch/pan cleanly intercepts before brush/text drag handlers.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        do {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val nextZoom = (viewZoom * zoomChange).coerceIn(1f, 5f)
                                viewZoom = nextZoom
                                viewPan = clampPan(viewPan + panChange, nextZoom)
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            val displayBitmap = if (comparingOriginal) originalBitmap else workingBitmap
            if (isLoading) {
                CircularProgressIndicator(color = Color.White)
            } else if (displayBitmap != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = viewZoom
                            scaleY = viewZoom
                            translationX = viewPan.x
                            translationY = viewPan.y
                            rotationZ = if (eraserOpen) 0f else editState.rotationDegrees.toFloat()
                        }
                        .pointerInput(eraserOpen, eraserMode, eraserSizeFraction, workingBitmap, activeTab, viewZoom > 1.05f) {
                            if (eraserOpen) {
                                if (eraserMode == EraserMode.BRUSH) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val nx = (start.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (start.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            currentStrokePoints = listOf(Offset(nx, ny))
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            currentStrokePoints = currentStrokePoints + Offset(nx, ny)
                                        },
                                        onDragEnd = {
                                            if (currentStrokePoints.isNotEmpty()) {
                                                pendingStrokes.add(
                                                    EraserStroke(currentStrokePoints, eraserSizeFraction)
                                                )
                                                currentStrokePoints = emptyList()
                                                historyTick++
                                            }
                                        },
                                        onDragCancel = { currentStrokePoints = emptyList() }
                                    )
                                } else {
                                    detectTapGestures(
                                        onTap = { tap ->
                                            val bmp = workingBitmap ?: return@detectTapGestures
                                            val nx = (tap.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (tap.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            pendingStrokes.add(PhotoEditorEngine.buildTapObjectStroke(nx, ny, bmp))
                                            historyTick++
                                        },
                                        onLongPress = { comparingOriginal = true },
                                        onPress = {
                                            tryAwaitRelease()
                                            comparingOriginal = false
                                        }
                                    )
                                }
                            } else {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (viewZoom > 1.05f) {
                                            resetViewZoom()
                                        } else {
                                            viewZoom = 2.5f
                                        }
                                    },
                                    onLongPress = { comparingOriginal = true },
                                    onPress = {
                                        tryAwaitRelease()
                                        comparingOriginal = false
                                    }
                                )
                            }
                        }
                        .pointerInput(eraserOpen, activeTab, viewZoom > 1.05f) {
                            if (!eraserOpen && activeTab != PhotoEditorTab.TEXT && viewZoom > 1.05f) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    viewPan = clampPan(viewPan + dragAmount * viewZoom, viewZoom)
                                }
                            }
                        }
                ) {
                    Image(
                        bitmap = displayBitmap.asImageBitmap(),
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.colorMatrix(liveColorMatrix),
                        modifier = Modifier.fillMaxSize()
                    )

                    if (eraserOpen && !comparingOriginal) {
                        EraserStrokeOverlay(
                            strokes = pendingStrokes,
                            activePoints = currentStrokePoints,
                            activeFraction = eraserSizeFraction
                        )
                    }

                    if (!eraserOpen && activeTab == PhotoEditorTab.CROP && !comparingOriginal) {
                        CropFrameOverlay(aspect = editState.cropAspect, zoom = editState.cropZoom)
                    }

                    if (!eraserOpen && !comparingOriginal && editState.textOverlays.isNotEmpty()) {
                        TextOverlayLayer(
                            overlays = editState.textOverlays,
                            selectedId = if (activeTab == PhotoEditorTab.TEXT) editState.selectedTextId else null,
                            onSelect = { id ->
                                editState = editState.copy(selectedTextId = id)
                            },
                            onMove = { id, nx, ny ->
                                editState = editState.copy(
                                    textOverlays = editState.textOverlays.map {
                                        if (it.id == id) it.copy(normX = nx, normY = ny) else it
                                    }
                                )
                            }
                        )
                    }
                }

                if (viewZoom > 1.05f) {
                    val zoomLabel = String.format(Locale.US, "%.1f×", viewZoom)
                    Surface(
                        onClick = ::resetViewZoom,
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .heightIn(min = 48.dp)
                            .testTag("photo_editor_reset_zoom")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(
                                text = stringResource(R.string.editor_reset_zoom, zoomLabel),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.media_damaged_title),
                    color = EditorSecondary
                )
            }
        }

        // Bottom controls area (Eraser sub-screen vs main 5-tab Photo Editor).
        if (eraserOpen) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EditorBg)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text(
                    text = stringResource(R.string.editor_eraser_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = EditorSecondary
                )
                Surface(shape = RoundedCornerShape(50), color = EditorSurface, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        listOf(
                            EraserMode.BRUSH to stringResource(R.string.editor_eraser_brush),
                            EraserMode.TAP_OBJECT to stringResource(R.string.editor_eraser_tap_object)
                        ).forEach { (mode, label) ->
                            val active = eraserMode == mode
                            Surface(
                                onClick = { eraserMode = mode },
                                shape = RoundedCornerShape(50),
                                color = if (active) Color.White else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("eraser_mode_$label")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (active) EditorBg else Color.White
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        EditorSliderRow(
                            label = stringResource(R.string.editor_size),
                            value = eraserSizeFraction,
                            range = 0.025f..0.12f,
                            valueText = "",
                            onValueChange = { eraserSizeFraction = it }
                        )
                    }
                    Surface(shape = RoundedCornerShape(50), color = EditorSurface) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            listOf(1f to "1x", 2f to "2x", 4f to "4x").forEach { (zoomVal, label) ->
                                val active = kotlin.math.abs(viewZoom - zoomVal) < 0.2f
                                Surface(
                                    onClick = {
                                        viewZoom = zoomVal
                                        viewPan = clampPan(viewPan, zoomVal)
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (active) Color.White else Color.Transparent,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = if (active) EditorBg else Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.editor_eraser_hold_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = EditorSecondary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Button(
                    onClick = {
                        val source = workingBitmap ?: return@Button
                        if (pendingStrokes.isEmpty()) return@Button
                        val strokesSnapshot = pendingStrokes.toList()
                        isErasing = true
                        scope.launch {
                            val healed = withContext(Dispatchers.Default) {
                                PhotoEditorEngine.applyEraserStrokes(source, strokesSnapshot)
                            }
                            erasedBitmapUndo.addLast(source)
                            workingBitmap = healed
                            pendingStrokes.clear()
                            isErasing = false
                            historyTick++
                        }
                    },
                    enabled = pendingStrokes.isNotEmpty() && !isErasing,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditorAccent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("eraser_apply_button")
                ) {
                    if (isErasing) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    } else {
                        Text(
                            text = stringResource(R.string.editor_eraser_apply),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EditorBg)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // Quick bar: Eraser pill | "Hold photo to see original" | Reset.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        onClick = { eraserOpen = true },
                        shape = RoundedCornerShape(50),
                        color = EditorSurface,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("editor_open_eraser_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoFixHigh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.editor_eraser),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.editor_hold_original),
                        style = MaterialTheme.typography.labelSmall,
                        color = EditorSecondary
                    )
                    Text(
                        text = stringResource(R.string.action_reset),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier
                            .clickable {
                                workingBitmap = originalBitmap
                                erasedBitmapUndo.clear()
                                history.reset(PhotoEditState(autoPreset = null))
                                editState = history.current
                                historyTick++
                            }
                            .padding(horizontal = 8.dp, vertical = 12.dp)
                            .testTag("editor_reset_button")
                    )
                }

                // Active tool panel.
                when (activeTab) {
                    PhotoEditorTab.AUTO -> {
                        val thumb = remember(workingBitmap) { workingBitmap }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(AutoPreset.entries) { preset ->
                                val active = editState.autoPreset == preset
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clickable {
                                            commitState(editState.copy(autoPreset = preset))
                                        }
                                        .testTag("editor_auto_${preset.label}")
                                ) {
                                    val filter = remember(preset) {
                                        ColorFilter.colorMatrix(
                                            ColorMatrix(
                                                PhotoEditorEngine.composeColorMatrix(
                                                    preset.brightness,
                                                    preset.contrast,
                                                    preset.saturation,
                                                    preset.warmth
                                                ).array
                                            )
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(EditorSurface)
                                            .border(
                                                width = if (active) 2.5.dp else 0.dp,
                                                color = if (active) EditorAccentSoft else Color.Transparent,
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                    ) {
                                        if (thumb != null) {
                                            Image(
                                                bitmap = thumb.asImageBitmap(),
                                                contentDescription = preset.label,
                                                contentScale = ContentScale.Crop,
                                                colorFilter = filter,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (active) Color.White else EditorSecondary
                                    )
                                }
                            }
                        }
                        EditorSliderRow(
                            label = stringResource(R.string.editor_strength),
                            value = editState.autoStrength,
                            range = 0f..100f,
                            valueText = "${editState.autoStrength.toInt()}",
                            onValueChange = { editState = editState.copy(autoStrength = it) }
                        )
                        Text(
                            text = editState.autoPreset?.caption ?: stringResource(R.string.editor_auto_off),
                            style = MaterialTheme.typography.bodySmall,
                            color = EditorSecondary
                        )
                    }

                    PhotoEditorTab.ADJUST -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AdjustTool.entries) { tool ->
                                val active = activeAdjust == tool
                                Surface(
                                    onClick = { activeAdjust = tool },
                                    shape = RoundedCornerShape(50),
                                    color = if (active) Color.White else EditorSurface,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                        Text(
                                            text = tool.label,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = if (active) EditorBg else Color.White
                                        )
                                    }
                                }
                            }
                        }
                        val currentVal = when (activeAdjust) {
                            AdjustTool.BRIGHTNESS -> editState.brightness
                            AdjustTool.CONTRAST -> editState.contrast
                            AdjustTool.SATURATION -> editState.saturation
                            AdjustTool.WARMTH -> editState.warmth
                        }
                        EditorSliderRow(
                            label = activeAdjust.label,
                            value = currentVal,
                            range = -100f..100f,
                            valueText = "${currentVal.toInt()}",
                            onValueChange = { next ->
                                editState = when (activeAdjust) {
                                    AdjustTool.BRIGHTNESS -> editState.copy(brightness = next)
                                    AdjustTool.CONTRAST -> editState.copy(contrast = next)
                                    AdjustTool.SATURATION -> editState.copy(saturation = next)
                                    AdjustTool.WARMTH -> editState.copy(warmth = next)
                                }
                            }
                        )
                    }

                    PhotoEditorTab.FILTERS -> {
                        val thumb = remember(workingBitmap) { workingBitmap }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(PhotoFilter.entries) { filterOption ->
                                val active = editState.filter == filterOption
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.clickable {
                                        commitState(editState.copy(filter = filterOption))
                                    }
                                ) {
                                    val cf = remember(filterOption) {
                                        ColorFilter.colorMatrix(
                                            ColorMatrix(
                                                PhotoEditorEngine.composeColorMatrix(
                                                    filterOption.brightness,
                                                    filterOption.contrast,
                                                    filterOption.saturation,
                                                    filterOption.warmth
                                                ).array
                                            )
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(66.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(EditorSurface)
                                            .border(
                                                width = if (active) 2.5.dp else 0.dp,
                                                color = if (active) EditorAccentSoft else Color.Transparent,
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                    ) {
                                        if (thumb != null) {
                                            Image(
                                                bitmap = thumb.asImageBitmap(),
                                                contentDescription = filterOption.label,
                                                contentScale = ContentScale.Crop,
                                                colorFilter = cf,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Text(
                                        text = filterOption.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (active) Color.White else EditorSecondary
                                    )
                                }
                            }
                        }
                    }

                    PhotoEditorTab.CROP -> CropControlsPanel(
                        aspect = editState.cropAspect,
                        zoom = editState.cropZoom,
                        onSelectAspect = { commitState(editState.copy(cropAspect = it)) },
                        onZoomChange = { editState = editState.copy(cropZoom = it) },
                        onRotate = { commitState(editState.copy(rotationDegrees = (editState.rotationDegrees + 90) % 360)) },
                        onCentreFrame = { commitState(editState.copy(cropZoom = 1f)) }
                    )

                    PhotoEditorTab.TEXT -> {
                        val selectedOverlay = editState.textOverlays.firstOrNull { it.id == editState.selectedTextId }
                            ?: editState.textOverlays.lastOrNull()
                        TextEditorPanel(
                            selectedOverlay = selectedOverlay,
                            onTextChange = { text ->
                                if (selectedOverlay == null) {
                                    val fresh = TextOverlay(text = text)
                                    editState = editState.copy(textOverlays = listOf(fresh), selectedTextId = fresh.id)
                                } else {
                                    editState = editState.copy(
                                        textOverlays = editState.textOverlays.map {
                                            if (it.id == selectedOverlay.id) it.copy(text = text) else it
                                        }
                                    )
                                }
                            },
                            onAddOverlay = {
                                val fresh = TextOverlay(text = "Memory", normY = 0.35f)
                                commitState(
                                    editState.copy(
                                        textOverlays = editState.textOverlays + fresh,
                                        selectedTextId = fresh.id
                                    )
                                )
                            },
                            onDeleteOverlay = {
                                val target = selectedOverlay ?: return@TextEditorPanel
                                val remaining = editState.textOverlays.filterNot { it.id == target.id }
                                commitState(
                                    editState.copy(
                                        textOverlays = remaining,
                                        selectedTextId = remaining.lastOrNull()?.id
                                    )
                                )
                            },
                            onSelectStyle = { style ->
                                val target = selectedOverlay ?: return@TextEditorPanel
                                commitState(
                                    editState.copy(
                                        textOverlays = editState.textOverlays.map {
                                            if (it.id == target.id) it.copy(style = style) else it
                                        }
                                    )
                                )
                            },
                            onSelectColor = { argb ->
                                val target = selectedOverlay ?: return@TextEditorPanel
                                commitState(
                                    editState.copy(
                                        textOverlays = editState.textOverlays.map {
                                            if (it.id == target.id) it.copy(colorArgb = argb) else it
                                        }
                                    )
                                )
                            },
                            onToggleBox = {
                                val target = selectedOverlay ?: return@TextEditorPanel
                                commitState(
                                    editState.copy(
                                        textOverlays = editState.textOverlays.map {
                                            if (it.id == target.id) it.copy(hasBox = !it.hasBox) else it
                                        }
                                    )
                                )
                            },
                            onScaleChange = { scale ->
                                val target = selectedOverlay ?: return@TextEditorPanel
                                editState = editState.copy(
                                    textOverlays = editState.textOverlays.map {
                                        if (it.id == target.id) it.copy(scale = scale) else it
                                    }
                                )
                            }
                        )
                    }
                }
            }

            EditorBottomTabPill(
                tabs = listOf(
                    PhotoEditorTab.AUTO to stringResource(R.string.editor_tab_auto),
                    PhotoEditorTab.ADJUST to stringResource(R.string.editor_tab_adjust),
                    PhotoEditorTab.FILTERS to stringResource(R.string.editor_tab_filters),
                    PhotoEditorTab.CROP to stringResource(R.string.editor_tab_crop),
                    PhotoEditorTab.TEXT to stringResource(R.string.editor_tab_text)
                ),
                selected = activeTab,
                tagPrefix = "photo_tab",
                onSelect = { tab ->
                    activeTab = tab
                    if (tab == PhotoEditorTab.TEXT && editState.textOverlays.isEmpty()) {
                        val initial = TextOverlay(text = context.getString(R.string.editor_default_text))
                        commitState(editState.copy(textOverlays = listOf(initial), selectedTextId = initial.id))
                    }
                }
            )
        }
    }
}

@Composable
private fun EraserStrokeOverlay(
    strokes: List<EraserStroke>,
    activePoints: List<Offset>,
    activeFraction: Float
) {
    val brushColor = Color(0xFFE5C158).copy(alpha = 0.56f)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val minDim = minOf(size.width, size.height)
        fun drawStroke(points: List<Offset>, fraction: Float) {
            if (points.isEmpty()) return
            val radius = (fraction * minDim).coerceAtLeast(8f)
            if (points.size == 1) {
                val p = points.first()
                drawCircle(brushColor, radius = radius, center = Offset(p.x * size.width, p.y * size.height))
            } else {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(points.first().x * size.width, points.first().y * size.height)
                    points.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                }
                drawPath(
                    path = path,
                    color = brushColor,
                    style = Stroke(width = radius * 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
        strokes.forEach { drawStroke(it.points, it.brushFraction) }
        drawStroke(activePoints, activeFraction)
    }
}
