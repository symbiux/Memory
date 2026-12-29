package com.symbiux.memory.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.symbiux.memory.data.media.GalleryRow
import com.symbiux.memory.data.media.MediaDateGrouper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Lightweight index entry mapping a date header or section row index to its floating pill label.
data class DateScrollMarker(
    val rowIndex: Int,
    val label: String
)

typealias SectionScrollMarker = DateScrollMarker

fun buildDateScrollMarkers(rows: List<GalleryRow>): List<DateScrollMarker> {
    if (rows.isEmpty()) return emptyList()
    val markers = ArrayList<DateScrollMarker>(rows.size / 6 + 1)
    rows.forEachIndexed { index, row ->
        if (row is GalleryRow.Header && row.localDate != null) {
            markers.add(
                DateScrollMarker(
                    rowIndex = index,
                    label = MediaDateGrouper.formatScrollbarDate(row.localDate)
                )
            )
        }
    }
    return markers
}

/** Binary search lookup for the nearest section/date marker at or before [targetIndex]. */
fun findNearestScrollMarkerLabel(markers: List<DateScrollMarker>, targetIndex: Int): String {
    if (markers.isEmpty()) return ""
    var low = 0
    var high = markers.lastIndex
    var best = 0
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (markers[mid].rowIndex <= targetIndex) {
            best = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return markers[best].label
}

// Vertical date-based fast scrollbar synced with a LazyGridState.
// Displays dates like "3-Dec-26" while scrolling or dragging, fires subtle haptic ticks
// when crossing date markers, and jumps smoothly across thousands of photos.
@Composable
fun DateScrollbar(
    gridState: LazyGridState,
    rows: List<GalleryRow>,
    modifier: Modifier = Modifier,
    topPaddingDp: Int = 8,
    bottomPaddingDp: Int = 96,
    showTrackAlways: Boolean = false
) {
    if (rows.size < 6) return

    val markers = remember(rows) { buildDateScrollMarkers(rows) }
    val totalItems = rows.size
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    var trackHeightPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var showIndicator by remember { mutableStateOf(false) }
    var lastHapticLabel by remember { mutableStateOf("") }

    val thumbHeightPx = with(density) { 44.dp.toPx() }
    val maxOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)

    // Scroll progress synchronized with the LazyGridState (fast O(1) lookup).
    val scrollFraction by remember(totalItems) {
        derivedStateOf {
            if (totalItems <= 1) return@derivedStateOf 0f
            val visible = gridState.layoutInfo.visibleItemsInfo
            val lastVisibleIdx = visible.lastOrNull()?.index ?: 0
            val firstIdx = gridState.firstVisibleItemIndex
            val denom = (totalItems - (lastVisibleIdx - firstIdx).coerceAtLeast(1)).coerceAtLeast(1)
            (firstIdx.toFloat() / denom.toFloat()).coerceIn(0f, 1f)
        }
    }

    val currentDateLabel by remember(markers, totalItems) {
        derivedStateOf {
            if (markers.isEmpty()) return@derivedStateOf ""
            val targetRow = if (isDragging) {
                (dragFraction * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
            } else {
                gridState.firstVisibleItemIndex.coerceIn(0, totalItems - 1)
            }
            findNearestScrollMarkerLabel(markers, targetRow)
        }
    }

    LaunchedEffect(isDragging, currentDateLabel) {
        if (isDragging && currentDateLabel.isNotEmpty() && currentDateLabel != lastHapticLabel) {
            lastHapticLabel = currentDateLabel
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else if (!isDragging) {
            lastHapticLabel = ""
        }
    }

    val isScrolling = gridState.isScrollInProgress
    LaunchedEffect(isScrolling, isDragging) {
        if (isScrolling || isDragging) {
            showIndicator = true
        } else {
            delay(900L)
            showIndicator = false
        }
    }

    val activeFraction = { if (isDragging) dragFraction else scrollFraction }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topPaddingDp.dp, bottom = bottomPaddingDp.dp)
    ) {
        // Floating date pill beside the thumb while scrolling or dragging.
        AnimatedVisibility(
            visible = showIndicator && currentDateLabel.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 36.dp)
                .offset {
                    val y = (activeFraction() * maxOffsetPx).roundToInt()
                    IntOffset(0, (y - 4).coerceAtLeast(0))
                }
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.94f),
                shadowElevation = 4.dp,
                modifier = Modifier.testTag("date_scrollbar_bubble")
            ) {
                Text(
                    text = currentDateLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // Right-edge draggable track (48dp wide hit area for effortless thumb dragging).
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(48.dp)
                .onSizeChanged { trackHeightPx = it.height.toFloat() }
                .pointerInput(totalItems, maxOffsetPx) {
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            showIndicator = true
                            val f = ((startOffset.y - thumbHeightPx / 2f) / maxOffsetPx).coerceIn(0f, 1f)
                            dragFraction = f
                            val targetRow = (f * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                            scope.launch { gridState.scrollToItem(targetRow) }
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val f = ((change.position.y - thumbHeightPx / 2f) / maxOffsetPx).coerceIn(0f, 1f)
                            dragFraction = f
                            val targetRow = (f * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                            scope.launch { gridState.scrollToItem(targetRow) }
                        }
                    )
                }
                .testTag("date_scrollbar_track")
        ) {
            AnimatedVisibility(
                visible = showTrackAlways || showIndicator || isDragging,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 6.dp)
                    .offset {
                        IntOffset(0, (activeFraction() * maxOffsetPx).roundToInt())
                    }
            ) {
                Box(
                    modifier = Modifier
                        .width(if (isDragging) 8.dp else 6.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isDragging) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Gray.copy(alpha = 0.72f)
                            }
                        )
                        .testTag("date_scrollbar_thumb")
                )
            }
        }
    }
}

