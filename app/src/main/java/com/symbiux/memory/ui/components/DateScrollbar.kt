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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.symbiux.memory.data.media.GalleryRow
import com.symbiux.memory.data.media.MediaDateGrouper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Lightweight index entry mapping a date header row index to its formatted scrollbar label (e.g. 3-Dec-26).
data class DateScrollMarker(
    val rowIndex: Int,
    val label: String
)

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

// Vertical date-based fast scrollbar synced with a LazyGridState.
// Displays dates like "3-Dec-26" and "4-Jan-26" while scrolling or dragging,
// and jumps smoothly across thousands of photos using binary search on date markers.
@Composable
fun DateScrollbar(
    gridState: LazyGridState,
    rows: List<GalleryRow>,
    modifier: Modifier = Modifier,
    topPaddingDp: Int = 8,
    bottomPaddingDp: Int = 96
) {
    if (rows.size < 12) return

    val markers = remember(rows) { buildDateScrollMarkers(rows) }
    val totalItems = rows.size
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var trackHeightPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var showIndicator by remember { mutableStateOf(false) }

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

    val activeFraction = if (isDragging) dragFraction else scrollFraction

    // Find the nearest date marker at or before the current row index using binary search (O(log M)).
    val currentDateLabel by remember(markers, totalItems) {
        derivedStateOf {
            if (markers.isEmpty()) return@derivedStateOf ""
            val targetRow = if (isDragging) {
                (dragFraction * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
            } else {
                gridState.firstVisibleItemIndex.coerceIn(0, totalItems - 1)
            }
            findNearestMarkerLabel(markers, targetRow)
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

    val thumbOffsetY = (activeFraction * maxOffsetPx).roundToInt()

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topPaddingDp.dp, bottom = bottomPaddingDp.dp)
    ) {
        // Floating date pill beside the thumb (e.g. "3-Dec-26") while scrolling or dragging.
        AnimatedVisibility(
            visible = showIndicator && currentDateLabel.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 36.dp)
                .offset { IntOffset(0, (thumbOffsetY - 4).coerceAtLeast(0)) }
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
                visible = showIndicator || isDragging,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 6.dp)
                    .offset { IntOffset(0, thumbOffsetY) }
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

private fun findNearestMarkerLabel(markers: List<DateScrollMarker>, rowIndex: Int): String {
    var low = 0
    var high = markers.lastIndex
    var best = 0
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (markers[mid].rowIndex <= rowIndex) {
            best = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return markers[best].label
}
