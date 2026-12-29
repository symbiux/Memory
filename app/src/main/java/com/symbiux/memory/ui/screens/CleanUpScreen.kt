package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.symbiux.memory.data.cleanup.CleanupGroup
import com.symbiux.memory.data.cleanup.CleanupGroupKind
import com.symbiux.memory.data.cleanup.CleanupScanResult
import com.symbiux.memory.data.cleanup.PoorPhotoItem
import com.symbiux.memory.data.cleanup.PoorPhotoReason
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.media.formatFileSize
import com.symbiux.memory.ui.components.CircularBackHeader
import com.symbiux.memory.ui.components.CircularIconButton
import com.symbiux.memory.ui.theme.LocalIsDarkTheme

private val KeepGreen = Color(0xFF0B7A4B)
private val RemoveRed = Color(0xFFD92D4E)
private val DarkCtaLightMode = Color(0xFF101820)

private enum class CleanupTab {
    DUPLICATES,
    BLURRY_OR_POOR
}

// Clean up screen matching 14-Clean-up mockup in Light and Dark themes.
// Every removal routes through Memory's SHA-256-verified 60-day Trash flow.
@Composable
fun CleanUpScreen(
    scanResult: CleanupScanResult,
    isScanning: Boolean,
    scanDone: Int,
    scanTotal: Int,
    autoCleanExactCopies: Boolean,
    onToggleAutoClean: (Boolean) -> Unit,
    onRescan: () -> Unit,
    onMoveToTrash: (List<MediaItem>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val isDark = LocalIsDarkTheme.current
    var activeTab by rememberSaveable { mutableStateOf(CleanupTab.DUPLICATES) }
    var selectedDeleteIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val allMediaById = remember(scanResult) {
        buildMap {
            scanResult.exactGroups.forEach { g -> g.items.forEach { put(it.id, it) } }
            scanResult.similarGroups.forEach { g -> g.items.forEach { put(it.id, it) } }
            scanResult.poorItems.forEach { put(it.item.id, it.item) }
        }
    }

    // Whenever scan results arrive or auto-clean toggles, sync default selections for exact copies only.
    // Similar shots and blurry photos are always "You choose".
    LaunchedEffect(scanResult, autoCleanExactCopies) {
        val exactDefaults = scanResult.exactGroups
            .flatMap { it.defaultDeleteIds }
            .toSet()
        selectedDeleteIds = if (autoCleanExactCopies) {
            (selectedDeleteIds.intersect(allMediaById.keys)) + exactDefaults
        } else {
            selectedDeleteIds.intersect(allMediaById.keys) - exactDefaults
        }
    }

    val selectedItems = remember(selectedDeleteIds, allMediaById) {
        selectedDeleteIds.mapNotNull { allMediaById[it] }
    }
    val selectedBytes = remember(selectedItems) {
        selectedItems.sumOf { it.sizeBytes }
    }

    fun toggleItem(itemId: Long) {
        selectedDeleteIds = if (itemId in selectedDeleteIds) {
            selectedDeleteIds - itemId
        } else {
            selectedDeleteIds + itemId
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("screen_clean_up")
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Header with circular back + bold "Clean up" + optional rescan button.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    CircularBackHeader(
                        title = stringResource(R.string.cleanup_title),
                        onBack = onBack,
                        backTestTag = "cleanup_back_button"
                    )
                }
                if (!isScanning) {
                    CircularIconButton(
                        onClick = onRescan,
                        testTag = "cleanup_rescan_button",
                        modifier = Modifier.padding(end = 20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.cleanup_rescan),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Segmented pill tabs: Duplicates | Blurry or poor.
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp)
                ) {
                    CleanupSegmentPill(
                        label = stringResource(R.string.cleanup_tab_duplicates),
                        selected = activeTab == CleanupTab.DUPLICATES,
                        testTag = "cleanup_tab_duplicates",
                        onClick = { activeTab = CleanupTab.DUPLICATES },
                        modifier = Modifier.weight(1f)
                    )
                    CleanupSegmentPill(
                        label = stringResource(R.string.cleanup_tab_blurry),
                        selected = activeTab == CleanupTab.BLURRY_OR_POOR,
                        testTag = "cleanup_tab_blurry",
                        onClick = { activeTab = CleanupTab.BLURRY_OR_POOR },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Main scrollable body.
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("cleanup_content_list")
            ) {
                if (isScanning) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cleanup_scanning_card")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(22.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CleaningServices,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(R.string.cleanup_scanning),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        if (scanTotal > 0) {
                                            Text(
                                                text = stringResource(R.string.cleanup_scanning_count, scanDone, scanTotal),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                val progress = if (scanTotal > 0) (scanDone.toFloat() / scanTotal.toFloat()).coerceIn(0f, 1f) else 0f
                                LinearProgressIndicator(
                                    progress = { progress },
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }

                when (activeTab) {
                    CleanupTab.DUPLICATES -> {
                        // Auto-clean exact copies card matching 14-Clean-up.
                        item {
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cleanup_auto_clean_card")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 16.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.cleanup_auto_clean_title),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(R.string.cleanup_auto_clean_sub),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Switch(
                                        checked = autoCleanExactCopies,
                                        onCheckedChange = onToggleAutoClean,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.testTag("cleanup_auto_clean_switch")
                                    )
                                }
                            }
                        }

                        if (!isScanning && scanResult.exactGroups.isEmpty() && scanResult.similarGroups.isEmpty()) {
                            item {
                                CleanupEmptyCard(
                                    title = stringResource(R.string.cleanup_empty_dups_title),
                                    body = stringResource(R.string.cleanup_empty_dups_body),
                                    testTag = "cleanup_empty_duplicates"
                                )
                            }
                        } else {
                            items(scanResult.exactGroups, key = { it.id }) { group ->
                                CleanupGroupSection(
                                    group = group,
                                    selectedDeleteIds = selectedDeleteIds,
                                    onToggleItem = ::toggleItem
                                )
                            }
                            items(scanResult.similarGroups, key = { it.id }) { group ->
                                CleanupGroupSection(
                                    group = group,
                                    selectedDeleteIds = selectedDeleteIds,
                                    onToggleItem = ::toggleItem
                                )
                            }
                        }
                    }

                    CleanupTab.BLURRY_OR_POOR -> {
                        if (!isScanning && scanResult.poorItems.isEmpty()) {
                            item {
                                CleanupEmptyCard(
                                    title = stringResource(R.string.cleanup_empty_poor_title),
                                    body = stringResource(R.string.cleanup_empty_poor_body),
                                    testTag = "cleanup_empty_poor"
                                )
                            }
                        } else if (scanResult.poorItems.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(R.string.cleanup_poor_heading, scanResult.poorItems.size),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = stringResource(R.string.cleanup_poor_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            items(scanResult.poorItems.chunked(3)) { rowItems ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    rowItems.forEach { poor ->
                                        PoorPhotoTile(
                                            poor = poor,
                                            selected = poor.item.id in selectedDeleteIds,
                                            onClick = { toggleItem(poor.item.id) },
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
            }
        }

        // Bottom full-width dark/light pill CTA matching 14-Clean-up.
        val hasSelection = selectedItems.isNotEmpty()
        Surface(
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Button(
                onClick = { if (hasSelection) onMoveToTrash(selectedItems) },
                enabled = hasSelection,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDark) Color.White else DarkCtaLightMode,
                    contentColor = if (isDark) DarkCtaLightMode else Color.White,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .testTag("cleanup_move_trash_button")
            ) {
                Text(
                    text = if (hasSelection) {
                        stringResource(R.string.cleanup_move_cta, selectedItems.size, formatFileSize(selectedBytes))
                    } else {
                        stringResource(R.string.cleanup_move_none)
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun CleanupSegmentPill(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CleanupGroupSection(
    group: CleanupGroup,
    selectedDeleteIds: Set<Long>,
    onToggleItem: (Long) -> Unit
) {
    val heading = when (group.kind) {
        CleanupGroupKind.EXACT_PHOTOS -> stringResource(R.string.cleanup_exact_photos_heading, group.items.size)
        CleanupGroupKind.EXACT_VIDEOS -> stringResource(R.string.cleanup_exact_videos_heading, group.items.size)
        CleanupGroupKind.SIMILAR_SHOTS -> stringResource(R.string.cleanup_similar_heading, group.items.size)
    }
    val rightLabel = when (group.kind) {
        CleanupGroupKind.SIMILAR_SHOTS -> stringResource(R.string.cleanup_label_you_choose)
        else -> stringResource(R.string.cleanup_label_exact)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cleanup_group_${group.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = heading,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = rightLabel,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        group.items.chunked(3).forEach { rowItems ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowItems.forEach { item ->
                    val isKeepCandidate = item.id == group.keepItemId
                    val isSelectedForTrash = item.id in selectedDeleteIds
                    val badgeText = when {
                        isSelectedForTrash -> item.folderName.ifBlank { "Copy" }
                        isKeepCandidate && group.kind == CleanupGroupKind.SIMILAR_SHOTS ->
                            stringResource(R.string.cleanup_badge_best_keep)
                        else -> stringResource(R.string.cleanup_badge_keep)
                    }
                    CleanupMediaTile(
                        item = item,
                        selectedForTrash = isSelectedForTrash,
                        badgeText = badgeText,
                        isKeepBadge = !isSelectedForTrash,
                        onClick = { onToggleItem(item.id) },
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

@Composable
private fun PoorPhotoTile(
    poor: PoorPhotoItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = when (poor.reason) {
        PoorPhotoReason.BLURRY -> stringResource(R.string.cleanup_reason_blurry)
        PoorPhotoReason.TOO_DARK -> stringResource(R.string.cleanup_reason_dark)
        PoorPhotoReason.OVEREXPOSED -> stringResource(R.string.cleanup_reason_bright)
    }
    CleanupMediaTile(
        item = poor.item,
        selectedForTrash = selected,
        badgeText = label,
        isKeepBadge = false,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun CleanupMediaTile(
    item: MediaItem,
    selectedForTrash: Boolean,
    badgeText: String,
    isKeepBadge: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .testTag("cleanup_tile_${item.id}")
    ) {
        val request = remember(item.uri, item.isVideo) {
            ImageRequest.Builder(context)
                .data(item.uri)
                .size(320)
                .apply { if (item.isVideo) videoFrameMillis(500) }
                .build()
        }
        var loadFailed by remember(item.id) { mutableStateOf(false) }
        if (loadFailed) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(Icons.Outlined.BrokenImage, contentDescription = null)
            }
        } else {
            AsyncImage(
                model = request,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (selectedForTrash) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.40f))
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(RemoveRed)
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Bottom-left status pill ("Keep" / "Best, keep" green, or folder/reason dark).
        Surface(
            shape = RoundedCornerShape(50),
            color = if (isKeepBadge) KeepGreen else Color.Black.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun CleanupEmptyCard(
    title: String,
    body: String,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.TaskAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