/**
 * Vertical section fast scrollbar for LazyColumn lists (e.g., Albums tab sections).
 * Displays a live section pill ("Stories", "Sorted for you", "Device folders", "My albums", etc.)
 * and jumps smoothly to any section with subtle haptic feedback.
 */
@Composable
fun SectionScrollbar(
    listState: LazyListState,
    totalItems: Int,
    markers: List<SectionScrollMarker>,
    modifier: Modifier = Modifier,
    topPaddingDp: Int = 8,
    bottomPaddingDp: Int = 96,
    trackTestTag: String = "section_scrollbar_track",
    bubbleTestTag: String = "section_scrollbar_bubble",
    thumbTestTag: String = "section_scrollbar_thumb"
) {
    if (totalItems < 2 || markers.isEmpty()) return

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    var trackHeightPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var showIndicator by remember { mutableStateOf(false) }
    var lastHapticLabel by remember { mutableStateOf("") }

    val thumbHeightPx = with(density) { 44.dp.toPx() }
    val maxOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)

    val scrollFraction by remember(totalItems) {
        derivedStateOf {
            if (totalItems <= 1) return@derivedStateOf 0f
            val visible = listState.layoutInfo.visibleItemsInfo
            val lastVisibleIdx = visible.lastOrNull()?.index ?: 0
            val firstIdx = listState.firstVisibleItemIndex
            val denom = (totalItems - (lastVisibleIdx - firstIdx).coerceAtLeast(1)).coerceAtLeast(1)
            (firstIdx.toFloat() / denom.toFloat()).coerceIn(0f, 1f)
        }
    }

    val currentLabel by remember(markers, totalItems) {
        derivedStateOf {
            val targetIdx = if (isDragging) {
                (dragFraction * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
            } else {
                listState.firstVisibleItemIndex.coerceIn(0, totalItems - 1)
            }
            findNearestScrollMarkerLabel(markers, targetIdx)
        }
    }

    LaunchedEffect(isDragging, currentLabel) {
        if (isDragging && currentLabel.isNotEmpty() && currentLabel != lastHapticLabel) {
            lastHapticLabel = currentLabel
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else if (!isDragging) {
            lastHapticLabel = ""
        }
    }

    val isScrolling = listState.isScrollInProgress
    LaunchedEffect(isScrolling, isDragging) {
        if (isScrolling || isDragging) {
            showIndicator = true
        } else {
            delay(900L)
            showIndicator = false
        }
    }

    val activeFraction = { if (isDragging) dragFraction else scrollFraction }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topPaddingDp.dp, bottom = bottomPaddingDp.dp)
    ) {
        AnimatedVisibility(
            visible = showIndicator && currentLabel.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 36.dp)
                .offset {
                    val y = (activeFraction() * maxOffsetPx).roundToInt()
                    IntOffset(0, (y - 4).coerceAtLeast(0))
                }
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.94f),
                shadowElevation = 4.dp,
                modifier = Modifier.testTag(bubbleTestTag)
            ) {
                Text(
                    text = currentLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(48.dp)
                .onSizeChanged { trackHeightPx = it.height.toFloat() }
                .pointerInput(totalItems, maxOffsetPx) {
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            showIndicator = true
                            val f = ((startOffset.y - thumbHeightPx / 2f) / maxOffsetPx).coerceIn(0f, 1f)
                            dragFraction = f
                            val target = (f * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                            scope.launch { listState.scrollToItem(target) }
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val f = ((change.position.y - thumbHeightPx / 2f) / maxOffsetPx).coerceIn(0f, 1f)
                            dragFraction = f
                            val target = (f * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                            scope.launch { listState.scrollToItem(target) }
                        }
                    )
                }
                .testTag(trackTestTag)
        ) {
            AnimatedVisibility(
                visible = showIndicator || isDragging,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 6.dp)
                    .offset {
                        IntOffset(0, (activeFraction() * maxOffsetPx).roundToInt())
                    }
            ) {
                Box(
                    modifier = Modifier
                        .width(if (isDragging) 8.dp else 6.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isDragging) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Gray.copy(alpha = 0.72f)
                            }
                        )
                        .testTag(thumbTestTag)
                )
            }
        }
    }
}

