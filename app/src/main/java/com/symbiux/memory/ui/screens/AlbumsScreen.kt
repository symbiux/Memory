package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.symbiux.memory.data.albums.AutoAlbumSummary
import com.symbiux.memory.data.albums.AutoAlbumType
import com.symbiux.memory.data.albums.EventStory
import com.symbiux.memory.data.db.AlbumEntity
import com.symbiux.memory.data.media.GalleryRow
import com.symbiux.memory.data.media.MediaDateGrouper
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.ui.components.CircularBackHeader
import com.symbiux.memory.ui.components.DateScrollbar
import com.symbiux.memory.ui.components.CircularIconButton
import com.symbiux.memory.ui.theme.TileCornerStyle

// Representation of any openable album (automatic folder, Places, custom, or suggested story).
sealed interface OpenAlbum {
    val title: String
    data class Auto(val type: AutoAlbumType, override val title: String) : OpenAlbum
    data class Custom(val albumId: Long, override val title: String) : OpenAlbum
    data class City(val cityName: String, override val title: String = cityName) : OpenAlbum
    data class Story(val storyId: String, override val title: String) : OpenAlbum
}

// Albums screen matching 03-Albums (Light) and 20-Albums-dark (Dark),
// plus suggested event Story cards and a bottom Trash shortcut card.
@Composable
fun AlbumsScreen(
    autoAlbums: List<AutoAlbumSummary>,
    customAlbums: List<AlbumEntity>,
    albumItemsMap: Map<Long, List<MediaItem>>,
    stories: List<EventStory> = emptyList(),
    trashCount: Int = 0,
    cleanupIssueCount: Int = 0,
    newEventCount: Int = 0,
    onOpenSettings: () -> Unit,
    onOpenTrash: () -> Unit = {},
    onOpenCleanUp: () -> Unit = {},
    onOpenNewPhotos: () -> Unit = {},
    onOpenAlbum: (OpenAlbum) -> Unit,
    onCreateAlbum: (String) -> Unit,
    onRenameAlbum: (Long, String) -> Unit,
    onMoveAlbum: (Long, Boolean) -> Unit,
    onDeleteAlbum: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var renamingAlbum by remember { mutableStateOf<AlbumEntity?>(null) }
    var deletingAlbum by remember { mutableStateOf<AlbumEntity?>(null) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("screen_albums")
    ) {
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

        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .testTag("albums_list")
        ) {
            // Suggested offline event Stories carousel
            if (stories.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.albums_stories_heading),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("albums_stories_row")
                        ) {
                            items(stories, key = { it.id }) { story ->
                                EventStoryCard(
                                    story = story,
                                    onClick = { onOpenAlbum(OpenAlbum.Story(story.id, story.title)) }
                                )
                            }
                        }
                    }
                }
            }

            // "Sorted for you" 3-column grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = stringResource(R.string.albums_sorted_for_you),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val rows = autoAlbums.chunked(3)
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        rows.forEach { rowItems ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowItems.forEach { summary ->
                                    val title = autoAlbumTitle(summary.type)
                                    val subtitle = if (summary.type == AutoAlbumType.PLACES) {
                                        stringResource(R.string.albums_cities_count, summary.cityCount)
                                    } else {
                                        "%,d".format(summary.items.size)
                                    }
                                    AutoAlbumTile(
                                        type = summary.type,
                                        title = title,
                                        subtitle = subtitle,
                                        coverItem = summary.items.firstOrNull(),
                                        onClick = { onOpenAlbum(OpenAlbum.Auto(summary.type, title)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // "My albums" 2-column larger rounded landscape cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = stringResource(R.string.albums_my_albums),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (customAlbums.isEmpty()) {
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
                    } else {
                        val rows = customAlbums.chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            rows.forEachIndexed { rowIdx, rowAlbums ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    rowAlbums.forEachIndexed { colIdx, album ->
                                        val globalIdx = rowIdx * 2 + colIdx
                                        val items = albumItemsMap[album.id].orEmpty()
                                        CustomAlbumCard(
                                            album = album,
                                            count = items.size,
                                            coverItem = items.firstOrNull(),
                                            canMoveUp = globalIdx > 0,
                                            canMoveDown = globalIdx < customAlbums.lastIndex,
                                            onOpen = { onOpenAlbum(OpenAlbum.Custom(album.id, album.name)) },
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
                    }
                }
            }

            // Phase 5 Tools row: Clean up & New photos shortcuts
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.albums_tools_heading),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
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
            }

            // Bottom Trash shortcut card (60-day recovery)
            item {
                Surface(
                    onClick = onOpenTrash,
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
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
                                text = stringResource(R.string.albums_trash_card_title),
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
            val request = remember(story.coverItem.uri, story.coverItem.isVideo) {
                ImageRequest.Builder(context)
                    .data(story.coverItem.uri)
                    .size(480)
                    .apply { if (story.coverItem.isVideo) videoFrameMillis(500) }
                    .build()
            }
            SubcomposeAsyncImage(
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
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
            } else if (coverItem != null) {
                val request = remember(coverItem.uri, coverItem.isVideo) {
                    ImageRequest.Builder(context)
                        .data(coverItem.uri)
                        .size(320)
                        .apply { if (coverItem.isVideo) videoFrameMillis(500) }
                        .build()
                }
                SubcomposeAsyncImage(
                    model = request,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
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

@Composable
private fun CustomAlbumCard(
    album: AlbumEntity,
    count: Int,
    coverItem: MediaItem?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onOpen: () -> Unit,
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
            .clickable(onClick = onOpen)
            .testTag("custom_album_${album.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.3f)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (coverItem != null) {
                val request = remember(coverItem.uri, coverItem.isVideo) {
                    ImageRequest.Builder(context)
                        .data(coverItem.uri)
                        .size(420)
                        .apply { if (coverItem.isVideo) videoFrameMillis(500) }
                        .build()
                }
                SubcomposeAsyncImage(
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
        Column {
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "%,d".format(count),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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

// Grid view inside any automatic album, custom album, or city inside Places.
@Composable
fun AlbumDetailScreen(
    title: String,
    items: List<MediaItem>,
    cities: List<Pair<String, List<MediaItem>>> = emptyList(),
    showCityList: Boolean = false,
    columns: Int,
    cornerStyle: TileCornerStyle,
    onOpenCity: (String) -> Unit = {},
    onOpenItem: (Int) -> Unit,
    onOpenMediaItem: ((item: MediaItem, orderedItems: List<MediaItem>) -> Unit)? = null,
    onRemoveFromAlbum: ((Long) -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val todayLabel = stringResource(R.string.date_today)
    val yesterdayLabel = stringResource(R.string.date_yesterday)
    val sortedItems = remember(items) { MediaDateGrouper.sortCanonical(items) }
    val albumRows = remember(sortedItems, todayLabel, yesterdayLabel) {
        MediaDateGrouper.groupByDayMonthYear(
            items = sortedItems,
            todayLabel = todayLabel,
            yesterdayLabel = yesterdayLabel
        )
    }
    val albumGridState = rememberLazyGridState()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("album_detail_screen")
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(title = title, onBack = onBack, backTestTag = "album_detail_back")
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
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    itemsIndexed(cities, key = { _, pair -> pair.first }) { _, (city, cityItems) ->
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
                                    SubcomposeAsyncImage(
                                        model = ImageRequest.Builder(context).data(cover.uri).size(360).build(),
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
            Box(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                LazyVerticalGrid(
                    state = albumGridState,
                    columns = GridCells.Fixed(columns.coerceIn(2, 5)),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = albumRows,
                        key = { it.stableKey },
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
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(cornerStyle.radius))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable {
                                            if (onOpenMediaItem != null) {
                                                onOpenMediaItem(item, sortedItems)
                                            } else {
                                                onOpenItem(row.globalIndex)
                                            }
                                        }
                                        .testTag("album_tile_${item.id}")
                                ) {
                                    SubcomposeAsyncImage(
                                        model = remember(item.uri, item.isVideo) {
                                            ImageRequest.Builder(context)
                                                .data(item.uri)
                                                .size(360)
                                                .apply { if (item.isVideo) videoFrameMillis(500) }
                                                .build()
                                        },
                                        contentDescription = item.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                        error = {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                Icon(Icons.Outlined.BrokenImage, contentDescription = null)
                                            }
                                        }
                                    )
                                    if (onRemoveFromAlbum != null) {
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
