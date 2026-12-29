package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import com.symbiux.memory.ui.components.SelectionRangeHelper
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.symbiux.memory.data.albums.AutoAlbumSummary
import com.symbiux.memory.data.albums.AutoAlbumType
import com.symbiux.memory.data.albums.EventStory
import com.symbiux.memory.data.albums.FolderSummary
import com.symbiux.memory.data.db.AlbumEntity
import com.symbiux.memory.data.media.GalleryRow
import com.symbiux.memory.data.media.MediaAccessState
import com.symbiux.memory.data.media.MediaDateGrouper
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.media.MonthGridRow
import com.symbiux.memory.data.media.formatDuration
import com.symbiux.memory.ui.components.CircularBackHeader
import com.symbiux.memory.ui.components.CompactMonthGrid
import com.symbiux.memory.ui.components.DateScrollbar
import com.symbiux.memory.ui.components.GridMarkerScrollbar
import com.symbiux.memory.ui.components.CircularIconButton
import com.symbiux.memory.ui.components.PinchZoomGridContainer
import com.symbiux.memory.ui.components.SectionScrollMarker
import com.symbiux.memory.ui.components.SectionScrollbar
import com.symbiux.memory.ui.components.applyScrollThrottle
import com.symbiux.memory.ui.components.rememberFastScrollActive
import com.symbiux.memory.ui.theme.CustomizeSettings
import com.symbiux.memory.ui.theme.FloatingPillDark
import com.symbiux.memory.ui.theme.FloatingPillLight
import com.symbiux.memory.ui.theme.GridDensity
import com.symbiux.memory.ui.theme.LocalIsDarkTheme
import com.symbiux.memory.ui.theme.LocalReduceMotion
import com.symbiux.memory.ui.theme.MediaSortOrder
import com.symbiux.memory.ui.theme.TileCornerStyle

// Representation of any openable album (automatic folder, device folder, Places, custom, or suggested story).
sealed interface OpenAlbum {
    val title: String
    data class Auto(val type: AutoAlbumType, override val title: String) : OpenAlbum
    data class Folder(val folderKey: String, override val title: String) : OpenAlbum
    data class Custom(val albumId: Long, override val title: String) : OpenAlbum
    data class City(val cityName: String, override val title: String = cityName) : OpenAlbum
    data class Story(val storyId: String, override val title: String) : OpenAlbum
}

