package com.symbiux.memory.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.symbiux.memory.data.editor.CropAspect
import com.symbiux.memory.data.editor.EDITOR_TEXT_SWATCHES
import com.symbiux.memory.data.editor.TextFontStyle
import com.symbiux.memory.data.editor.TextOverlay
import kotlin.math.roundToInt

// Shared dark palette for Photo, Eraser, and Video editors matching mockups 15–18.
val EditorBg = Color(0xFF0B1016)
val EditorSurface = Color(0xFF1A2430)
val EditorAccent = Color(0xFF1F4BFF)
val EditorAccentSoft = Color(0xFF8FA8FF)
val EditorSecondary = Color(0xFFAEBAC7)

@Composable
fun EditorTopBar(
    title: String,
    canUndo: Boolean,
    canRedo: Boolean,
    isSaving: Boolean,
    saveEnabled: Boolean = true,
    onClose: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSaveCopy: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Surface(
            onClick = onClose,
            shape = CircleShape,
            color = EditorSurface,
            modifier = Modifier
                .size(48.dp)
                .testTag("editor_close_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.editor_close),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Surface(
            onClick = onUndo,
            enabled = canUndo && !isSaving,
            shape = CircleShape,
            color = EditorSurface,
            modifier = Modifier
                .size(48.dp)
                .testTag("editor_undo_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = stringResource(R.string.editor_undo),
                    tint = if (canUndo) Color.White else EditorSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            onClick = onRedo,
            enabled = canRedo && !isSaving,
            shape = CircleShape,
            color = EditorSurface,
            modifier = Modifier
                .size(48.dp)
                .testTag("editor_redo_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = stringResource(R.string.editor_redo),
                    tint = if (canRedo) Color.White else EditorSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Button(
            onClick = onSaveCopy,
            enabled = saveEnabled && !isSaving,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = EditorAccent,
                contentColor = Color.White,
                disabledContainerColor = EditorSurface,
                disabledContentColor = EditorSecondary
            ),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("editor_save_copy_button")
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Text(
                    text = stringResource(R.string.editor_save_copy),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
fun <T> EditorBottomTabPill(
    tabs: List<Pair<T, String>>,
    selected: T,
    tagPrefix: String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = EditorSurface,
        modifier = modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 14.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            tabs.forEach { (tab, label) ->
                val active = tab == selected
                Surface(
                    onClick = { onSelect(tab) },
                    shape = RoundedCornerShape(50),
                    color = if (active) Color.White else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}_$label")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (active) EditorBg else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// Rule-of-thirds crop frame overlay matching 16-Edit-video.
@Composable
fun CropFrameOverlay(
    aspect: CropAspect,
    zoom: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val srcRatio = size.width / size.height.coerceAtLeast(1f)
        val targetRatio = aspect.ratio
        var frameW = size.width
        var frameH = size.height
        if (targetRatio != null) {
            if (srcRatio > targetRatio) {
                frameW = size.height * targetRatio
            } else {
                frameH = size.width / targetRatio
            }
        }
        val z = zoom.coerceIn(0.45f, 1f)
        frameW *= z
        frameH *= z
        val left = (size.width - frameW) / 2f
        val top = (size.height - frameH) / 2f
        val right = left + frameW
        val bottom = top + frameH

        // Dim outside crop rectangle.
        val dim = Color.Black.copy(alpha = 0.56f)
        drawRect(dim, Offset(0f, 0f), Size(size.width, top))
        drawRect(dim, Offset(0f, bottom), Size(size.width, size.height - bottom))
        drawRect(dim, Offset(0f, top), Size(left, frameH))
        drawRect(dim, Offset(right, top), Size(size.width - right, frameH))

        // Crisp border & thirds grid.
        drawRect(Color.White, Offset(left, top), Size(frameW, frameH), style = Stroke(width = 4f))
        val thirdW = frameW / 3f
        val thirdH = frameH / 3f
        for (i in 1..2) {
            drawLine(
                Color.White.copy(alpha = 0.55f),
                Offset(left + thirdW * i, top),
                Offset(left + thirdW * i, bottom),
                strokeWidth = 2f
            )
            drawLine(
                Color.White.copy(alpha = 0.55f),
                Offset(left, top + thirdH * i),
                Offset(right, top + thirdH * i),
                strokeWidth = 2f
            )
        }
    }
}

@Composable
fun CropControlsPanel(
    aspect: CropAspect,
    zoom: Float,
    onSelectAspect: (CropAspect) -> Unit,
    onZoomChange: (Float) -> Unit,
    onRotate: () -> Unit,
    onCentreFrame: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.editor_tab_crop),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            Text(
                text = stringResource(R.string.editor_crop_hint),
                style = MaterialTheme.typography.bodySmall,
                color = EditorSecondary
            )
        }

        Surface(shape = RoundedCornerShape(50), color = EditorSurface, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(4.dp)) {
                CropAspect.entries.forEach { option ->
                    val active = option == aspect
                    Surface(
                        onClick = { onSelectAspect(option) },
                        shape = RoundedCornerShape(50),
                        color = if (active) Color.White else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("editor_crop_${option.label}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (active) EditorBg else Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        EditorSliderRow(
            label = stringResource(R.string.editor_size),
            value = zoom,
            range = 0.5f..1.0f,
            valueText = "${(zoom * 100f).roundToInt()}%",
            onValueChange = onZoomChange
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onRotate,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = EditorSurface, contentColor = Color.White),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("editor_rotate_button")
            ) {
                Text(stringResource(R.string.editor_rotate), fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onCentreFrame,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = EditorSurface, contentColor = Color.White),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("editor_centre_button")
            ) {
                Text(stringResource(R.string.editor_centre_frame), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun TextOverlayLayer(
    overlays: List<TextOverlay>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onMove: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
        val hPx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)

        overlays.forEach { overlay ->
            if (overlay.text.isBlank()) return@forEach
            val isSelected = overlay.id == selectedId
            val fontFamily = when (overlay.style) {
                TextFontStyle.CLEAN, TextFontStyle.POSTER -> FontFamily.SansSerif
                TextFontStyle.CLASSIC, TextFontStyle.HAND -> FontFamily.Serif
            }
            val fontStyle = if (overlay.style == TextFontStyle.HAND) FontStyle.Italic else FontStyle.Normal
            val fontWeight = when (overlay.style) {
                TextFontStyle.POSTER -> FontWeight.ExtraBold
                TextFontStyle.CLEAN, TextFontStyle.HAND -> FontWeight.Bold
                TextFontStyle.CLASSIC -> FontWeight.Normal
            }
            val cx = (overlay.normX * wPx).roundToInt()
            val cy = (overlay.normY * hPx).roundToInt()
            val textColor = overlay.color
            val isLight = overlay.colorArgb == 0xFFFFFFFFL || overlay.colorArgb == 0xFFFFCC33L

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset { IntOffset(cx - (wPx * 0.35f).roundToInt(), cy - 42) }
                    .size(width = maxWidth * 0.7f, height = 84.dp)
                    .pointerInput(overlay.id, wPx, hPx) {
                        detectDragGestures(
                            onDragStart = { onSelect(overlay.id) },
                            onDrag = { change, drag ->
                                change.consume()
                                val nx = (overlay.normX + drag.x / wPx).coerceIn(0.1f, 0.9f)
                                val ny = (overlay.normY + drag.y / hPx).coerceIn(0.08f, 0.92f)
                                onMove(overlay.id, nx, ny)
                            }
                        )
                    }
                    .clickable { onSelect(overlay.id) }
            ) {
                val contentMod = Modifier
                    .then(
                        if (isSelected) {
                            Modifier.border(
                                width = 1.5.dp,
                                color = Color.White,
                                shape = RoundedCornerShape(14.dp)
                            )
                        } else Modifier
                    )
                    .then(
                        if (overlay.hasBox) {
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isLight) Color(0xCC101820) else Color(0xDCFFFFFF)
                                )
                        } else Modifier
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp)

                Text(
                    text = overlay.text,
                    fontFamily = fontFamily,
                    fontStyle = fontStyle,
                    fontWeight = fontWeight,
                    fontSize = (24f * overlay.scale.coerceIn(0.55f, 1.8f)).sp,
                    color = textColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = contentMod
                )
            }
        }
    }
}

// Text editing controls matching 18-Add-text.
@Composable
fun TextEditorPanel(
    selectedOverlay: TextOverlay?,
    onTextChange: (String) -> Unit,
    onAddOverlay: () -> Unit,
    onDeleteOverlay: () -> Unit,
    onSelectStyle: (TextFontStyle) -> Unit,
    onSelectColor: (Long) -> Unit,
    onToggleBox: () -> Unit,
    onScaleChange: (Float) -> Unit
) {
    val active = selectedOverlay ?: TextOverlay(text = "")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = active.text,
                onValueChange = onTextChange,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.editor_text_hint), color = EditorSecondary) },
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = EditorSecondary,
                    unfocusedBorderColor = EditorSurface,
                    focusedContainerColor = EditorBg,
                    unfocusedContainerColor = EditorBg
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("editor_text_input")
            )
            Surface(
                onClick = onAddOverlay,
                shape = CircleShape,
                color = EditorSurface,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("editor_text_add_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.editor_text_add), tint = Color.White)
                }
            }
            Surface(
                onClick = onDeleteOverlay,
                enabled = selectedOverlay != null,
                shape = CircleShape,
                color = EditorSurface,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("editor_text_delete_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = if (selectedOverlay != null) Color.White else EditorSecondary.copy(alpha = 0.4f)
                    )
                }
            }
        }

        // Font styles: Clean, Classic, Hand, Poster.
        Surface(shape = RoundedCornerShape(50), color = EditorSurface, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(4.dp)) {
                TextFontStyle.entries.forEach { style ->
                    val isSelected = active.style == style
                    Surface(
                        onClick = { onSelectStyle(style) },
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) Color.White else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("editor_text_style_${style.label}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) EditorBg else Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Color swatches + Box pill.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                EDITOR_TEXT_SWATCHES.forEach { argb ->
                    val isSelected = active.colorArgb == argb
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { onSelectColor(argb) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (isSelected) 3.dp else 1.5.dp,
                                    color = if (isSelected) EditorAccentSoft else Color.White.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }
            Surface(
                onClick = onToggleBox,
                shape = RoundedCornerShape(50),
                color = if (active.hasBox) Color.White else EditorSurface,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("editor_text_box_toggle")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 18.dp)) {
                    Text(
                        text = stringResource(R.string.editor_text_box),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (active.hasBox) EditorBg else Color.White
                    )
                }
            }
        }

        EditorSliderRow(
            label = stringResource(R.string.editor_size),
            value = active.scale,
            range = 0.5f..1.8f,
            valueText = "",
            onValueChange = onScaleChange
        )
    }
}

@Composable
fun EditorSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            modifier = Modifier.width(82.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = EditorAccentSoft,
                activeTrackColor = EditorAccentSoft,
                inactiveTrackColor = EditorSurface
            ),
            modifier = Modifier.weight(1f)
        )
        if (valueText.isNotEmpty()) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = EditorSecondary
            )
        }
    }
}
