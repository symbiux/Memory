package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.symbiux.memory.data.editor.EditHistory
import com.symbiux.memory.data.editor.EditorSaver
import com.symbiux.memory.data.editor.SaveCopyResult
import com.symbiux.memory.data.editor.TextOverlay
import com.symbiux.memory.data.editor.VIDEO_SPEED_OPTIONS
import com.symbiux.memory.data.editor.VideoEditState
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.media.formatDuration
import kotlinx.coroutines.launch

private enum class VideoEditorTab {
    TRIM,
    CROP,
    TEXT,
    SPEED
}

// Video Editor matching 16-Edit-video mockup (Trim, Crop, Text, Speed).
// Saves a brand-new trimmed/rotated MP4 copy via built-in MediaExtractor + MediaMuxer.
@Composable
fun VideoEditorScreen(
    item: MediaItem,
    onSavedCopy: (displayName: String, note: String?) -> Unit,
    onShowMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val durationMs = item.durationMillis.coerceAtLeast(1_000L)

    val history = remember { EditHistory(VideoEditState(trimStartMs = 0L, trimEndMs = durationMs)) }
    var editState by remember { mutableStateOf(history.current) }
    var historyTick by remember { mutableIntStateOf(0) }
    var activeTab by remember { mutableStateOf(VideoEditorTab.CROP) }
    var isSaving by remember { mutableStateOf(false) }

    fun commitState(next: VideoEditState) {
        history.push(next)
        editState = history.current
        historyTick++
    }

    fun saveCopy() {
        isSaving = true
        scope.launch {
            val result = EditorSaver.saveTrimmedVideoCopy(
                context = context,
                sourceUri = item.uri,
                originalName = item.displayName,
                editState = editState
            )
            isSaving = false
            when (result) {
                is SaveCopyResult.Success -> onSavedCopy(result.displayName, result.note)
                is SaveCopyResult.Failed -> onShowMessage(result.reason)
            }
        }
    }

    val previewFrameMillis = editState.trimStartMs.coerceAtLeast(500L)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorBg)
            .testTag("screen_video_editor")
    ) {
        EditorTopBar(
            title = stringResource(R.string.editor_video_title),
            canUndo = historyTick >= 0 && history.canUndo,
            canRedo = historyTick >= 0 && history.canRedo,
            isSaving = isSaving,
            onClose = onClose,
            onUndo = {
                editState = history.undo()
                historyTick++
            },
            onRedo = {
                editState = history.redo()
                historyTick++
            },
            onSaveCopy = ::saveCopy
        )

        // Central video frame preview with rule-of-thirds crop overlay matching 16-Edit-video.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(EditorBg)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = editState.rotationDegrees.toFloat()
                    }
            ) {
                val request = remember(item.uri, previewFrameMillis) {
                    ImageRequest.Builder(context)
                        .data(item.uri)
                        .videoFrameMillis(previewFrameMillis)
                        .build()
                }
                SubcomposeAsyncImage(
                    model = request,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (activeTab == VideoEditorTab.CROP) {
                    CropFrameOverlay(aspect = editState.cropAspect, zoom = editState.cropZoom)
                }
                if (editState.textOverlays.isNotEmpty()) {
                    TextOverlayLayer(
                        overlays = editState.textOverlays,
                        selectedId = if (activeTab == VideoEditorTab.TEXT) editState.selectedTextId else null,
                        onSelect = { id -> editState = editState.copy(selectedTextId = id) },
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
        }

        // Active tool controls.
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(EditorBg)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            when (activeTab) {
                VideoEditorTab.TRIM -> {
                    val rangeStart = editState.trimStartMs.toFloat().coerceIn(0f, durationMs.toFloat())
                    val rangeEnd = editState.trimEndMs.toFloat().coerceIn(rangeStart, durationMs.toFloat())
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.editor_tab_trim),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "${formatDuration(rangeStart.toLong())} → ${formatDuration(rangeEnd.toLong())}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = EditorSecondary
                        )
                    }
                    RangeSlider(
                        value = rangeStart..rangeEnd,
                        onValueChange = { next ->
                            val startMs = next.start.toLong()
                            val endMs = next.endInclusive.toLong().coerceAtLeast(startMs + 500L)
                            editState = editState.copy(trimStartMs = startMs, trimEndMs = endMs.coerceAtMost(durationMs))
                        },
                        valueRange = 0f..durationMs.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = EditorAccentSoft,
                            activeTrackColor = EditorAccentSoft,
                            inactiveTrackColor = EditorSurface
                        ),
                        modifier = Modifier.testTag("video_trim_slider")
                    )
                    Text(
                        text = stringResource(
                            R.string.editor_video_trim_length,
                            formatDuration((editState.trimEndMs - editState.trimStartMs).coerceAtLeast(0L))
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = EditorSecondary
                    )
                }

                VideoEditorTab.CROP -> CropControlsPanel(
                    aspect = editState.cropAspect,
                    zoom = editState.cropZoom,
                    onSelectAspect = { commitState(editState.copy(cropAspect = it)) },
                    onZoomChange = { editState = editState.copy(cropZoom = it) },
                    onRotate = { commitState(editState.copy(rotationDegrees = (editState.rotationDegrees + 90) % 360)) },
                    onCentreFrame = { commitState(editState.copy(cropZoom = 1f)) }
                )

                VideoEditorTab.TEXT -> {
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
                            val fresh = TextOverlay(text = "Clip title", normY = 0.3f)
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
                            commitState(editState.copy(textOverlays = remaining, selectedTextId = remaining.lastOrNull()?.id))
                        },
                        onSelectStyle = { style ->
                            val target = selectedOverlay ?: return@TextEditorPanel
                            commitState(editState.copy(textOverlays = editState.textOverlays.map {
                                if (it.id == target.id) it.copy(style = style) else it
                            }))
                        },
                        onSelectColor = { argb ->
                            val target = selectedOverlay ?: return@TextEditorPanel
                            commitState(editState.copy(textOverlays = editState.textOverlays.map {
                                if (it.id == target.id) it.copy(colorArgb = argb) else it
                            }))
                        },
                        onToggleBox = {
                            val target = selectedOverlay ?: return@TextEditorPanel
                            commitState(editState.copy(textOverlays = editState.textOverlays.map {
                                if (it.id == target.id) it.copy(hasBox = !it.hasBox) else it
                            }))
                        },
                        onScaleChange = { scale ->
                            val target = selectedOverlay ?: return@TextEditorPanel
                            editState = editState.copy(textOverlays = editState.textOverlays.map {
                                if (it.id == target.id) it.copy(scale = scale) else it
                            })
                        }
                    )
                }

                VideoEditorTab.SPEED -> {
                    Text(
                        text = stringResource(R.string.editor_tab_speed),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Surface(shape = RoundedCornerShape(50), color = EditorSurface, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            VIDEO_SPEED_OPTIONS.forEach { spd ->
                                val active = editState.speed == spd
                                val label = if (spd % 1f == 0f) "${spd.toInt()}×" else "${spd}×"
                                Surface(
                                    onClick = { commitState(editState.copy(speed = spd)) },
                                    shape = RoundedCornerShape(50),
                                    color = if (active) Color.White else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("video_speed_$label")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (active) EditorBg else Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.editor_video_speed_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = EditorSecondary
                    )
                }
            }
        }

        EditorBottomTabPill(
            tabs = listOf(
                VideoEditorTab.TRIM to stringResource(R.string.editor_tab_trim),
                VideoEditorTab.CROP to stringResource(R.string.editor_tab_crop),
                VideoEditorTab.TEXT to stringResource(R.string.editor_tab_text),
                VideoEditorTab.SPEED to stringResource(R.string.editor_tab_speed)
            ),
            selected = activeTab,
            tagPrefix = "video_tab",
            onSelect = { tab ->
                activeTab = tab
                if (tab == VideoEditorTab.TEXT && editState.textOverlays.isEmpty()) {
                    val initial = TextOverlay(text = context.getString(R.string.editor_default_video_text))
                    commitState(editState.copy(textOverlays = listOf(initial), selectedTextId = initial.id))
                }
            }
        )
    }
}
