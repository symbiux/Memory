package com.symbiux.memory.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.symbiux.memory.data.media.MonthGridRow
import com.symbiux.memory.ui.theme.FloatingPillDark
import com.symbiux.memory.ui.theme.GridDensity
import kotlinx.coroutines.delay

// Reusable multi-touch pinch detector for All Photos, folders, and albums.
// Observes only 2+ pointer gestures on Initial pass so single-finger scrolling,
// pull-down-to-vault, and long-press drag selection stay completely unaffected.
@Composable
fun PinchZoomGridContainer(
    density: GridDensity,
    enabled: Boolean = true,
    onDensityChange: (GridDensity) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val currentDensity by rememberUpdatedState(density)
    val latestOnChange by rememberUpdatedState(onDensityChange)

    var showPill by remember { mutableStateOf(false) }
    var pillDensity by remember { mutableStateOf(density) }
    var accumulatedScale by remember { mutableFloatStateOf(1f) }
    var isPinching by remember { mutableStateOf(false) }

    LaunchedEffect(density, isPinching) {
        if (isPinching) {
            pillDensity = density
            showPill = true
        } else if (showPill) {
            delay(850L)
            showPill = false
        }
    }

    Box(
        modifier = modifier
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var pinchActive = false
                    accumulatedScale = 1f
                    do {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            pinchActive = true
                            isPinching = true
                            val zoom = event.calculateZoom()
                            if (zoom != 1f && zoom.isFinite()) {
                                accumulatedScale *= zoom
                                // Pinch out (> 1.28) -> fewer, larger tiles
                                if (accumulatedScale >= 1.28f) {
                                    val next = currentDensity.stepLarger()
                                    if (next != currentDensity) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        pillDensity = next
                                        showPill = true
                                        latestOnChange(next)
                                    }
                                    accumulatedScale = 1f
                                } else if (accumulatedScale <= 0.78f) {
                                    // Pinch in (< 0.78) -> more, denser tiles -> Month view
                                    val next = currentDensity.stepDenser()
                                    if (next != currentDensity) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        pillDensity = next
                                        showPill = true
                                        latestOnChange(next)
                                    }
                                    accumulatedScale = 1f
                                }
                            }
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (pinchActive) {
                        accumulatedScale = 1f
                        isPinching = false
                    }
                }
            }
    ) {
        content()

        AnimatedVisibility(
            visible = showPill,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = FloatingPillDark.copy(alpha = 0.92f),
                shadowElevation = 4.dp,
                modifier = Modifier.testTag("grid_density_pill")
            ) {
                Text(
                    text = if (pillDensity.isMonthView) {
                        stringResource(R.string.grid_density_month)
                    } else {
                        stringResource(R.string.grid_density_columns, pillDensity.columns)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

// Compact Month grid grouped under bold year headers.
// Tapping any month tile switches back to 3-column grid anchored at that month's first item.
@Composable
fun CompactMonthGrid(
    rows: List<MonthGridRow>,
    gridState: LazyGridState,
    cornerRadius: androidx.compose.ui.unit.Dp,
    contentPadding: PaddingValues,
    onMonthClick: (MonthGridRow.MonthTile) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isFastScrolling = rememberFastScrollActive(gridState, itemJumpThreshold = 4)

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(3),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("month_view_grid")
    ) {
        items(
            items = rows,
            key = { it.stableKey },
            contentType = { row ->
                when (row) {
                    is MonthGridRow.YearHeader -> "year_header"
                    is MonthGridRow.MonthTile -> "month_tile"
                }
            },
            span = { row ->
                when (row) {
                    is MonthGridRow.YearHeader -> GridItemSpan(maxLineSpan)
                    is MonthGridRow.MonthTile -> GridItemSpan(1)
                }
            }
        ) { row ->
            when (row) {
                is MonthGridRow.YearHeader -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp, bottom = 4.dp, start = 2.dp, end = 2.dp)
                ) {
                    Text(
                        text = row.labelOverride ?: row.year.toString(),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("month_year_header_${row.year}")
                    )
                    Text(
                        text = stringResource(R.string.grid_items_count, row.itemCount),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is MonthGridRow.MonthTile -> {
                    val cover = row.coverItem
                    val imageRequest = remember(cover?.uri, cover?.isVideo, isFastScrolling) {
                        cover?.let {
                            ImageRequest.Builder(context)
                                .data(it.uri)
                                .size(320)
                                .apply { if (it.isVideo) videoFrameMillis(500) }
                                .applyScrollThrottle(isFastScrolling)
                                .build()
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.92f)
                            .clip(RoundedCornerShape(cornerRadius.coerceAtLeast(10.dp)))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onMonthClick(row) }
                            .testTag("month_tile_${row.year}_${row.month}")
                    ) {
                        if (imageRequest != null) {
                            AsyncImage(
                                model = imageRequest,
                                contentDescription = row.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.68f)
                                        )
                                    )
                                )
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = row.label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "%,d".format(row.itemCount),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
