package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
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
import com.symbiux.memory.ui.theme.CustomizeSettings
import com.symbiux.memory.ui.theme.FloatingPillDark
import com.symbiux.memory.ui.theme.FloatingPillLight
import com.symbiux.memory.ui.theme.LocalIsDarkTheme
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
    onFilterChange: (MediaFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onLoadMore: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenItem: (index: Int, sourceBounds: Rect?) -> Unit,
    onSelectionChange: (Set<Long>) -> Unit,
    onSelectionAddToAlbum: () -> Unit,
    onSelectionFavourite: () -> Unit,
    onSelectionDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSelectionMode = selectedIds.isNotEmpty()
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var selectionGroupMode by rememberSaveable { mutableStateOf(SelectionGroupMode.DATE) }
    var selectionTypeFilter by rememberSaveable { mutableStateOf(SelectionTypeFilter.ALL) }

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

    val rows = remember(displayedItems, todayLabel, yesterdayLabel, placeNames, isSelectionMode, selectionGroupMode, unknownPlaceLabel) {
        if (isSelectionMode && selectionGroupMode == SelectionGroupMode.LOCATION) {
            MediaDateGrouper.groupByLocation(displayedItems, placeNames, unknownPlaceLabel)
        } else {
            MediaDateGrouper.groupByDayMonthYear(
                items = displayedItems,
                todayLabel = todayLabel,
                yesterdayLabel = yesterdayLabel,
                placeNames = placeNames
            )
        }
    }

    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    val tileBoundsMap = remember { mutableMapOf<Long, Rect>() }
    var dragActive by remember { mutableStateOf(false) }
    var dragAutoScrollSpeed by remember { mutableFloatStateOf(0f) }

    // Smooth auto-scroll while dragging a finger near the top or bottom edge during selection.
    LaunchedEffect(dragActive, dragAutoScrollSpeed) {
        while (dragActive && dragAutoScrollSpeed != 0f) {
            gridState.scrollBy(dragAutoScrollSpeed)
            delay(16L)
        }
    }

    val shouldLoadMore by remember(hasMorePages, rows.size) {
        derivedStateOf {
            if (!hasMorePages || rows.isEmpty()) return@derivedStateOf false
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= rows.size - 40
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    val selectedMediaObjects = remember(items, selectedIds) {
        items.filter { it.id in selectedIds }
    }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                // Slim banner shown when Android 14+ "selected photos only" is active.
                if (accessState == MediaAccessState.PARTIAL) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp)
                            .testTag("partial_access_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.perm_partial_banner),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onRequestAccess,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.perm_manage_button))
                            }
                        }
                    }
                }

                // Pill filter chips matching 01-Photos / 19-Photos-dark.
                FilterChipsRow(
                    activeFilter = activeFilter,
                    counts = counts,
                    favouritesCount = favouriteIds.size,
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
                    var gridTopY by remember { mutableFloatStateOf(0f) }
                    var gridBottomY by remember { mutableFloatStateOf(0f) }

                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(customize.photosPerRow.coerceIn(2, 5)),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = 128.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .onGloballyPositioned { coords ->
                                val b = coords.boundsInRoot()
                                gridTopY = b.top
                                gridBottomY = b.bottom
                            }
                            .pointerInput(selectedIds, isSelectionMode) {
                                // Drag-to-select across tiles with edge auto-scroll.
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { offset ->
                                        dragActive = true
                                        val rootX = offset.x
                                        val rootY = gridTopY + offset.y
                                        tileBoundsMap.entries.firstOrNull { it.value.contains(androidx.compose.ui.geometry.Offset(rootX, rootY)) }
                                            ?.key
                                            ?.let { hitId ->
                                                onSelectionChange(selectedIds + hitId)
                                            }
                                    },
                                    onDragEnd = {
                                        dragActive = false
                                        dragAutoScrollSpeed = 0f
                                    },
                                    onDragCancel = {
                                        dragActive = false
                                        dragAutoScrollSpeed = 0f
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val rootX = change.position.x
                                        val rootY = gridTopY + change.position.y
                                        // Check edge auto-scroll zone (80px from top/bottom).
                                        dragAutoScrollSpeed = when {
                                            rootY < gridTopY + 120f -> -18f
                                            rootY > gridBottomY - 140f -> 18f
                                            else -> 0f
                                        }
                                        val hitId = tileBoundsMap.entries.firstOrNull {
                                            it.value.contains(androidx.compose.ui.geometry.Offset(rootX, rootY))
                                        }?.key
                                        if (hitId != null && hitId !in selectedIds) {
                                            coroutineScope.launch {
                                                onSelectionChange(selectedIds + hitId)
                                            }
                                        }
                                    }
                                )
                            }
                            .testTag("gallery_grid")
                    ) {
                        items(
                            items = rows,
                            key = { it.stableKey },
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
                                    isFavourite = row.media.id in favouriteIds,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = row.media.id in selectedIds,
                                    cornerRadius = customize.cornerStyle.radius,
                                    showVideoLength = customize.showVideoLength,
                                    onBoundsChanged = { bounds -> tileBoundsMap[row.media.id] = bounds },
                                    onClick = { bounds ->
                                        if (isSelectionMode) {
                                            val next = if (row.media.id in selectedIds) {
                                                selectedIds - row.media.id
                                            } else {
                                                selectedIds + row.media.id
                                            }
                                            onSelectionChange(next)
                                        } else {
                                            onOpenItem(row.globalIndex, bounds)
                                        }
                                    },
                                    onLongClick = {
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

        // Floating dark selection action bar matching 13-After-holding-a-photo.
        if (isSelectionMode) {
            SelectionActionBar(
                onAddToAlbum = onSelectionAddToAlbum,
                onFavourite = onSelectionFavourite,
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
    isFavourite: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    cornerRadius: androidx.compose.ui.unit.Dp,
    showVideoLength: Boolean,
    onBoundsChanged: (Rect) -> Unit,
    onClick: (Rect?) -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    var tileBounds by remember { mutableStateOf<Rect?>(null) }

    val imageRequest = remember(item.uri, item.isVideo) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .size(360)
            .apply { if (item.isVideo) videoFrameMillis(500) }
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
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
                onBoundsChanged(b)
            }
            .combinedClickable(
                onClick = { onClick(tileBounds) },
                onLongClick = onLongClick
            )
            .testTag("media_tile_${item.id}")
    ) {
        SubcomposeAsyncImage(
            model = imageRequest,
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            error = {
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
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        )

        if (isSelectionMode) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(24.dp)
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
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        } else if (isFavourite) {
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

        if (item.isVideo && showVideoLength) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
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
    onAddToAlbum: () -> Unit,
    onFavourite: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = if (isDark) FloatingPillDark else FloatingPillLight,
            shadowElevation = 12.dp,
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .testTag("selection_action_bar")
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                SelectionPillButton(
                    icon = Icons.Outlined.Add,
                    label = stringResource(R.string.selection_action_album),
                    testTag = "selection_album_button",
                    onClick = onAddToAlbum,
                    modifier = Modifier.weight(1f)
                )
                SelectionPillButton(
                    icon = Icons.Outlined.FavoriteBorder,
                    label = stringResource(R.string.selection_action_favourite),
                    testTag = "selection_favourite_button",
                    onClick = onFavourite,
                    modifier = Modifier.weight(1f)
                )
                SelectionPillButton(
                    icon = Icons.Outlined.DeleteOutline,
                    label = stringResource(R.string.selection_action_delete),
                    testTag = "selection_delete_button",
                    onClick = onDelete,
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
            .padding(vertical = 6.dp, horizontal = 8.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1
        )
    }
}