/**
 * Vertical fast scrollbar for a LazyVerticalGrid using custom section/letter markers
 * (e.g., Places city list or Month overview).
 */
@Composable
fun GridMarkerScrollbar(
    gridState: LazyGridState,
    totalItems: Int,
    markers: List<SectionScrollMarker>,
    modifier: Modifier = Modifier,
    topPaddingDp: Int = 8,
    bottomPaddingDp: Int = 32,
    trackTestTag: String = "grid_marker_scrollbar_track",
    bubbleTestTag: String = "grid_marker_scrollbar_bubble",
    thumbTestTag: String = "grid_marker_scrollbar_thumb"
) {
    if (totalItems < 4 || markers.isEmpty()) return

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    var trackHeightPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var showIndicator by remember { mutableStateOf(false) }
    var lastHapticLabel by remember { mutableStateOf("") }

    val thumbHeightPx = with(density) { 44.dp.toPx() }
    val maxOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)

    val scrollFraction by remember(totalItems) {
        derivedStateOf {
            if (totalItems <= 1) return@derivedStateOf 0f
            val visible = gridState.layoutInfo.visibleItemsInfo
            val lastVisibleIdx = visible.lastOrNull()?.index ?: 0
            val firstIdx = gridState.firstVisibleItemIndex
            val denom = (totalItems - (lastVisibleIdx - firstIdx).coerceAtLeast(1)).coerceAtLeast(1)
            (firstIdx.toFloat() / denom.toFloat()).coerceIn(0f, 1f)
        }
    }

    val currentLabel by remember(markers, totalItems) {
        derivedStateOf {
            val targetIdx = if (isDragging) {
                (dragFraction * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
            } else {
                gridState.firstVisibleItemIndex.coerceIn(0, totalItems - 1)
            }
            findNearestScrollMarkerLabel(markers, targetIdx)
        }
    }

    LaunchedEffect(isDragging, currentLabel) {
        if (isDragging && currentLabel.isNotEmpty() && currentLabel != lastHapticLabel) {
            lastHapticLabel = currentLabel
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else if (!isDragging) {
            lastHapticLabel = ""
        }
    }

    val isScrolling = gridState.isScrollInProgress
    LaunchedEffect(isScrolling, isDragging) {
        if (isScrolling || isDragging) {
            showIndicator = true
        } else {
            delay(900L)
            showIndicator = false
        }
    }

    val activeFraction = { if (isDragging) dragFraction else scrollFraction }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topPaddingDp.dp, bottom = bottomPaddingDp.dp)
    ) {
        AnimatedVisibility(
            visible = showIndicator && currentLabel.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 36.dp)
                .offset {
                    val y = (activeFraction() * maxOffsetPx).roundToInt()
                    IntOffset(0, (y - 4).coerceAtLeast(0))
                }
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.94f),
                shadowElevation = 4.dp,
                modifier = Modifier.testTag(bubbleTestTag)
            ) {
                Text(
                    text = currentLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(48.dp)
                .onSizeChanged { trackHeightPx = it.height.toFloat() }
                .pointerInput(totalItems, maxOffsetPx) {
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            showIndicator = true
                            val f = ((startOffset.y - thumbHeightPx / 2f) / maxOffsetPx).coerceIn(0f, 1f)
                            dragFraction = f
                            val target = (f * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                            scope.launch { gridState.scrollToItem(target) }
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val f = ((change.position.y - thumbHeightPx / 2f) / maxOffsetPx).coerceIn(0f, 1f)
                            dragFraction = f
                            val target = (f * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                            scope.launch { gridState.scrollToItem(target) }
                        }
                    )
                }
                .testTag(trackTestTag)
        ) {
            AnimatedVisibility(
                visible = showIndicator || isDragging,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 6.dp)
                    .offset {
                        IntOffset(0, (activeFraction() * maxOffsetPx).roundToInt())
                    }
            ) {
                Box(
                    modifier = Modifier
                        .width(if (isDragging) 8.dp else 6.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isDragging) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Gray.copy(alpha = 0.72f)
                            }
                        )
                        .testTag(thumbTestTag)
                )
            }
        }
    }
}
