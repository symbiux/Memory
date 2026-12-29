package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.media.formatDuration
import com.symbiux.memory.data.media.formatFileSize
import com.symbiux.memory.ui.components.ShareMenuCard
import com.symbiux.memory.ui.theme.FloatingPillDark
import com.symbiux.memory.ui.theme.LocalReduceMotion
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Clean full-screen photo & video viewer:
// circular dark back button, bold timestamp + city subtitle, swipe left/right navigation,
// pinch & double-tap zoom without swipe interference, and floating dark pill action bar.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaViewerScreen(
    items: List<MediaItem>,
    initialIndex: Int,
    sourceBounds: Rect?,
    favouriteIds: Set<Long>,
    placeNames: Map<Long, String> = emptyMap(),
    initialMediaId: Long? = null,
    onSetFavourite: (MediaItem, Boolean) -> Unit,
    onDeleteItem: (MediaItem) -> Unit,
    onEditItem: (MediaItem) -> Unit = {},
    onShareAnotherPhone: (MediaItem) -> Unit = {},
    onShareOtherApps: (MediaItem) -> Unit = {},
    onShowMessage: (text: String, actionLabel: String?, onAction: (() -> Unit)?) -> Unit,
    onDismiss: () -> Unit
) {
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    // Resolve the exact tapped photo by stable MediaStore ID first so index shifts can never open the wrong item.
    val resolvedInitial = remember(items, initialIndex, initialMediaId) {
        val byId = initialMediaId?.let { id -> items.indexOfFirst { it.id == id } } ?: -1
        if (byId >= 0) byId else initialIndex.coerceIn(0, items.lastIndex)
    }
    val pagerState = rememberPagerState(initialPage = resolvedInitial, pageCount = { items.size })
    val reduceMotion = LocalReduceMotion.current
    val scope = rememberCoroutineScope()

    var controlsVisible by remember { mutableStateOf(true) }
    var showDetails by remember { mutableStateOf(false) }
    var showShareMenu by remember { mutableStateOf(false) }
    var isCurrentZoomed by remember { mutableStateOf(false) }

    val openProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            openProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            )
        }
    }

    // Reset zoom state whenever the user swipes to a different photo/video.
    LaunchedEffect(pagerState.currentPage) {
        isCurrentZoomed = false
    }

    fun closeWithAnimation() {
        if (reduceMotion) {
            onDismiss()
        } else {
            scope.launch {
                openProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                )
                onDismiss()
            }
        }
    }

    BackHandler(onBack = ::closeWithAnimation)

    val currentItem = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]
    val isCurrentFav = currentItem.id in favouriteIds
    val currentPlace = placeNames[currentItem.id]
    val undoLabel = stringResource(R.string.action_undo)
    val favAddedMsg = stringResource(R.string.favourite_added_msg)
    val favRemovedMsg = stringResource(R.string.favourite_removed_msg)

    val headerTimestamp = remember(currentItem.dateMillis) {
        if (currentItem.dateMillis <= 0L) {
            currentItem.displayName
        } else {
            val fmt = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.getDefault())
            Instant.ofEpochMilli(currentItem.dateMillis).atZone(ZoneId.systemDefault()).format(fmt)
        }
    }

    val dragFraction = (dragOffsetY / 520f).coerceIn(0f, 1f)
    val combinedScale = (0.35f + 0.65f * openProgress.value) * (1f - 0.35f * dragFraction)
    val bgAlpha = openProgress.value * (1f - 0.72f * dragFraction)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1016).copy(alpha = bgAlpha))
            .testTag("media_viewer_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = combinedScale
                    scaleY = combinedScale
                    translationY = dragOffsetY
                    transformOrigin = if (sourceBounds != null && size.width > 0f && size.height > 0f) {
                        TransformOrigin(
                            pivotFractionX = (sourceBounds.center.x / size.width).coerceIn(0f, 1f),
                            pivotFractionY = (sourceBounds.center.y / size.height).coerceIn(0f, 1f)
                        )
                    } else {
                        TransformOrigin.Center
                    }
                    alpha = openProgress.value.coerceIn(0f, 1f)
                }
                .pointerInput(isCurrentZoomed) {
                    if (!isCurrentZoomed) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragOffsetY > 180f) {
                                    closeWithAnimation()
                                } else {
                                    dragOffsetY = 0f
                                }
                            },
                            onDragCancel = { dragOffsetY = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount > 0f || dragOffsetY > 0f) {
                                    dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                                }
                            }
                        )
                    }
                }
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isCurrentZoomed,
                pageSpacing = 12.dp,
                beyondViewportPageCount = 1,
                key = { page -> items[page].id },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("viewer_pager")
            ) { page ->
                val item = items[page]
                if (item.isVideo) {
                    MemoryVideoPlayer(
                        uri = item.uri,
                        isActivePage = page == pagerState.currentPage,
                        controlsVisible = controlsVisible,
                        onToggleControls = { controlsVisible = !controlsVisible }
                    )
                } else {
                    ZoomablePhotoPage(
                        item = item,
                        onTap = { controlsVisible = !controlsVisible },
                        onZoomChanged = { zoomed ->
                            if (page == pagerState.currentPage) isCurrentZoomed = zoomed
                        }
                    )
                }
            }
        }

        // Top controls bar matching 02-Photo-view: circular dark back + timestamp & city.
        AnimatedVisibility(
            visible = controlsVisible && openProgress.value > 0.65f,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(Color(0xFF0B1016).copy(alpha = 0.65f))
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    onClick = ::closeWithAnimation,
                    shape = CircleShape,
                    color = FloatingPillDark,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("viewer_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerTimestamp,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!currentPlace.isNullOrBlank()) {
                        Text(
                            text = currentPlace,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Clean bottom floating dark pill action bar (thumbnail strip removed).
        AnimatedVisibility(
            visible = controlsVisible && openProgress.value > 0.65f,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 18.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (showShareMenu) {
                    ShareMenuCard(
                        onAnotherPhone = {
                            showShareMenu = false
                            onShareAnotherPhone(currentItem)
                        },
                        onOtherApps = {
                            showShareMenu = false
                            onShareOtherApps(currentItem)
                        },
                        modifier = Modifier
                            .align(Alignment.Start)
                            .padding(horizontal = 24.dp)
                    )
                }

                // Floating dark pill action bar: Share, Edit, Favourite, Info, Delete.
                Surface(
                    shape = RoundedCornerShape(50),
                    color = FloatingPillDark,
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        ViewerPillAction(
                            icon = Icons.Outlined.Share,
                            label = stringResource(R.string.viewer_action_share),
                            tint = Color.White,
                            testTag = "viewer_share_button",
                            onClick = { showShareMenu = !showShareMenu },
                            modifier = Modifier.weight(1f)
                        )
                        ViewerPillAction(
                            icon = Icons.Outlined.Edit,
                            label = stringResource(R.string.viewer_action_edit),
                            tint = Color.White,
                            testTag = "viewer_edit_button",
                            onClick = {
                                showShareMenu = false
                                onEditItem(currentItem)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ViewerPillAction(
                            icon = if (isCurrentFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            label = stringResource(R.string.viewer_action_favourite),
                            tint = if (isCurrentFav) Color(0xFFFF5C77) else Color.White,
                            testTag = "viewer_favourite_button",
                            onClick = {
                                showShareMenu = false
                                val nextFav = !isCurrentFav
                                val target = currentItem
                                onSetFavourite(target, nextFav)
                                onShowMessage(
                                    if (nextFav) favAddedMsg else favRemovedMsg,
                                    undoLabel
                                ) { onSetFavourite(target, !nextFav) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ViewerPillAction(
                            icon = Icons.Outlined.Info,
                            label = stringResource(R.string.viewer_action_info),
                            tint = Color.White,
                            testTag = "viewer_details_button",
                            onClick = {
                                showShareMenu = false
                                showDetails = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ViewerPillAction(
                            icon = Icons.Outlined.DeleteOutline,
                            label = stringResource(R.string.viewer_action_delete),
                            tint = Color.White,
                            testTag = "viewer_delete_button",
                            onClick = {
                                showShareMenu = false
                                onDeleteItem(currentItem)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showDetails) {
        val sheetState = rememberModalBottomSheetState()
        val unknown = stringResource(R.string.details_unknown)
        val formattedDate = remember(currentItem.dateMillis) {
            if (currentItem.dateMillis <= 0L) {
                unknown
            } else {
                val formatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.getDefault())
                Instant.ofEpochMilli(currentItem.dateMillis)
                    .atZone(ZoneId.systemDefault())
                    .format(formatter)
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showDetails = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
                    .testTag("viewer_details_sheet")
            ) {
                Text(
                    text = stringResource(R.string.details_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                DetailRow(stringResource(R.string.details_name), currentItem.displayName)
                DetailRow(stringResource(R.string.details_type), currentItem.mimeType)
                DetailRow(stringResource(R.string.details_date), formattedDate)
                if (!currentPlace.isNullOrBlank()) {
                    DetailRow(stringResource(R.string.details_place), currentPlace)
                }
                DetailRow(stringResource(R.string.details_size), formatFileSize(currentItem.sizeBytes))
                if (currentItem.width > 0 && currentItem.height > 0) {
                    DetailRow(
                        stringResource(R.string.details_dimensions),
                        "${currentItem.width} × ${currentItem.height}"
                    )
                }
                if (currentItem.isVideo && currentItem.durationMillis > 0L) {
                    DetailRow(
                        stringResource(R.string.details_duration),
                        formatDuration(currentItem.durationMillis)
                    )
                }
                DetailRow(stringResource(R.string.details_folder), currentItem.folderName)
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun ViewerPillAction(
    icon: ImageVector,
    label: String,
    tint: Color,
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
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ZoomablePhotoPage(
    item: MediaItem,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var targetScale by remember(item.id) { mutableFloatStateOf(1f) }
    var targetOffsetX by remember(item.id) { mutableFloatStateOf(0f) }
    var targetOffsetY by remember(item.id) { mutableFloatStateOf(0f) }

    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "viewer_zoom_scale"
    )
    val offsetX by animateFloatAsState(
        targetValue = targetOffsetX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "viewer_pan_x"
    )
    val offsetY by animateFloatAsState(
        targetValue = targetOffsetY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "viewer_pan_y"
    )

    LaunchedEffect(targetScale) {
        onZoomChanged(targetScale > 1.02f)
    }

    val request = remember(item.uri) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .crossfade(120)
            .build()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (targetScale > 1.05f) {
                            targetScale = 1f
                            targetOffsetX = 0f
                            targetOffsetY = 0f
                        } else {
                            targetScale = 2.5f
                        }
                    }
                )
            }
            .pointerInput(item.id) {
                // Multi-touch pinch + zoomed pan only: single-finger swipes pass straight to HorizontalPager
                // when not zoomed, so LEFT/RIGHT navigation never fights with zoom gestures.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val shouldHandle = pressedCount >= 2 || targetScale > 1.02f
                        if (shouldHandle) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextScale = (targetScale * zoomChange).coerceIn(1f, 4f)
                            if (nextScale > 1.02f) {
                                val maxPanX = (size.width * (nextScale - 1f)) / 2f
                                val maxPanY = (size.height * (nextScale - 1f)) / 2f
                                targetOffsetX = (targetOffsetX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                targetOffsetY = (targetOffsetY + panChange.y).coerceIn(-maxPanY, maxPanY)
                            } else {
                                targetOffsetX = 0f
                                targetOffsetY = 0f
                            }
                            targetScale = nextScale
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        SubcomposeAsyncImage(
            model = request,
            contentDescription = item.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                },
            error = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BrokenImage,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(52.dp)
                    )
                    Text(
                        text = stringResource(R.string.media_damaged_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.media_damaged_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.size(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
