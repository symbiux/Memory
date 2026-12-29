package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.symbiux.memory.data.media.GalleryRow
import com.symbiux.memory.data.media.MediaAccessState
import com.symbiux.memory.data.media.MediaCounts
import com.symbiux.memory.data.media.MediaDateGrouper
import com.symbiux.memory.data.media.MediaFilter
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.media.SelectionGroupMode
import com.symbiux.memory.data.media.SelectionTypeFilter
import com.symbiux.memory.data.media.formatDuration
import com.symbiux.memory.data.media.formatSelectionSummary
import com.symbiux.memory.ui.components.CircularIconButton
import com.symbiux.memory.ui.components.CompactMonthGrid
import com.symbiux.memory.ui.components.DateScrollbar
import com.symbiux.memory.ui.components.PinchZoomGridContainer
import com.symbiux.memory.ui.components.SelectionRangeHelper
import com.symbiux.memory.ui.components.ShareMenuCard
import com.symbiux.memory.ui.components.applyScrollThrottle
import com.symbiux.memory.ui.components.rememberFastScrollActive
import com.symbiux.memory.ui.theme.CustomizeSettings
import com.symbiux.memory.ui.theme.FloatingPillDark
import com.symbiux.memory.ui.theme.FloatingPillLight
import com.symbiux.memory.ui.theme.GridDensity
import com.symbiux.memory.ui.theme.LocalIsDarkTheme
import com.symbiux.memory.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Photos screen styled after 01-Photos (Light) & 19-Photos-dark (Dark),
// plus hold-to-select mode matching 13-After-holding-a-photo (no Select button!).
@Composable
fun GalleryScreen(
    accessState: MediaAccessState,
    items: List<MediaItem>,
    counts: MediaCounts,
    favouriteIds: Set<Long>,
    placeNames: Map<Long, String>,
    activeFilter: MediaFilter,
    searchQuery: String,
    customize: CustomizeSettings,
    selectedIds: Set<Long>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    hasMorePages: Boolean,
    onRequestAccess: () -> Unit,
    onOpenAppSettings: () -> Unit = {},
    onFilterChange: (MediaFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onLoadMore: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenItem: (index: Int, sourceBounds: Rect?) -> Unit,
    onOpenMediaItem: ((item: MediaItem, orderedItems: List<MediaItem>, sourceBounds: Rect?) -> Unit)? = null,
    onSelectionChange: (Set<Long>) -> Unit,
    onSelectionShareAnotherPhone: () -> Unit = {},
    onSelectionShareOtherApps: () -> Unit = {},
    onSelectionAddToAlbum: () -> Unit,
    onSelectionHide: () -> Unit = {},
    onSelectionFavourite: () -> Unit,
    onSelectionCleanMetadata: () -> Unit = {},
    onSelectionDelete: () -> Unit,
    onPullOpenVault: () -> Unit = {},
    onGridDensityChange: (GridDensity) -> Unit = {},
    mediaRevision: Map<Long, Int> = emptyMap(),
    scrollToMediaId: Long? = null,
    onScrollToMediaHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isSelectionMode = selectedIds.isNotEmpty()
    val reduceMotion = LocalReduceMotion.current
    val gridDensity = if (isSelectionMode && customize.gridDensity.isMonthView) {
        GridDensity.from(customize.photosPerRow, false)
    } else {
        customize.gridDensity
    }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var selectionGroupMode by rememberSaveable { mutableStateOf(SelectionGroupMode.DATE) }
    var selectionTypeFilter by rememberSaveable { mutableStateOf(SelectionTypeFilter.ALL) }
    var pendingAnchorMediaId by remember { mutableStateOf<Long?>(null) }

    BackHandler(enabled = isSelectionMode) {
        onSelectionChange(emptySet())
    }

    val todayLabel = stringResource(R.string.date_today)
    val yesterdayLabel = stringResource(R.string.date_yesterday)
    val unknownPlaceLabel = stringResource(R.string.place_unknown)

    // In selection mode, honor the All / Photos / Videos pill inside the selection bar.
    val displayedItems = remember(items, isSelectionMode, selectionTypeFilter) {
        if (!isSelectionMode) {
            items
        } else {
            when (selectionTypeFilter) {
                SelectionTypeFilter.ALL -> items
                SelectionTypeFilter.PHOTOS -> items.filter { !it.isVideo }
                SelectionTypeFilter.VIDEOS -> items.filter { it.isVideo }
            }
        }
    }

    val canonicalDisplayed = remember(displayedItems, customize.sortOrder) {
        MediaDateGrouper.sortItems(displayedItems, customize.sortOrder)
    }

    val rows = remember(canonicalDisplayed, todayLabel, yesterdayLabel, placeNames, isSelectionMode, selectionGroupMode, unknownPlaceLabel, customize.sortOrder) {
        if (isSelectionMode && selectionGroupMode == SelectionGroupMode.LOCATION) {
            MediaDateGrouper.groupByLocation(canonicalDisplayed, placeNames, unknownPlaceLabel)
        } else if (customize.sortOrder == com.symbiux.memory.ui.theme.MediaSortOrder.NEWEST ||
            customize.sortOrder == com.symbiux.memory.ui.theme.MediaSortOrder.OLDEST
        ) {
            MediaDateGrouper.groupByDayMonthYear(
                items = canonicalDisplayed,
                todayLabel = todayLabel,
                yesterdayLabel = yesterdayLabel,
                placeNames = placeNames
            )
        } else {
            canonicalDisplayed.mapIndexed { idx, media ->
                GalleryRow.Item(media = media, globalIndex = idx)
            }
        }
    }

    val unknownMonthLabel = stringResource(R.string.grid_month_unknown)
    val monthRows = remember(canonicalDisplayed, unknownMonthLabel) {
        MediaDateGrouper.groupByYearAndMonth(canonicalDisplayed, unknownLabel = unknownMonthLabel)
    }

    val gridState = rememberLazyGridState()
    val monthGridState = rememberLazyGridState()
    val isFastScrolling = rememberFastScrollActive(gridState, itemJumpThreshold = 5)
    val coroutineScope = rememberCoroutineScope()
    val tileBoundsMap = remember { mutableMapOf<Long, Rect>() }
    val latestRows by rememberUpdatedState(rows)
    val orderedItemIds = remember(canonicalDisplayed) { canonicalDisplayed.map { it.id } }
    val latestOrderedIds by rememberUpdatedState(orderedItemIds)
    val latestSelectedIds by rememberUpdatedState(selectedIds)
    val latestOnSelectionChange by rememberUpdatedState(onSelectionChange)
    var lastSelectionAnchorId by remember { mutableStateOf<Long?>(null) }
    var dragActive by remember { mutableStateOf(false) }
    var dragAutoScrollSpeed by remember { mutableFloatStateOf(0f) }
    var dragAnchorId by remember { mutableStateOf<Long?>(null) }
    var dragBaseSelection by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var dragLastRootX by remember { mutableFloatStateOf(0f) }
    var dragLastRootY by remember { mutableFloatStateOf(0f) }
    var gridTopY by remember { mutableFloatStateOf(0f) }
    var gridBottomY by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isSelectionMode) {
        if (!isSelectionMode) {
            lastSelectionAnchorId = null
            dragActive = false
            dragAutoScrollSpeed = 0f
            dragAnchorId = null
        }
    }

    // Scroll to viewer's last viewed photo when closing the full-screen viewer.
    LaunchedEffect(scrollToMediaId, rows, monthRows, gridDensity) {
        val targetId = scrollToMediaId ?: return@LaunchedEffect
        if (gridDensity.isMonthView) {
            val targetItem = canonicalDisplayed.firstOrNull { it.id == targetId }
            if (targetItem != null) {
                val monthIdx = if (targetItem.dateMillis <= 0L) {
                    monthRows.indexOfFirst { it is com.symbiux.memory.data.media.MonthGridRow.MonthTile && it.year == 0 }
                } else {
                    val d = java.time.Instant.ofEpochMilli(targetItem.dateMillis)
                        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                    monthRows.indexOfFirst {
                        it is com.symbiux.memory.data.media.MonthGridRow.MonthTile &&
                            it.year == d.year && it.month == d.monthValue
                    }
                }
                if (monthIdx >= 0) monthGridState.scrollToItem(monthIdx)
            }
        } else {
            val idx = rows.indexOfFirst { it is GalleryRow.Item && it.media.id == targetId }
            if (idx >= 0) gridState.scrollToItem(idx)
        }
        onScrollToMediaHandled()
    }

    // Preserve the exact top visible photo/month whenever grid density changes via pinch.
    LaunchedEffect(gridDensity, rows.size, monthRows.size) {
        val anchorId = pendingAnchorMediaId ?: return@LaunchedEffect
        if (gridDensity.isMonthView) {
            val targetItem = canonicalDisplayed.firstOrNull { it.id == anchorId }
            val monthIdx = if (targetItem == null) {
                -1
            } else if (targetItem.dateMillis <= 0L) {
                monthRows.indexOfFirst { it is com.symbiux.memory.data.media.MonthGridRow.MonthTile && it.year == 0 }
            } else {
                val d = java.time.Instant.ofEpochMilli(targetItem.dateMillis)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                monthRows.indexOfFirst {
                    it is com.symbiux.memory.data.media.MonthGridRow.MonthTile &&
                        it.year == d.year && it.month == d.monthValue
                }
            }
            if (monthIdx >= 0) monthGridState.scrollToItem(monthIdx)
        } else {
            val idx = rows.indexOfFirst { it is GalleryRow.Item && it.media.id == anchorId }
            if (idx >= 0) gridState.scrollToItem(idx)
        }
        pendingAnchorMediaId = null
    }

    // Smooth auto-scroll while dragging a finger near the top or bottom edge during selection,
    // continuously extending the in-line range selection as new tiles scroll under the finger.
    LaunchedEffect(dragActive, dragAutoScrollSpeed) {
        while (dragActive && dragAutoScrollSpeed != 0f) {
            gridState.scrollBy(dragAutoScrollSpeed)
            val anchor = dragAnchorId
            if (anchor != null) {
                val hitId = tileBoundsMap.entries.firstOrNull {
                    it.value.contains(Offset(dragLastRootX, dragLastRootY))
                }?.key
                if (hitId != null) {
                    val rangeSet = SelectionRangeHelper.computeRangeSelection(
                        orderedIds = latestOrderedIds,
                        baseSelection = dragBaseSelection,
                        anchorId = anchor,
                        currentId = hitId
                    )
                    if (rangeSet != latestSelectedIds) {
                        latestOnSelectionChange(rangeSet)
                    }
                }
            }
            delay(16L)
        }
    }

    val shouldLoadMore by remember(hasMorePages, rows.size, monthRows.size, gridDensity) {
        derivedStateOf {
            if (!hasMorePages) return@derivedStateOf false
            if (gridDensity.isMonthView) {
                if (monthRows.isEmpty()) return@derivedStateOf false
                val lastVisible = monthGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= monthRows.size - 6
            } else {
                if (rows.isEmpty()) return@derivedStateOf false
                val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= rows.size - 40
            }
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    val selectedMediaObjects = remember(items, selectedIds) {
        items.filter { it.id in selectedIds }
    }

    // Pull-down-to-open-Vault reveal state matching 10-Pull-to-open-vault mockup.
    // Must start from the bottom 50% of the screen and be held for 1 full second (1000ms).
    // Upper-half swipe-down does NOT trigger or reveal the Vault; early release cancels.
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val latestOnPullOpenVault by rememberUpdatedState(onPullOpenVault)
    val maxPullPx = with(density) { 164.dp.toPx() }
    val triggerPullPx = with(density) { 96.dp.toPx() }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    var touchStartedInBottomHalf by remember { mutableStateOf(false) }
    var vaultPullPx by remember { mutableFloatStateOf(0f) }
    var vaultHoldProgress by remember { mutableFloatStateOf(0f) }
    var vaultTriggeredThisPull by remember { mutableStateOf(false) }
    var lastHapticReady by remember { mutableStateOf(false) }
    val pullProgress = (vaultPullPx / triggerPullPx).coerceIn(0f, 1f)
    val isPullEnabled = !isSelectionMode && !searchExpanded

    fun fireOpenVaultOnce() {
        if (!vaultTriggeredThisPull) {
            vaultTriggeredThisPull = true
            vaultPullPx = 0f
            vaultHoldProgress = 0f
            lastHapticReady = false
            touchStartedInBottomHalf = false
            latestOnPullOpenVault()
        }
    }

    fun updatePullDelta(deltaY: Float): Float {
        if (!isPullEnabled || !touchStartedInBottomHalf) return 0f
        if (deltaY > 0f) {
            val next = (vaultPullPx + deltaY * 0.78f).coerceIn(0f, maxPullPx)
            vaultPullPx = next
            val readyNow = next >= triggerPullPx
            if (readyNow && !lastHapticReady) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            lastHapticReady = readyNow
            return deltaY
        } else if (deltaY < 0f && vaultPullPx > 0f) {
            val next = (vaultPullPx + deltaY).coerceIn(0f, maxPullPx)
            val used = next - vaultPullPx
            vaultPullPx = next
            if (next < triggerPullPx) {
                lastHapticReady = false
                vaultHoldProgress = 0f
            }
            return used
        }
        return 0f
    }

    fun settlePull() {
        // Never open on quick release — user must hold for the full 1-second timer.
        vaultPullPx = 0f
        vaultHoldProgress = 0f
        lastHapticReady = false
        vaultTriggeredThisPull = false
        touchStartedInBottomHalf = false
    }

    // Hold-to-open: user must keep pulling at 100% for a full 1000ms to open the Vault.
    LaunchedEffect(pullProgress >= 1f, isPullEnabled, touchStartedInBottomHalf) {
        if (isPullEnabled && touchStartedInBottomHalf && pullProgress >= 1f && !vaultTriggeredThisPull) {
            val holdDuration = SelectionRangeHelper.VAULT_PULL_HOLD_MILLIS
            val startNanos = System.nanoTime()
            while (true) {
                if (vaultPullPx < triggerPullPx || !touchStartedInBottomHalf) {
                    vaultHoldProgress = 0f
                    return@LaunchedEffect
                }
                val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
                vaultHoldProgress = (elapsedMs.toFloat() / holdDuration.toFloat()).coerceIn(0f, 1f)
                if (elapsedMs >= holdDuration) {
                    fireOpenVaultOnce()
                    return@LaunchedEffect
                }
                delay(16L)
            }
        } else {
            vaultHoldProgress = 0f
        }
    }

    val vaultNestedScroll = remember(isPullEnabled) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!isPullEnabled) return Offset.Zero
                if (vaultPullPx > 0f && available.y < 0f) {
                    val consumed = updatePullDelta(available.y)
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (!isPullEnabled || !touchStartedInBottomHalf) return Offset.Zero
                val atTop = displayedItems.isEmpty() || if (gridDensity.isMonthView) {
                    monthGridState.firstVisibleItemIndex == 0 && monthGridState.firstVisibleItemScrollOffset == 0
                } else {
                    gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
                }
                if (source == NestedScrollSource.UserInput && available.y > 0f && atTop) {
                    val used = updatePullDelta(available.y)
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (vaultPullPx > 0f) settlePull()
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (vaultPullPx > 0f) settlePull()
                return Velocity.Zero
            }
        }
    }

    val sheetTopRadius = if (vaultPullPx > 4f) 32.dp else 0.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerHeightPx = it.height.toFloat() }
            .background(if (vaultPullPx > 4f) VaultBackgroundDark else MaterialTheme.colorScheme.background)
            .pointerInput(isPullEnabled) {
                // Capture touch-down Y at Initial pass so upper-half swipes can NEVER arm Vault pull.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    touchStartedInBottomHalf = SelectionRangeHelper.isVaultPullStartAllowed(
                        downY = down.position.y,
                        containerHeightPx = containerHeightPx
                    )
                    if (!touchStartedInBottomHalf && vaultPullPx > 0f) {
                        settlePull()
                    }
                    // Wait until all pointers are lifted, then ensure incomplete pull resets cleanly.
                    do {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                    if (!vaultTriggeredThisPull && vaultPullPx > 0f) {
                        settlePull()
                    }
                    touchStartedInBottomHalf = false
                }
            }
            .nestedScroll(vaultNestedScroll)
            .pointerInput(isPullEnabled, displayedItems.isEmpty()) {
                // Allows pulling down from the bottom 50% on empty/no-permission screens too.
                if (!isPullEnabled) return@pointerInput
                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        vaultTriggeredThisPull = false
                        touchStartedInBottomHalf = SelectionRangeHelper.isVaultPullStartAllowed(
                            downY = startOffset.y,
                            containerHeightPx = containerHeightPx
                        )
                    },
                    onDragEnd = { settlePull() },
                    onDragCancel = { settlePull() },
                    onVerticalDrag = { _, dragAmount ->
                        if (!touchStartedInBottomHalf) return@detectVerticalDragGestures
                        val atTop = displayedItems.isEmpty() || if (gridDensity.isMonthView) {
                            monthGridState.firstVisibleItemIndex == 0 && monthGridState.firstVisibleItemScrollOffset == 0
                        } else {
                            gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
                        }
                        if (atTop || vaultPullPx > 0f) {
                            updatePullDelta(dragAmount)
                        }
                    }
                )
            }
            .testTag("gallery_vault_pull_root")
    ) {
        // Dark Vault pull indicator revealed behind the rounded Photos sheet (10-Pull-to-open-vault).
        if (vaultPullPx > 10f) {
            val ringProgress = if (pullProgress >= 1f) vaultHoldProgress else pullProgress * 0.4f
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 12.dp)
                    .testTag("vault_pull_indicator")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(60.dp)) {
                    CircularProgressIndicator(
                        progress = { ringProgress },
                        color = VaultDotStroke,
                        trackColor = Color.White.copy(alpha = 0.16f),
                        strokeWidth = 4.dp,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxSize()
                    )
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = stringResource(
                        when {
                            vaultHoldProgress >= 1f -> R.string.vault_pull_opening
                            pullProgress >= 1f -> R.string.vault_pull_hold_1s
                            else -> R.string.vault_pull_keep_holding
                        }
                    ),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = vaultPullPx }
                .clip(RoundedCornerShape(topStart = sheetTopRadius, topEnd = sheetTopRadius))
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            if (isSelectionMode) {
                SelectionTopBar(
                    selectedCount = selectedIds.size,
                    summary = formatSelectionSummary(selectedMediaObjects),
                    allVisibleSelected = displayedItems.isNotEmpty() && displayedItems.all { it.id in selectedIds },
                    groupMode = selectionGroupMode,
                    typeFilter = selectionTypeFilter,
                    onClose = { onSelectionChange(emptySet()) },
                    onToggleSelectAll = {
                        val visibleIds = displayedItems.mapTo(LinkedHashSet()) { it.id }
                        if (visibleIds.isNotEmpty() && visibleIds.all { it in selectedIds }) {
                            onSelectionChange(selectedIds - visibleIds)
                        } else {
                            onSelectionChange(selectedIds + visibleIds)
                        }
                    },
                    onGroupModeChange = { selectionGroupMode = it },
                    onTypeFilterChange = { selectionTypeFilter = it }
                )
            } else if (searchExpanded) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("gallery_search_clear")
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_clear_search))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gallery_search_input")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    CircularIconButton(
                        onClick = {
                            onSearchQueryChange("")
                            searchExpanded = false
                        },
                        testTag = "gallery_search_close"
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_close_search))
                    }
                }
            } else {
                // Header row matching 01-Photos / 19-Photos-dark: bold "Photos" + Search & Customize/Settings circles.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.nav_photos),
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    if (accessState != MediaAccessState.DENIED) {
                        CircularIconButton(
                            onClick = { searchExpanded = true },
                            testTag = "gallery_search_button"
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = stringResource(R.string.cd_search),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    CircularIconButton(
                        onClick = onOpenSettings,
                        testTag = "open_settings_button"
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = stringResource(R.string.cd_open_settings),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (accessState == MediaAccessState.DENIED) {
                MediaPermissionScreen(onRequestAccess = onRequestAccess)
                return@Column
            }

            if (!isSelectionMode) {
                // Clear banner shown when Android 14+ "selected photos only" is active.
                if (accessState == MediaAccessState.PARTIAL) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp)
                            .testTag("partial_access_banner")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.perm_partial_banner),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = stringResource(R.string.perm_partial_banner_detail),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                            )
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TextButton(
                                    onClick = onOpenAppSettings,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("partial_access_open_settings_button")
                                ) {
                                    Text(stringResource(R.string.perm_open_settings))
                                }
                                TextButton(
                                    onClick = onRequestAccess,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("partial_access_allow_all_button")
                                ) {
                                    Text(stringResource(R.string.perm_manage_button))
                                }
                            }
                        }
                    }
                }

                // Pill filter chips matching 01-Photos / 19-Photos-dark.
                FilterChipsRow(
                    activeFilter = activeFilter,
                    counts = counts,
                    favouritesCount = favouriteIds.size,
                    showItemCounts = customize.showItemCounts,
                    onFilterChange = onFilterChange
                )
            }

            when {
                isLoading && items.isEmpty() -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 96.dp)
                    ) {
                        CircularProgressIndicator()
                    }
                }

                displayedItems.isEmpty() -> {
                    val (emptyTitle, emptyBody, emptyIcon) = when {
                        searchQuery.isNotBlank() -> Triple(
                            stringResource(R.string.empty_search_title),
                            stringResource(R.string.empty_search_body),
                            Icons.Outlined.Search
                        )
                        activeFilter == MediaFilter.FAVOURITES -> Triple(
                            stringResource(R.string.empty_favourites_title),
                            stringResource(R.string.empty_favourites_body),
                            Icons.Outlined.FavoriteBorder
                        )
                        else -> Triple(
                            stringResource(R.string.empty_photos_title),
                            stringResource(R.string.empty_photos_body),
                            Icons.Outlined.Image
                        )
                    }
                    PlaceholderTabScreen(
                        title = emptyTitle,
                        body = emptyBody,
                        icon = emptyIcon,
                        showBrandLogo = searchQuery.isBlank() && activeFilter == MediaFilter.ALL,
                        testTag = "gallery_empty_state"
                    )
                }

                else -> {

                    PinchZoomGridContainer(
                        density = gridDensity,
                        enabled = !isSelectionMode,
                        onDensityChange = { next ->
                            val anchor = if (gridDensity.isMonthView) {
                                val firstIdx = monthGridState.firstVisibleItemIndex
                                monthRows.drop(firstIdx)
                                    .filterIsInstance<com.symbiux.memory.data.media.MonthGridRow.MonthTile>()
                                    .firstOrNull()?.firstMediaId
                            } else {
                                val firstIdx = gridState.firstVisibleItemIndex
                                rows.drop(firstIdx)
                                    .filterIsInstance<GalleryRow.Item>()
                                    .firstOrNull()?.media?.id
                            }
                            pendingAnchorMediaId = anchor
                            onGridDensityChange(next)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AnimatedContent(
                            targetState = gridDensity,
                            transitionSpec = {
                                if (reduceMotion) {
                                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                } else {
                                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                                }
                            },
                            label = "gallery_density_anim"
                        ) { activeDensity ->
                            if (activeDensity.isMonthView) {
                                CompactMonthGrid(
                                    rows = monthRows,
                                    gridState = monthGridState,
                                    cornerRadius = customize.cornerStyle.radius,
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 6.dp,
                                        bottom = 128.dp
                                    ),
                                    onMonthClick = { tile ->
                                        pendingAnchorMediaId = tile.firstMediaId
                                        onGridDensityChange(GridDensity.COL_3)
                                    }
                                )
                            } else {
                                val cols = activeDensity.columns
                                val spacing = if (cols >= 7) {
                                    (customize.tileSpacing.gap / 2f).coerceAtLeast(1.dp)
                                } else {
                                    customize.tileSpacing.gap
                                }
                                LazyVerticalGrid(
                                    state = gridState,
                                    columns = GridCells.Fixed(cols),
                                    userScrollEnabled = !isSelectionMode,
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 6.dp,
                                        bottom = 128.dp
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(spacing),
                                    verticalArrangement = Arrangement.spacedBy(spacing),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .onGloballyPositioned { coords ->
                                            val b = coords.boundsInRoot()
                                            gridTopY = b.top
                                            gridBottomY = b.bottom
                                        }
                                        .pointerInput(isSelectionMode) {
                                            if (isSelectionMode) {
                                                // Once 1+ photo/video is selected, swiping up/down selects every item in line.
                                                detectDragGestures(
                                                    onDragStart = { offset ->
                                                        dragActive = true
                                                        val rootX = offset.x
                                                        val rootY = gridTopY + offset.y
                                                        dragLastRootX = rootX
                                                        dragLastRootY = rootY
                                                        val hitId = tileBoundsMap.entries.firstOrNull {
                                                            it.value.contains(Offset(rootX, rootY))
                                                        }?.key
                                                        val anchor = hitId ?: lastSelectionAnchorId ?: latestSelectedIds.lastOrNull()
                                                        dragAnchorId = anchor
                                                        dragBaseSelection = latestSelectedIds
                                                        if (anchor != null) {
                                                            lastSelectionAnchorId = anchor
                                                            if (hitId != null) {
                                                                val range = SelectionRangeHelper.computeRangeSelection(
                                                                    orderedIds = latestOrderedIds,
                                                                    baseSelection = dragBaseSelection,
                                                                    anchorId = anchor,
                                                                    currentId = hitId
                                                                )
                                                                latestOnSelectionChange(range)
                                                            }
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        dragActive = false
                                                        dragAutoScrollSpeed = 0f
                                                        dragAnchorId = null
                                                    },
                                                    onDragCancel = {
                                                        dragActive = false
                                                        dragAutoScrollSpeed = 0f
                                                        dragAnchorId = null
                                                    },
                                                    onDrag = { change, _ ->
                                                        change.consume()
                                                        val rootX = change.position.x
                                                        val rootY = gridTopY + change.position.y
                                                        dragLastRootX = rootX
                                                        dragLastRootY = rootY
                                                        dragAutoScrollSpeed = when {
                                                            rootY < gridTopY + 120f -> -22f
                                                            rootY > gridBottomY - 140f -> 22f
                                                            else -> 0f
                                                        }
                                                        val hitId = tileBoundsMap.entries.firstOrNull {
                                                            it.value.contains(Offset(rootX, rootY))
                                                        }?.key
                                                        if (hitId != null) {
                                                            val anchor = dragAnchorId ?: hitId.also {
                                                                dragAnchorId = it
                                                                lastSelectionAnchorId = it
                                                            }
                                                            val range = SelectionRangeHelper.computeRangeSelection(
                                                                orderedIds = latestOrderedIds,
                                                                baseSelection = dragBaseSelection,
                                                                anchorId = anchor,
                                                                currentId = hitId
                                                            )
                                                            if (range != latestSelectedIds) {
                                                                latestOnSelectionChange(range)
                                                            }
                                                        }
                                                    }
                                                )
                                            } else {
                                                // Long-press and drag selects an entire contiguous range in one gesture.
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = { offset ->
                                                        dragActive = true
                                                        val rootX = offset.x
                                                        val rootY = gridTopY + offset.y
                                                        dragLastRootX = rootX
                                                        dragLastRootY = rootY
                                                        dragBaseSelection = latestSelectedIds
                                                        val hitId = tileBoundsMap.entries.firstOrNull {
                                                            it.value.contains(Offset(rootX, rootY))
                                                        }?.key ?: gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                                            offset.x >= info.offset.x && offset.x <= info.offset.x + info.size.width &&
                                                                offset.y >= info.offset.y && offset.y <= info.offset.y + info.size.height
                                                        }?.let { info ->
                                                            (latestRows.getOrNull(info.index) as? GalleryRow.Item)?.media?.id
                                                        }
                                                        hitId?.let { id ->
                                                            dragAnchorId = id
                                                            lastSelectionAnchorId = id
                                                            latestOnSelectionChange(latestSelectedIds + id)
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        dragActive = false
                                                        dragAutoScrollSpeed = 0f
                                                        dragAnchorId = null
                                                    },
                                                    onDragCancel = {
                                                        dragActive = false
                                                        dragAutoScrollSpeed = 0f
                                                        dragAnchorId = null
                                                    },
                                                    onDrag = { change, _ ->
                                                        change.consume()
                                                        val rootX = change.position.x
                                                        val rootY = gridTopY + change.position.y
                                                        dragLastRootX = rootX
                                                        dragLastRootY = rootY
                                                        dragAutoScrollSpeed = when {
                                                            rootY < gridTopY + 120f -> -22f
                                                            rootY > gridBottomY - 140f -> 22f
                                                            else -> 0f
                                                        }
                                                        val hitId = tileBoundsMap.entries.firstOrNull {
                                                            it.value.contains(Offset(rootX, rootY))
                                                        }?.key
                                                        if (hitId != null) {
                                                            val anchor = dragAnchorId ?: hitId.also {
                                                                dragAnchorId = it
                                                                lastSelectionAnchorId = it
                                                            }
                                                            val range = SelectionRangeHelper.computeRangeSelection(
                                                                orderedIds = latestOrderedIds,
                                                                baseSelection = dragBaseSelection,
                                                                anchorId = anchor,
                                                                currentId = hitId
                                                            )
                                                            if (range != latestSelectedIds) {
                                                                latestOnSelectionChange(range)
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                        .testTag("gallery_grid")
                                ) {
                                    items(
                                        items = rows,
                                        key = { it.stableKey },
                                        contentType = { row ->
                                            when (row) {
                                                is GalleryRow.Header -> "header"
                                                is GalleryRow.Item -> "media_tile"
                                            }
                                        },
                                        span = { row ->
                                            when (row) {
                                                is GalleryRow.Header -> GridItemSpan(maxLineSpan)
                                                is GalleryRow.Item -> GridItemSpan(1)
                                            }
                                        }
                                    ) { row ->
                                        when (row) {
                                            is GalleryRow.Header -> GroupHeaderRow(
                                                header = row,
                                                isSelectionMode = isSelectionMode,
                                                selectedIds = selectedIds,
                                                showPlaceNames = customize.showPlaceNames,
                                                onToggleGroup = {
                                                    val groupIds = row.memberIds.toSet()
                                                    if (groupIds.isNotEmpty() && groupIds.all { it in selectedIds }) {
                                                        onSelectionChange(selectedIds - groupIds)
                                                    } else {
                                                        onSelectionChange(selectedIds + groupIds)
                                                    }
                                                }
                                            )
                                            is GalleryRow.Item -> MediaTile(
                                                item = row.media,
                                                revision = mediaRevision[row.media.id] ?: 0,
                                                compactMode = cols >= 7,
                                                isFavourite = row.media.id in favouriteIds,
                                                isSelectionMode = isSelectionMode,
                                                isSelected = row.media.id in selectedIds,
                                                cornerRadius = if (cols >= 7) {
                                                    (customize.cornerStyle.radius / 2f).coerceAtLeast(2.dp)
                                                } else {
                                                    customize.cornerStyle.radius
                                                },
                                                showVideoLength = customize.showVideoLength && cols <= 5,
                                                showFavouriteBadge = customize.showFavouriteBadge,
                                                showFilenames = customize.showFilenames && cols <= 4,
                                                aspectRatio = customize.tileAspect.ratio,
                                                throttleColdLoads = isFastScrolling,
                                                trackBounds = isSelectionMode || dragActive,
                                                onBoundsChanged = { bounds -> tileBoundsMap[row.media.id] = bounds },
                                                onClick = { bounds ->
                                                    if (isSelectionMode) {
                                                        lastSelectionAnchorId = row.media.id
                                                        val next = if (row.media.id in selectedIds) {
                                                            selectedIds - row.media.id
                                                        } else {
                                                            selectedIds + row.media.id
                                                        }
                                                        onSelectionChange(next)
                                                    } else {
                                                        if (onOpenMediaItem != null) {
                                                            onOpenMediaItem(row.media, canonicalDisplayed, bounds)
                                                        } else {
                                                            onOpenItem(row.globalIndex, bounds)
                                                        }
                                                    }
                                                },
                                                onLongClick = {
                                                    lastSelectionAnchorId = row.media.id
                                                    onSelectionChange(selectedIds + row.media.id)
                                                }
                                            )
                                        }
                                    }

                                    if (isLoadingMore) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 18.dp)
                                            ) {
                                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Vertical date-based fast scrollbar (e.g., 3-Dec-26) synchronized with the Photos grid.
        // Kept visible during selection mode so users can still jump anywhere in their library.
        if (accessState != MediaAccessState.DENIED && rows.isNotEmpty() && !gridDensity.isMonthView) {
            DateScrollbar(
                gridState = gridState,
                rows = rows,
                topPaddingDp = 112,
                bottomPaddingDp = 104,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        // Floating dark selection action bar + Share popover matching 13 & 23-Share-menu.
        if (isSelectionMode) {
            SelectionActionBar(
                onShareAnotherPhone = onSelectionShareAnotherPhone,
                onShareOtherApps = onSelectionShareOtherApps,
                onAddToAlbum = onSelectionAddToAlbum,
                onHide = onSelectionHide,
                onFavourite = onSelectionFavourite,
                onCleanMetadata = onSelectionCleanMetadata,
                onDelete = onSelectionDelete,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun FilterChipsRow(
    activeFilter: MediaFilter,
    counts: MediaCounts,
    favouritesCount: Int,
    showItemCounts: Boolean = true,
    onFilterChange: (MediaFilter) -> Unit
) {
    val entries = listOf(
        Triple(MediaFilter.ALL, stringResource(R.string.filter_all), counts.all),
        Triple(MediaFilter.PHOTOS, stringResource(R.string.filter_photos), counts.photos),
        Triple(MediaFilter.VIDEOS, stringResource(R.string.filter_videos), counts.videos),
        Triple(MediaFilter.FAVOURITES, stringResource(R.string.filter_favourites), favouritesCount)
    )

    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gallery_filter_row")
    ) {
        items(entries, key = { it.first.name }) { (filter, label, count) ->
            val selected = filter == activeFilter
            Surface(
                onClick = { onFilterChange(filter) },
                shape = RoundedCornerShape(50),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                shadowElevation = if (selected) 2.dp else 1.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("filter_chip_${filter.name.lowercase()}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    if (showItemCounts) {
                        Text(
                            text = "%,d".format(count),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (selected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupHeaderRow(
    header: GalleryRow.Header,
    isSelectionMode: Boolean,
    selectedIds: Set<Long>,
    showPlaceNames: Boolean,
    onToggleGroup: () -> Unit
) {
    val selectedInGroup = remember(header.memberIds, selectedIds) {
        header.memberIds.count { it in selectedIds }
    }
    val allSelected = header.memberIds.isNotEmpty() && selectedInGroup == header.memberIds.size

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, end = 2.dp, top = 16.dp, bottom = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (isSelectionMode) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (allSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .border(
                            width = 2.dp,
                            color = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable(onClick = onToggleGroup)
                        .testTag("select_group_${header.id}")
                ) {
                    if (allSelected) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Text(
                text = header.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isSelectionMode && header.subtitle != null) {
                Text(
                    text = header.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        if (isSelectionMode) {
            val countText = if (selectedInGroup > 0) {
                "$selectedInGroup of ${header.memberIds.size}"
            } else {
                "${header.memberIds.size}"
            }
            Text(
                text = countText,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (showPlaceNames && !header.placeLabel.isNullOrBlank()) {
            Text(
                text = header.placeLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaTile(
    item: MediaItem,
    revision: Int = 0,
    compactMode: Boolean = false,
    isFavourite: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    cornerRadius: androidx.compose.ui.unit.Dp,
    showVideoLength: Boolean,
    showFavouriteBadge: Boolean = true,
    showFilenames: Boolean = false,
    aspectRatio: Float = 1f,
    throttleColdLoads: Boolean = false,
    trackBounds: Boolean = false,
    onBoundsChanged: (Rect) -> Unit,
    onClick: (Rect?) -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    var tileBounds by remember { mutableStateOf<Rect?>(null) }
    var loadFailed by remember(item.uri, revision) { mutableStateOf(false) }

    val imageRequest = remember(item.uri, item.isVideo, revision, compactMode, throttleColdLoads) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .size(if (compactMode) 180 else 360)
            .applyScrollThrottle(throttleColdLoads)
            .apply {
                if (item.isVideo) videoFrameMillis(500)
                if (revision > 0) {
                    val key = "${item.uri}_r$revision"
                    memoryCacheKey(key)
                    diskCacheKey(key)
                }
            }
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clip(RoundedCornerShape(cornerRadius))
            .then(
                if (isSelected) {
                    Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(4.dp)
                        .clip(RoundedCornerShape((cornerRadius - 3.dp).coerceAtLeast(2.dp)))
                } else {
                    Modifier
                }
            )
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                tileBounds = b
                if (trackBounds) onBoundsChanged(b)
            }
            .combinedClickable(
                onClick = { onClick(tileBounds) },
                onLongClick = onLongClick
            )
            .testTag("media_tile_${item.id}")
    ) {
        if (loadFailed) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BrokenImage,
                    contentDescription = stringResource(R.string.media_damaged_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(if (compactMode) 18.dp else 28.dp)
                )
            }
        } else {
            AsyncImage(
                model = imageRequest,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isSelectionMode) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(if (compactMode) 3.dp else 6.dp)
                    .size(if (compactMode) 18.dp else 24.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.28f)
                    )
                    .border(
                        width = 1.5.dp,
                        color = Color.White,
                        shape = CircleShape
                    )
            ) {
                if (isSelected) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (compactMode) 11.dp else 14.dp))
                }
            }
        } else if (isFavourite && showFavouriteBadge && !compactMode) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = stringResource(R.string.cd_favourite_badge),
                        tint = Color(0xFFE0314B),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        if (showFilenames && !compactMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (item.isVideo && showVideoLength) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(if (showFilenames && !compactMode) Alignment.TopEnd else Alignment.BottomStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = formatDuration(item.durationMillis),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    summary: String,
    allVisibleSelected: Boolean,
    groupMode: SelectionGroupMode,
    typeFilter: SelectionTypeFilter,
    onClose: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onGroupModeChange: (SelectionGroupMode) -> Unit,
    onTypeFilterChange: (SelectionTypeFilter) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .testTag("selection_top_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            CircularIconButton(onClick = onClose, testTag = "selection_close_button") {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_close_selection))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.selection_count, selectedCount),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onToggleSelectAll,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("selection_select_all_button")
            ) {
                Text(
                    text = stringResource(
                        if (allVisibleSelected) R.string.selection_clear_all else R.string.selection_select_all
                    ),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Two pill toggle rows matching 13-After-holding-a-photo: Date|Location and All|Photos|Videos.
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            CompactPillGroup(
                options = listOf(
                    SelectionGroupMode.DATE to stringResource(R.string.selection_group_date),
                    SelectionGroupMode.LOCATION to stringResource(R.string.selection_group_location)
                ),
                selected = groupMode,
                onSelect = onGroupModeChange,
                tagPrefix = "sel_group_"
            ) { it.name.lowercase() }

            CompactPillGroup(
                options = listOf(
                    SelectionTypeFilter.ALL to stringResource(R.string.filter_all),
                    SelectionTypeFilter.PHOTOS to stringResource(R.string.filter_photos),
                    SelectionTypeFilter.VIDEOS to stringResource(R.string.filter_videos)
                ),
                selected = typeFilter,
                onSelect = onTypeFilterChange,
                tagPrefix = "sel_type_"
            ) { it.name.lowercase() }
        }
    }
}

@Composable
private fun <T> CompactPillGroup(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    tagPrefix: String,
    keySelector: (T) -> String
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(3.dp)
        ) {
            options.forEach { (value, label) ->
                val active = value == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable(role = Role.RadioButton) { onSelect(value) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("$tagPrefix${keySelector(value)}")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionActionBar(
    onShareAnotherPhone: () -> Unit,
    onShareOtherApps: () -> Unit,
    onAddToAlbum: () -> Unit,
    onHide: () -> Unit,
    onFavourite: () -> Unit,
    onCleanMetadata: () -> Unit = {},
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    var showShareMenu by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 16.dp)
            .widthIn(max = 460.dp)
            .fillMaxWidth()
    ) {
        if (showShareMenu) {
            ShareMenuCard(
                onAnotherPhone = {
                    showShareMenu = false
                    onShareAnotherPhone()
                },
                onOtherApps = {
                    showShareMenu = false
                    onShareOtherApps()
                }
            )
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = if (isDark) FloatingPillDark else FloatingPillLight,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("selection_action_bar")
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                SelectionPillButton(
                    icon = Icons.Outlined.Share,
                    label = stringResource(R.string.selection_action_share),
                    testTag = "selection_share_button",
                    onClick = { showShareMenu = !showShareMenu },
                    modifier = Modifier.weight(1f)
                )
                SelectionPillButton(
                    icon = Icons.Outlined.Add,
                    label = stringResource(R.string.selection_action_album),
                    testTag = "selection_album_button",
                    onClick = {
                        showShareMenu = false
                        onAddToAlbum()
                    },
                    modifier = Modifier.weight(1f)
                )
                SelectionPillButton(
                    icon = Icons.Outlined.Lock,
                    label = stringResource(R.string.vault_hide_action),
                    testTag = "selection_hide_button",
                    onClick = {
                        showShareMenu = false
                        onHide()
                    },
                    modifier = Modifier.weight(1f)
                )
                SelectionPillButton(
                    icon = Icons.Outlined.FavoriteBorder,
                    label = stringResource(R.string.selection_action_favourite),
                    testTag = "selection_favourite_button",
                    onClick = {
                        showShareMenu = false
                        onFavourite()
                    },
                    modifier = Modifier.weight(1f)
                )
                SelectionPillButton(
                    icon = Icons.Outlined.PrivacyTip,
                    label = stringResource(R.string.selection_action_clean_meta),
                    testTag = "selection_clean_meta_button",
                    onClick = {
                        showShareMenu = false
                        onCleanMetadata()
                    },
                    modifier = Modifier.weight(1f)
                )
                SelectionPillButton(
                    icon = Icons.Outlined.DeleteOutline,
                    label = stringResource(R.string.selection_action_delete),
                    testTag = "selection_delete_button",
                    onClick = {
                        showShareMenu = false
                        onDelete()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SelectionPillButton(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