// Albums screen matching 03-Albums (Light) and 20-Albums-dark (Dark),
// plus suggested event Story cards, all Device folders with counts, and a bottom Trash shortcut card.
@Composable
fun AlbumsScreen(
    autoAlbums: List<AutoAlbumSummary>,
    customAlbums: List<AlbumEntity>,
    albumItemsMap: Map<Long, List<MediaItem>>,
    stories: List<EventStory> = emptyList(),
    deviceFolders: List<FolderSummary> = emptyList(),
    trashCount: Int = 0,
    cleanupIssueCount: Int = 0,
    newEventCount: Int = 0,
    accessState: MediaAccessState = MediaAccessState.FULL,
    onRequestAccess: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenTrash: () -> Unit = {},
    onOpenCleanUp: () -> Unit = {},
    onOpenNewPhotos: () -> Unit = {},
    onOpenAlbum: (OpenAlbum) -> Unit,
    onCreateAlbum: (String) -> Unit,
    onRenameAlbum: (Long, String) -> Unit,
    onMoveAlbum: (Long, Boolean) -> Unit,
    onDeleteAlbum: (Long) -> Unit,
    selectedAlbumIds: Set<Long> = emptySet(),
    onSelectedAlbumIdsChange: (Set<Long>) -> Unit = {},
    onShareSelectedAlbums: () -> Unit = {},
    onDeleteSelectedAlbums: () -> Unit = {},
    customize: CustomizeSettings = CustomizeSettings(),
    modifier: Modifier = Modifier
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var renamingAlbum by remember { mutableStateOf<AlbumEntity?>(null) }
    var deletingAlbum by remember { mutableStateOf<AlbumEntity?>(null) }
    var showDeleteSelectedDialog by remember { mutableStateOf(false) }

    val isAlbumSelectionMode = selectedAlbumIds.isNotEmpty()
    val isDark = LocalIsDarkTheme.current
    val albumsListState = rememberLazyListState()
    val isFastScrolling = rememberFastScrollActive(albumsListState, itemJumpThreshold = 3)

    val storiesHeading = stringResource(R.string.albums_stories_heading)
    val sortedHeading = stringResource(R.string.albums_sorted_for_you)
    val foldersHeading = stringResource(R.string.albums_device_folders)
    val myAlbumsHeading = stringResource(R.string.albums_my_albums)
    val toolsHeading = stringResource(R.string.albums_tools_heading)
    val trashHeading = stringResource(R.string.albums_trash_card_title)

    val autoRows = remember(autoAlbums) { autoAlbums.chunked(3) }
    val folderRows = remember(deviceFolders) { deviceFolders.chunked(3) }
    val customRows = remember(customAlbums) { customAlbums.chunked(2) }

    val (sectionMarkers, totalListItems) = remember(
        accessState,
        stories.isNotEmpty(),
        autoRows.size,
        folderRows.size,
        customRows.size,
        storiesHeading,
        sortedHeading,
        foldersHeading,
        myAlbumsHeading,
        toolsHeading,
        trashHeading
    ) {
        val markers = mutableListOf<SectionScrollMarker>()
        var idx = 0
        if (accessState == MediaAccessState.PARTIAL) {
            idx += 1
        }
        if (stories.isNotEmpty()) {
            markers.add(SectionScrollMarker(idx, storiesHeading))
            idx += 2 // header + LazyRow
        }
        markers.add(SectionScrollMarker(idx, sortedHeading))
        idx += 1 + autoRows.size
        if (folderRows.isNotEmpty()) {
            markers.add(SectionScrollMarker(idx, foldersHeading))
            idx += 1 + folderRows.size
        }
        markers.add(SectionScrollMarker(idx, myAlbumsHeading))
        idx += 1 + if (customRows.isEmpty()) 1 else customRows.size
        markers.add(SectionScrollMarker(idx, toolsHeading))
        idx += 2 // header + tools row
        markers.add(SectionScrollMarker(idx, trashHeading))
        idx += 1
        markers to idx
    }

    val customAlbumBoundsMap = remember { mutableMapOf<Long, Rect>() }
    val orderedAlbumIds = remember(customAlbums) { customAlbums.map { it.id } }
    val latestOrderedAlbumIds by rememberUpdatedState(orderedAlbumIds)
    val latestSelectedAlbumIds by rememberUpdatedState(selectedAlbumIds)
    val latestOnSelectedAlbumIdsChange by rememberUpdatedState(onSelectedAlbumIdsChange)
    val latestCustomRows by rememberUpdatedState(customRows)
    var lastAlbumAnchorId by remember { mutableStateOf<Long?>(null) }
    var dragActive by remember { mutableStateOf(false) }
    var dragAutoScrollSpeed by remember { mutableFloatStateOf(0f) }
    var dragAnchorId by remember { mutableStateOf<Long?>(null) }
    var dragBaseSelection by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var dragLastRootX by remember { mutableFloatStateOf(0f) }
    var dragLastRootY by remember { mutableFloatStateOf(0f) }
    var listTopY by remember { mutableFloatStateOf(0f) }
    var listBottomY by remember { mutableFloatStateOf(0f) }
    var listWidthPx by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(isAlbumSelectionMode) {
        if (!isAlbumSelectionMode) {
            lastAlbumAnchorId = null
            dragActive = false
            dragAutoScrollSpeed = 0f
            dragAnchorId = null
        }
    }

    LaunchedEffect(dragActive, dragAutoScrollSpeed) {
        while (dragActive && dragAutoScrollSpeed != 0f) {
            albumsListState.scrollBy(dragAutoScrollSpeed)
            val anchor = dragAnchorId
            if (anchor != null) {
                val hitId = customAlbumBoundsMap.entries.firstOrNull {
                    it.value.contains(Offset(dragLastRootX, dragLastRootY))
                }?.key
                if (hitId != null) {
                    val rangeSet = SelectionRangeHelper.computeRangeSelection(
                        orderedIds = latestOrderedAlbumIds,
                        baseSelection = dragBaseSelection,
                        anchorId = anchor,
                        currentId = hitId
                    )
                    if (rangeSet != latestSelectedAlbumIds) {
                        latestOnSelectedAlbumIdsChange(rangeSet)
                    }
                }
            }
            delay(16L)
        }
    }

    BackHandler(enabled = isAlbumSelectionMode) {
        onSelectedAlbumIdsChange(emptySet())
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("screen_albums")
    ) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        if (isAlbumSelectionMode) {
            val allSelected = customAlbums.isNotEmpty() && customAlbums.all { it.id in selectedAlbumIds }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("albums_selection_top_bar")
            ) {
                CircularIconButton(
                    onClick = { onSelectedAlbumIdsChange(emptySet()) },
                    testTag = "albums_selection_close"
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_close_selection))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.selection_count, selectedAlbumIds.size),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        if (allSelected) {
                            onSelectedAlbumIdsChange(emptySet())
                        } else {
                            onSelectedAlbumIdsChange(customAlbums.mapTo(LinkedHashSet()) { it.id })
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("albums_selection_select_all")
                ) {
                    Text(
                        text = stringResource(
                            if (allSelected) R.string.selection_clear_all else R.string.selection_select_all
                        ),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        } else {
            // Header row: large bold "Albums" + Settings circle + solid blue "+" circle.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.nav_albums),
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                CircularIconButton(
                    onClick = onOpenSettings,
                    testTag = "albums_settings_button"
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.cd_open_settings),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    onClick = { showCreateDialog = true },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("albums_create_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.cd_new_album),
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }

        val hasPartialBanner = accessState == MediaAccessState.PARTIAL
        val hasStories = stories.isNotEmpty()

        LazyColumn(
            state = albumsListState,
            userScrollEnabled = !dragActive,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .onGloballyPositioned { coords ->
                    val b = coords.boundsInRoot()
                    listTopY = b.top
                    listBottomY = b.bottom
                    listWidthPx = b.width.coerceAtLeast(1f)
                }
                .pointerInput(isAlbumSelectionMode) {
                    if (isAlbumSelectionMode) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val rootX = offset.x
                                val rootY = listTopY + offset.y
                                val hitId = customAlbumBoundsMap.entries.firstOrNull {
                                    it.value.contains(Offset(rootX, rootY))
                                }?.key
                                if (hitId != null) {
                                    dragActive = true
                                    dragLastRootX = rootX
                                    dragLastRootY = rootY
                                    val anchor = lastAlbumAnchorId ?: hitId
                                    dragAnchorId = anchor
                                    dragBaseSelection = latestSelectedAlbumIds
                                    lastAlbumAnchorId = anchor
                                    val range = SelectionRangeHelper.computeRangeSelection(
                                        orderedIds = latestOrderedAlbumIds,
                                        baseSelection = dragBaseSelection,
                                        anchorId = anchor,
                                        currentId = hitId
                                    )
                                    latestOnSelectedAlbumIdsChange(range)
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
                                if (!dragActive) return@detectDragGestures
                                change.consume()
                                val rootX = change.position.x
                                val rootY = listTopY + change.position.y
                                dragLastRootX = rootX
                                dragLastRootY = rootY
                                dragAutoScrollSpeed = when {
                                    rootY < listTopY + 120f -> -20f
                                    rootY > listBottomY - 140f -> 20f
                                    else -> 0f
                                }
                                val hitId = customAlbumBoundsMap.entries.firstOrNull {
                                    it.value.contains(Offset(rootX, rootY))
                                }?.key
                                if (hitId != null) {
                                    val anchor = dragAnchorId ?: hitId.also {
                                        dragAnchorId = it
                                        lastAlbumAnchorId = it
                                    }
                                    val range = SelectionRangeHelper.computeRangeSelection(
                                        orderedIds = latestOrderedAlbumIds,
                                        baseSelection = dragBaseSelection,
                                        anchorId = anchor,
                                        currentId = hitId
                                    )
                                    if (range != latestSelectedAlbumIds) {
                                        latestOnSelectedAlbumIdsChange(range)
                                    }
                                }
                            }
                        )
                    } else {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                val rootX = offset.x
                                val rootY = listTopY + offset.y
                                val hitId = customAlbumBoundsMap.entries.firstOrNull {
                                    it.value.contains(Offset(rootX, rootY))
                                }?.key ?: albumsListState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                    val key = info.key as? String ?: return@firstOrNull false
                                    key.startsWith("custom_row_") &&
                                        offset.y >= info.offset && offset.y <= info.offset + info.size
                                }?.let { info ->
                                    val rowIdx = (info.key as String).removePrefix("custom_row_").toIntOrNull()
                                    val rowAlbums = rowIdx?.let { latestCustomRows.getOrNull(it) }
                                    if (rowAlbums != null && rowAlbums.isNotEmpty()) {
                                        val colIdx = if (rowAlbums.size > 1 && offset.x >= listWidthPx / 2f) 1 else 0
                                        rowAlbums.getOrNull(colIdx)?.id
                                    } else null
                                }
                                if (hitId != null) {
                                    dragActive = true
                                    dragLastRootX = rootX
                                    dragLastRootY = rootY
                                    dragAnchorId = hitId
                                    lastAlbumAnchorId = hitId
                                    dragBaseSelection = latestSelectedAlbumIds
                                    latestOnSelectedAlbumIdsChange(latestSelectedAlbumIds + hitId)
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
                                if (!dragActive) return@detectDragGesturesAfterLongPress
                                change.consume()
                                val rootX = change.position.x
                                val rootY = listTopY + change.position.y
                                dragLastRootX = rootX
                                dragLastRootY = rootY
                                dragAutoScrollSpeed = when {
                                    rootY < listTopY + 120f -> -20f
                                    rootY > listBottomY - 140f -> 20f
                                    else -> 0f
                                }
                                val hitId = customAlbumBoundsMap.entries.firstOrNull {
                                    it.value.contains(Offset(rootX, rootY))
                                }?.key
                                if (hitId != null) {
                                    val anchor = dragAnchorId ?: hitId.also {
                                        dragAnchorId = it
                                        lastAlbumAnchorId = it
                                    }
                                    val range = SelectionRangeHelper.computeRangeSelection(
                                        orderedIds = latestOrderedAlbumIds,
                                        baseSelection = dragBaseSelection,
                                        anchorId = anchor,
                                        currentId = hitId
                                    )
                                    if (range != latestSelectedAlbumIds) {
                                        latestOnSelectedAlbumIdsChange(range)
                                    }
                                }
                            }
                        )
                    }
                }
                .testTag("albums_list")
        ) {
            if (hasPartialBanner) {
                item(key = "partial_access_banner", contentType = "banner") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("albums_partial_access_banner")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp)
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
                                        .testTag("albums_partial_open_settings_button")
                                ) {
                                    Text(stringResource(R.string.perm_open_settings))
                                }
                                TextButton(
                                    onClick = onRequestAccess,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("albums_partial_allow_all_button")
                                ) {
                                    Text(stringResource(R.string.perm_manage_button))
                                }
                            }
                        }
                    }
                }
            }

            // Suggested offline event Stories carousel
            if (hasStories) {
                item(key = "stories_header", contentType = "section_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = if (hasPartialBanner) 24.dp else 0.dp, bottom = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = storiesHeading,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                item(key = "stories_row", contentType = "stories_row") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("albums_stories_row")
                    ) {
                        items(stories, key = { it.id }, contentType = { "story_card" }) { story ->
                            EventStoryCard(
                                story = story,
                                throttleColdLoads = isFastScrolling,
                                onClick = { onOpenAlbum(OpenAlbum.Story(story.id, story.title)) }
                            )
                        }
                    }
                }
            }

            // "Sorted for you" 3-column grid (flattened per row for smooth lazy recycling)
            item(key = "auto_header", contentType = "section_header") {
                Text(
                    text = sortedHeading,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(
                        top = if (hasPartialBanner || hasStories) 24.dp else 0.dp,
                        bottom = 14.dp
                    )
                )
            }
            itemsIndexed(
                items = autoRows,
                key = { rowIdx, _ -> "auto_row_$rowIdx" },
                contentType = { _, _ -> "auto_row" }
            ) { rowIdx, rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (rowIdx > 0) 16.dp else 0.dp)
                ) {
                    rowItems.forEach { summary ->
                        val title = autoAlbumTitle(summary.type)
                        val subtitle = if (!customize.showItemCounts) {
                            ""
                        } else if (summary.type == AutoAlbumType.PLACES) {
                            stringResource(R.string.albums_cities_count, summary.cityCount)
                        } else {
                            "%,d".format(summary.items.size)
                        }
                        AutoAlbumTile(
                            type = summary.type,
                            title = title,
                            subtitle = subtitle,
                            coverItem = summary.items.firstOrNull(),
                            throttleColdLoads = isFastScrolling,
                            onClick = { onOpenAlbum(OpenAlbum.Auto(summary.type, title)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // "Device folders" flattened per row for smooth lazy recycling
            if (folderRows.isNotEmpty()) {
                item(key = "folders_header", contentType = "section_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp, bottom = 14.dp)
                            .testTag("albums_device_folders_grid")
                    ) {
                        Text(
                            text = foldersHeading,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "%,d".format(deviceFolders.size),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                itemsIndexed(
                    items = folderRows,
                    key = { rowIdx, _ -> "folder_row_$rowIdx" },
                    contentType = { _, _ -> "folder_row" }
                ) { rowIdx, rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (rowIdx > 0) 16.dp else 0.dp)
                    ) {
                        rowItems.forEach { folder ->
                            DeviceFolderTile(
                                folder = folder,
                                showItemCounts = customize.showItemCounts,
                                throttleColdLoads = isFastScrolling,
                                onClick = { onOpenAlbum(OpenAlbum.Folder(folder.folderKey, folder.displayName)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // "My albums" 2-column larger rounded landscape cards (flattened per row)
            item(key = "custom_header", contentType = "section_header") {
                Text(
                    text = myAlbumsHeading,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 24.dp, bottom = 14.dp)
                )
            }
            if (customRows.isEmpty()) {
                item(key = "custom_empty", contentType = "empty") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = stringResource(R.string.empty_albums_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = stringResource(R.string.empty_albums_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = customRows,
                    key = { rowIdx, _ -> "custom_row_$rowIdx" },
                    contentType = { _, _ -> "custom_row" }
                ) { rowIdx, rowAlbums ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (rowIdx > 0) 18.dp else 0.dp)
                    ) {
                        rowAlbums.forEachIndexed { colIdx, album ->
                            val globalIdx = rowIdx * 2 + colIdx
                            val items = albumItemsMap[album.id].orEmpty()
                            val isSelected = album.id in selectedAlbumIds
                            CustomAlbumCard(
                                album = album,
                                count = items.size,
                                coverItem = items.firstOrNull(),
                                canMoveUp = globalIdx > 0,
                                canMoveDown = globalIdx < customAlbums.lastIndex,
                                isSelectionMode = isAlbumSelectionMode,
                                isSelected = isSelected,
                                showItemCounts = customize.showItemCounts,
                                throttleColdLoads = isFastScrolling,
                                trackBounds = isAlbumSelectionMode || dragActive,
                                onBoundsChanged = { bounds -> customAlbumBoundsMap[album.id] = bounds },
                                onOpen = {
                                    if (isAlbumSelectionMode) {
                                        lastAlbumAnchorId = album.id
                                        val next = if (isSelected) selectedAlbumIds - album.id else selectedAlbumIds + album.id
                                        onSelectedAlbumIdsChange(next)
                                    } else {
                                        onOpenAlbum(OpenAlbum.Custom(album.id, album.name))
                                    }
                                },
                                onLongClick = {
                                    lastAlbumAnchorId = album.id
                                    onSelectedAlbumIdsChange(selectedAlbumIds + album.id)
                                },
                                onRename = { renamingAlbum = album },
                                onMoveUp = { onMoveAlbum(album.id, true) },
                                onMoveDown = { onMoveAlbum(album.id, false) },
                                onDelete = { deletingAlbum = album },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowAlbums.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Phase 5 Tools row: Clean up & New photos shortcuts
            item(key = "tools_header", contentType = "section_header") {
                Text(
                    text = toolsHeading,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 24.dp, bottom = 12.dp)
                )
            }
            item(key = "tools_row", contentType = "tools_row") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AlbumToolCard(
                        icon = Icons.Outlined.CleaningServices,
                        title = stringResource(R.string.cleanup_title),
                        subtitle = if (cleanupIssueCount > 0) {
                            stringResource(R.string.cleanup_card_issues, cleanupIssueCount)
                        } else {
                            stringResource(R.string.cleanup_card_ready)
                        },
                        testTag = "albums_cleanup_card",
                        onClick = onOpenCleanUp,
                        modifier = Modifier.weight(1f)
                    )
                    AlbumToolCard(
                        icon = Icons.Outlined.AutoAwesome,
                        title = stringResource(R.string.new_photos_title),
                        subtitle = if (newEventCount > 0) {
                            stringResource(R.string.new_photos_card_count, newEventCount)
                        } else {
                            stringResource(R.string.new_photos_card_ready)
                        },
                        testTag = "albums_new_photos_card",
                        onClick = onOpenNewPhotos,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Bottom Trash shortcut card (60-day recovery)
            item(key = "trash_card", contentType = "trash_card") {
                Surface(
                    onClick = onOpenTrash,
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp)
                        .testTag("albums_trash_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = trashHeading,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (trashCount == 0) {
                                    stringResource(R.string.albums_trash_card_empty)
                                } else {
                                    stringResource(R.string.albums_trash_card_count, trashCount)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

        // Fast scrollable section jump bar on the right edge of Albums tab.
        SectionScrollbar(
            listState = albumsListState,
            totalItems = totalListItems,
            markers = sectionMarkers,
            topPaddingDp = 88,
            bottomPaddingDp = 104,
            trackTestTag = "albums_section_scrollbar_track",
            bubbleTestTag = "albums_section_scrollbar_bubble",
            thumbTestTag = "albums_section_scrollbar_thumb",
            modifier = Modifier.align(Alignment.CenterEnd)
        )

        if (isAlbumSelectionMode) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isDark) FloatingPillDark else FloatingPillLight,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .testTag("albums_selection_action_bar")
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    AlbumActionPillItem(
                        icon = Icons.Outlined.Share,
                        label = stringResource(R.string.albums_selection_share),
                        testTag = "albums_selection_share_button",
                        onClick = onShareSelectedAlbums,
                        modifier = Modifier.weight(1f)
                    )
                    AlbumActionPillItem(
                        icon = Icons.Outlined.DeleteOutline,
                        label = stringResource(R.string.albums_selection_delete),
                        testTag = "albums_selection_delete_button",
                        onClick = { showDeleteSelectedDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showDeleteSelectedDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteSelectedDialog = false },
            title = { Text(stringResource(R.string.albums_delete_selected_title, selectedAlbumIds.size)) },
            text = { Text(stringResource(R.string.albums_delete_selected_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteSelectedDialog = false
                        onDeleteSelectedAlbums()
                    },
                    modifier = Modifier.testTag("confirm_delete_selected_albums_button")
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSelectedDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showCreateDialog) {
        AlbumNameDialog(
            title = stringResource(R.string.album_new_title),
            initialName = "",
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                showCreateDialog = false
                onCreateAlbum(name)
            }
        )
    }

    renamingAlbum?.let { album ->
        AlbumNameDialog(
            title = stringResource(R.string.album_rename_title),
            initialName = album.name,
            confirmLabel = stringResource(R.string.action_save),
            onDismiss = { renamingAlbum = null },
            onConfirm = { newName ->
                renamingAlbum = null
                onRenameAlbum(album.id, newName)
            }
        )
    }

    deletingAlbum?.let { album ->
        AlertDialog(
            onDismissRequest = { deletingAlbum = null },
            title = { Text(stringResource(R.string.album_delete_title)) },
            text = { Text(stringResource(R.string.album_delete_body, album.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingAlbum = null
                        onDeleteAlbum(album.id)
                    },
                    modifier = Modifier.testTag("confirm_delete_album_button")
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingAlbum = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun AlbumToolCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier.testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EventStoryCard(
    story: EventStory,
    throttleColdLoads: Boolean = false,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = 2.dp,
        modifier = Modifier
            .width(196.dp)
            .height(232.dp)
            .testTag("story_card_${story.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val request = remember(story.coverItem.uri, story.coverItem.isVideo, throttleColdLoads) {
                ImageRequest.Builder(context)
                    .data(story.coverItem.uri)
                    .size(480)
                    .applyScrollThrottle(throttleColdLoads)
                    .apply { if (story.coverItem.isVideo) videoFrameMillis(500) }
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = story.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Dark bottom gradient scrim so white story titles stay crisp over any photo.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                            startY = 120f
                        )
                    )
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = story.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun autoAlbumTitle(type: AutoAlbumType): String = when (type) {
    AutoAlbumType.CAMERA -> stringResource(R.string.albums_camera)
    AutoAlbumType.SCREENSHOTS -> stringResource(R.string.albums_screenshots)
    AutoAlbumType.SCREEN_RECORDINGS -> stringResource(R.string.albums_screen_recordings)
    AutoAlbumType.WHATSAPP -> stringResource(R.string.albums_whatsapp)
    AutoAlbumType.DOWNLOADS -> stringResource(R.string.albums_downloads)
    AutoAlbumType.LARGE_VIDEOS -> stringResource(R.string.albums_large_videos)
    AutoAlbumType.PLACES -> stringResource(R.string.albums_places)
}

@Composable
private fun AutoAlbumTile(
    type: AutoAlbumType,
    title: String,
    subtitle: String,
    coverItem: MediaItem?,
    throttleColdLoads: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var loadFailed by remember(coverItem?.uri) { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("auto_album_${type.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (type == AutoAlbumType.PLACES) {
                PlacesMapArt()
            } else if (coverItem != null && !loadFailed) {
                val request = remember(coverItem.uri, coverItem.isVideo, throttleColdLoads) {
                    ImageRequest.Builder(context)
                        .data(coverItem.uri)
                        .size(320)
                        .applyScrollThrottle(throttleColdLoads)
                        .apply { if (coverItem.isVideo) videoFrameMillis(500) }
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    onError = { loadFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

// Styled map-pin artwork for the offline Places tile matching 03-Albums / 20-Albums-dark.
@Composable
private fun PlacesMapArt() {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Color(0xFFAAD3E5))
            drawCircle(Color(0xFFCDE6BE), radius = size.minDimension * 0.42f, center = Offset(size.width * 0.12f, size.height * 0.1f))
            drawCircle(Color(0xFFCDE6BE), radius = size.minDimension * 0.38f, center = Offset(size.width * 0.92f, size.height * 0.88f))
            drawLine(Color.White, Offset(0f, size.height * 0.72f), Offset(size.width, size.height * 0.35f), strokeWidth = 10f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(size.width * 0.2f, 0f), Offset(size.width * 0.68f, size.height), strokeWidth = 10f, cap = StrokeCap.Round)
        }
        Icon(
            imageVector = Icons.Outlined.LocationOn,
            contentDescription = null,
            tint = Color(0xFFD92D4E),
            modifier = Modifier.size(46.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CustomAlbumCard(
    album: AlbumEntity,
    count: Int,
    coverItem: MediaItem?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    showItemCounts: Boolean = true,
    throttleColdLoads: Boolean = false,
    trackBounds: Boolean = false,
    onBoundsChanged: (Rect) -> Unit = {},
    onOpen: () -> Unit,
    onLongClick: () -> Unit = {},
    onRename: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .onGloballyPositioned { coords ->
                if (trackBounds) onBoundsChanged(coords.boundsInRoot())
            }
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onLongClick
            )
            .testTag("custom_album_${album.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.3f)
                .clip(RoundedCornerShape(24.dp))
                .then(
                    if (isSelected) {
                        Modifier
                            .border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                            .padding(3.dp)
                            .clip(RoundedCornerShape(21.dp))
                    } else {
                        Modifier
                    }
                )
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (coverItem != null) {
                val request = remember(coverItem.uri, coverItem.isVideo, throttleColdLoads) {
                    ImageRequest.Builder(context)
                        .data(coverItem.uri)
                        .size(420)
                        .applyScrollThrottle(throttleColdLoads)
                        .apply { if (coverItem.isVideo) videoFrameMillis(500) }
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = album.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(34.dp)
                )
            }
            if (isSelectionMode) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.35f)
                        )
                        .border(2.dp, Color.White, CircleShape)
                        .testTag("custom_album_check_${album.id}")
                ) {
                    if (isSelected) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            } else {
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("custom_album_menu_${album.id}")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = stringResource(R.string.cd_album_options),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_rename)) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    if (canMoveUp) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.cd_move_up)) },
                            leadingIcon = { Icon(Icons.Outlined.ArrowUpward, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onMoveUp()
                            }
                        )
                    }
                    if (canMoveDown) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.cd_move_down)) },
                            leadingIcon = { Icon(Icons.Outlined.ArrowDownward, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onMoveDown()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
            }
        }
        Column {
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showItemCounts) {
                Text(
                    text = "%,d".format(count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AlbumNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.album_name_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("album_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim()) },
                enabled = name.trim().isNotEmpty(),
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("album_name_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun DeviceFolderTile(
    folder: FolderSummary,
    showItemCounts: Boolean = true,
    throttleColdLoads: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("device_folder_card_${folder.displayName.lowercase().replace(" ", "_")}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val cover = folder.coverItem
            if (cover != null) {
                AsyncImage(
                    model = remember(cover.uri, cover.isVideo, throttleColdLoads) {
                        ImageRequest.Builder(context)
                            .data(cover.uri)
                            .size(320)
                            .applyScrollThrottle(throttleColdLoads)
                            .apply { if (cover.isVideo) videoFrameMillis(500) }
                            .build()
                    },
                    contentDescription = folder.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (folder.isExternalVolume) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.albums_sd_badge),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Text(
            text = folder.displayName,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (showItemCounts) {
            Text(
                text = "%,d".format(folder.itemCount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

// Grid view inside any automatic album, device folder, custom album, or city inside Places.
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumDetailScreen(
    title: String,
    items: List<MediaItem>,
    cities: List<Pair<String, List<MediaItem>>> = emptyList(),
    showCityList: Boolean = false,
    columns: Int,
    cornerStyle: TileCornerStyle,
    gridDensity: GridDensity = GridDensity.from(columns, false),
    onGridDensityChange: (GridDensity) -> Unit = {},
    customize: CustomizeSettings = CustomizeSettings(
        photosPerRow = columns,
        isMonthView = gridDensity.isMonthView,
        cornerStyle = cornerStyle
    ),
    favouriteIds: Set<Long> = emptySet(),
    selectedIds: Set<Long> = emptySet(),
    onSelectionChange: (Set<Long>) -> Unit = {},
    onSelectionShare: () -> Unit = {},
    onSelectionAddToAlbum: () -> Unit = {},
    onSelectionFavourite: () -> Unit = {},
    onSelectionCleanMetadata: () -> Unit = {},
    onSelectionRemoveFromAlbum: (() -> Unit)? = null,
    onSelectionDelete: () -> Unit = {},
    onStartSlideshow: () -> Unit = {},
    mediaRevision: Map<Long, Int> = emptyMap(),
    scrollToMediaId: Long? = null,
    onScrollToMediaHandled: () -> Unit = {},
    onOpenCity: (String) -> Unit = {},
    onOpenItem: (Int) -> Unit,
    onOpenMediaItem: ((item: MediaItem, orderedItems: List<MediaItem>) -> Unit)? = null,
    onRemoveFromAlbum: ((Long) -> Unit)? = null,
    onBack: () -> Unit
) {
    val isSelectionMode = selectedIds.isNotEmpty()
    BackHandler {
        if (isSelectionMode) {
            onSelectionChange(emptySet())
        } else {
            onBack()
        }
    }
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val reduceMotion = LocalReduceMotion.current
    val todayLabel = stringResource(R.string.date_today)
    val yesterdayLabel = stringResource(R.string.date_yesterday)
    val unknownMonthLabel = stringResource(R.string.grid_month_unknown)
    val sortedItems = remember(items, customize.sortOrder) {
        MediaDateGrouper.sortItems(items, customize.sortOrder)
    }
    val albumRows = remember(sortedItems, todayLabel, yesterdayLabel, customize.sortOrder) {
        if (customize.sortOrder == MediaSortOrder.NEWEST || customize.sortOrder == MediaSortOrder.OLDEST) {
            MediaDateGrouper.groupByDayMonthYear(
                items = sortedItems,
                todayLabel = todayLabel,
                yesterdayLabel = yesterdayLabel
            )
        } else {
            sortedItems.mapIndexed { idx, media -> GalleryRow.Item(media = media, globalIndex = idx) }
        }
    }
    val monthRows = remember(sortedItems, unknownMonthLabel) {
        MediaDateGrouper.groupByYearAndMonth(sortedItems, unknownLabel = unknownMonthLabel)
    }
    val albumGridState = rememberLazyGridState()
    val monthGridState = rememberLazyGridState()
    val placesGridState = rememberLazyGridState()
    val isAlbumFastScrolling = rememberFastScrollActive(albumGridState, itemJumpThreshold = 5)
    val isPlacesFastScrolling = rememberFastScrollActive(placesGridState, itemJumpThreshold = 4)
    val latestAlbumRows by rememberUpdatedState(albumRows)
    var pendingAnchorMediaId by remember { mutableStateOf<Long?>(null) }

    val tileBoundsMap = remember { mutableMapOf<Long, Rect>() }
    val orderedItemIds = remember(sortedItems) { sortedItems.map { it.id } }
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

    LaunchedEffect(dragActive, dragAutoScrollSpeed) {
        while (dragActive && dragAutoScrollSpeed != 0f) {
            albumGridState.scrollBy(dragAutoScrollSpeed)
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

    LaunchedEffect(scrollToMediaId, albumRows, monthRows, gridDensity) {
        val targetId = scrollToMediaId ?: return@LaunchedEffect
        if (gridDensity.isMonthView) {
            val targetItem = sortedItems.firstOrNull { it.id == targetId }
            if (targetItem != null) {
                val monthIdx = if (targetItem.dateMillis <= 0L) {
                    monthRows.indexOfFirst { it is MonthGridRow.MonthTile && it.year == 0 }
                } else {
                    val d = java.time.Instant.ofEpochMilli(targetItem.dateMillis)
                        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                    monthRows.indexOfFirst { it is MonthGridRow.MonthTile && it.year == d.year && it.month == d.monthValue }
                }
                if (monthIdx >= 0) monthGridState.scrollToItem(monthIdx)
            }
        } else {
            val idx = albumRows.indexOfFirst { it is GalleryRow.Item && it.media.id == targetId }
            if (idx >= 0) albumGridState.scrollToItem(idx)
        }
        onScrollToMediaHandled()
    }

    LaunchedEffect(gridDensity, albumRows.size, monthRows.size) {
        val anchorId = pendingAnchorMediaId ?: return@LaunchedEffect
        if (gridDensity.isMonthView) {
            val targetItem = sortedItems.firstOrNull { it.id == anchorId }
            val monthIdx = if (targetItem == null) {
                -1
            } else if (targetItem.dateMillis <= 0L) {
                monthRows.indexOfFirst { it is MonthGridRow.MonthTile && it.year == 0 }
            } else {
                val d = java.time.Instant.ofEpochMilli(targetItem.dateMillis)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                monthRows.indexOfFirst { it is MonthGridRow.MonthTile && it.year == d.year && it.month == d.monthValue }
            }
            if (monthIdx >= 0) monthGridState.scrollToItem(monthIdx)
        } else {
            val idx = albumRows.indexOfFirst { it is GalleryRow.Item && it.media.id == anchorId }
            if (idx >= 0) albumGridState.scrollToItem(idx)
        }
        pendingAnchorMediaId = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("album_detail_screen")
    ) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        if (isSelectionMode) {
            val allSelected = sortedItems.isNotEmpty() && sortedItems.all { it.id in selectedIds }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .testTag("album_selection_top_bar")
            ) {
                CircularIconButton(
                    onClick = { onSelectionChange(emptySet()) },
                    testTag = "album_selection_close"
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_close_selection))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.selection_count, selectedIds.size),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        if (allSelected) {
                            onSelectionChange(emptySet())
                        } else {
                            onSelectionChange(sortedItems.mapTo(LinkedHashSet()) { it.id })
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("album_selection_select_all")
                ) {
                    Text(
                        text = stringResource(
                            if (allSelected) R.string.selection_clear_all else R.string.selection_select_all
                        ),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    CircularBackHeader(title = title, onBack = onBack, backTestTag = "album_detail_back")
                }
                if (!showCityList && items.isNotEmpty()) {
                    if (customize.showItemCounts) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.padding(end = if (items.size > 1) 8.dp else 20.dp)
                        ) {
                            Text(
                                text = "%,d".format(items.size),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("album_detail_count")
                            )
                        }
                    }
                    if (items.size > 1) {
                        Box(modifier = Modifier.padding(end = 16.dp)) {
                            CircularIconButton(
                                onClick = onStartSlideshow,
                                testTag = "album_detail_slideshow_button"
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Slideshow,
                                    contentDescription = stringResource(R.string.cd_slideshow),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showCityList) {
            if (cities.isEmpty()) {
                PlaceholderTabScreen(
                    title = stringResource(R.string.empty_places_title),
                    body = stringResource(R.string.empty_places_body),
                    icon = Icons.Outlined.LocationOn,
                    showBrandLogo = false,
                    testTag = "places_empty_state"
                )
            } else {
                val cityMarkers = remember(cities) {
                    val out = mutableListOf<SectionScrollMarker>()
                    var lastInitial = ""
                    cities.forEachIndexed { idx, (city, _) ->
                        val initial = city.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
                        if (initial != lastInitial) {
                            lastInitial = initial
                            out.add(SectionScrollMarker(idx, initial))
                        }
                    }
                    out
                }
                Box(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    LazyVerticalGrid(
                        state = placesGridState,
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = cities,
                            key = { _, pair -> pair.first },
                            contentType = { _, _ -> "city_card" }
                        ) { _, (city, cityItems) ->
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clickable { onOpenCity(city) }
                                    .testTag("place_city_$city")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1.25f)
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    val cover = cityItems.firstOrNull()
                                    if (cover != null) {
                                        AsyncImage(
                                            model = remember(cover.uri, cover.isVideo, isPlacesFastScrolling) {
                                                ImageRequest.Builder(context)
                                                    .data(cover.uri)
                                                    .size(360)
                                                    .applyScrollThrottle(isPlacesFastScrolling)
                                                    .apply { if (cover.isVideo) videoFrameMillis(500) }
                                                    .build()
                                            },
                                            contentDescription = city,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Text(
                                    text = city,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "%,d".format(cityItems.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    GridMarkerScrollbar(
                        gridState = placesGridState,
                        totalItems = cities.size,
                        markers = cityMarkers,
                        topPaddingDp = 8,
                        bottomPaddingDp = 24,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        } else if (items.isEmpty()) {
            PlaceholderTabScreen(
                title = stringResource(R.string.empty_album_items_title),
                body = stringResource(R.string.empty_album_items_body),
                icon = Icons.Outlined.PhotoLibrary,
                showBrandLogo = false,
                testTag = "album_detail_empty"
            )
        } else {
            PinchZoomGridContainer(
                density = gridDensity,
                enabled = !isSelectionMode,
                onDensityChange = { next ->
                    val anchor = if (gridDensity.isMonthView) {
                        val firstIdx = monthGridState.firstVisibleItemIndex
                        monthRows.drop(firstIdx).filterIsInstance<MonthGridRow.MonthTile>().firstOrNull()?.firstMediaId
                    } else {
                        val firstIdx = albumGridState.firstVisibleItemIndex
                        albumRows.drop(firstIdx).filterIsInstance<GalleryRow.Item>().firstOrNull()?.media?.id
                    }
                    pendingAnchorMediaId = anchor
                    onGridDensityChange(next)
                },
                modifier = Modifier
                    .widthIn(max = 600.dp)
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
                    label = "album_density_anim"
                ) { activeDensity ->
                    if (activeDensity.isMonthView) {
                        CompactMonthGrid(
                            rows = monthRows,
                            gridState = monthGridState,
                            cornerRadius = cornerStyle.radius,
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                            onMonthClick = { tile ->
                                pendingAnchorMediaId = tile.firstMediaId
                                onGridDensityChange(GridDensity.COL_3)
                            }
                        )
                    } else {
                        val activeCols = activeDensity.columns
                        val spacing = if (activeCols >= 7) {
                            (customize.tileSpacing.gap / 2f).coerceAtLeast(1.dp)
                        } else {
                            customize.tileSpacing.gap
                        }
                        LazyVerticalGrid(
                            state = albumGridState,
                            columns = GridCells.Fixed(activeCols),
                            userScrollEnabled = !isSelectionMode,
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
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
                                                }?.key ?: albumGridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                                    offset.x >= info.offset.x && offset.x <= info.offset.x + info.size.width &&
                                                        offset.y >= info.offset.y && offset.y <= info.offset.y + info.size.height
                                                }?.let { info ->
                                                    (latestAlbumRows.getOrNull(info.index) as? GalleryRow.Item)?.media?.id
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
                                .testTag("album_detail_grid")
                        ) {
                            items(
                                items = albumRows,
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
                                    is GalleryRow.Header -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 12.dp, bottom = 6.dp, start = 2.dp, end = 2.dp)
                                        ) {
                                            Text(
                                                text = row.title,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            row.subtitle?.let { sub ->
                                                Text(
                                                    text = sub,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    is GalleryRow.Item -> {
                                        val item = row.media
                                        val rev = mediaRevision[item.id] ?: 0
                                        val isSelected = item.id in selectedIds
                                        val isFavourite = item.id in favouriteIds
                                        val compactMode = activeCols >= 7
                                        val radius = if (compactMode) {
                                            (cornerStyle.radius / 2f).coerceAtLeast(2.dp)
                                        } else {
                                            cornerStyle.radius
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(customize.tileAspect.ratio)
                                                .clip(RoundedCornerShape(radius))
                                                .then(
                                                    if (isSelected) {
                                                        Modifier
                                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                                            .padding(4.dp)
                                                            .clip(RoundedCornerShape((radius - 3.dp).coerceAtLeast(2.dp)))
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .onGloballyPositioned { coords ->
                                                    if (isSelectionMode || dragActive) {
                                                        tileBoundsMap[item.id] = coords.boundsInRoot()
                                                    }
                                                }
                                                .combinedClickable(
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            lastSelectionAnchorId = item.id
                                                            val next = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                                            onSelectionChange(next)
                                                        } else if (onOpenMediaItem != null) {
                                                            onOpenMediaItem(item, sortedItems)
                                                        } else {
                                                            onOpenItem(row.globalIndex)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        lastSelectionAnchorId = item.id
                                                        onSelectionChange(selectedIds + item.id)
                                                    }
                                                )
                                                .testTag("album_tile_${item.id}")
                                        ) {
                                            var loadFailed by remember(item.uri, rev) { mutableStateOf(false) }
                                            if (loadFailed) {
                                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                    Icon(Icons.Outlined.BrokenImage, contentDescription = null)
                                                }
                                            } else {
                                                AsyncImage(
                                                    model = remember(item.uri, item.isVideo, rev, compactMode, isAlbumFastScrolling) {
                                                        ImageRequest.Builder(context)
                                                            .data(item.uri)
                                                            .size(if (compactMode) 180 else 360)
                                                            .applyScrollThrottle(isAlbumFastScrolling)
                                                            .apply {
                                                                if (item.isVideo) videoFrameMillis(500)
                                                                if (rev > 0) {
                                                                    val key = "${item.uri}_r$rev"
                                                                    memoryCacheKey(key)
                                                                    diskCacheKey(key)
                                                                }
                                                            }
                                                            .build()
                                                    },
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
                                                        .border(1.5.dp, Color.White, CircleShape)
                                                ) {
                                                    if (isSelected) {
                                                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (compactMode) 11.dp else 14.dp))
                                                    }
                                                }
                                            } else if (isFavourite && customize.showFavouriteBadge && !compactMode) {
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
                                            if (customize.showFilenames && activeCols <= 4 && !compactMode) {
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
                                            if (item.isVideo && customize.showVideoLength && activeCols <= 5) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = Color.Black.copy(alpha = 0.72f),
                                                    modifier = Modifier
                                                        .align(if (customize.showFilenames && activeCols <= 4) Alignment.TopEnd else Alignment.BottomStart)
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
                                            if (!isSelectionMode && onRemoveFromAlbum != null && activeCols <= 5) {
                                                IconButton(
                                                    onClick = { onRemoveFromAlbum(item.id) },
                                                    modifier = Modifier.align(Alignment.TopEnd)
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = Color.Black.copy(alpha = 0.55f),
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.DeleteOutline,
                                                                contentDescription = stringResource(R.string.album_remove_from),
                                                                tint = Color.White,
                                                                modifier = Modifier.size(16.dp)
                                                            )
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
                }
                if (!gridDensity.isMonthView) {
                    DateScrollbar(
                        gridState = albumGridState,
                        rows = albumRows,
                        topPaddingDp = 8,
                        bottomPaddingDp = 24,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        }
    }

        if (isSelectionMode) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isDark) FloatingPillDark else FloatingPillLight,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 14.dp, vertical = 16.dp)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .testTag("album_selection_action_bar")
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    AlbumActionPillItem(
                        icon = Icons.Outlined.Share,
                        label = stringResource(R.string.selection_action_share),
                        testTag = "album_sel_share_button",
                        onClick = onSelectionShare,
                        modifier = Modifier.weight(1f)
                    )
                    AlbumActionPillItem(
                        icon = Icons.Outlined.Add,
                        label = stringResource(R.string.selection_action_album),
                        testTag = "album_sel_album_button",
                        onClick = onSelectionAddToAlbum,
                        modifier = Modifier.weight(1f)
                    )
                    AlbumActionPillItem(
                        icon = Icons.Outlined.FavoriteBorder,
                        label = stringResource(R.string.selection_action_favourite),
                        testTag = "album_sel_fav_button",
                        onClick = onSelectionFavourite,
                        modifier = Modifier.weight(1f)
                    )
                    AlbumActionPillItem(
                        icon = Icons.Outlined.PrivacyTip,
                        label = stringResource(R.string.selection_action_clean_meta),
                        testTag = "album_sel_clean_button",
                        onClick = onSelectionCleanMetadata,
                        modifier = Modifier.weight(1f)
                    )
                    if (onSelectionRemoveFromAlbum != null) {
                        AlbumActionPillItem(
                            icon = Icons.Outlined.RemoveCircleOutline,
                            label = stringResource(R.string.album_remove_out_short),
                            testTag = "album_sel_remove_button",
                            onClick = onSelectionRemoveFromAlbum,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AlbumActionPillItem(
                        icon = Icons.Outlined.DeleteOutline,
                        label = stringResource(R.string.selection_action_delete),
                        testTag = "album_sel_delete_button",
                        onClick = onSelectionDelete,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumActionPillItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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

// Modal bottom sheet to pick or create a custom album when adding selected photos.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumPickerSheet(
    albums: List<AlbumEntity>,
    onPickAlbum: (AlbumEntity) -> Unit,
    onCreateAndAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var creating by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
                .testTag("album_picker_sheet")
        ) {
            Text(
                text = stringResource(R.string.album_picker_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { creating = true }
                    .padding(horizontal = 12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.album_new_title),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            albums.forEach { album ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onPickAlbum(album) }
                        .padding(horizontal = 12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }

    if (creating) {
        AlbumNameDialog(
            title = stringResource(R.string.album_new_title),
            initialName = "",
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { creating = false },
            onConfirm = { newName ->
                creating = false
                onCreateAndAdd(newName)
            }
        )
    }
}
