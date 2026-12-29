package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.symbiux.memory.data.cleanup.EventSuggestion
import com.symbiux.memory.data.cleanup.NewPhotosOrganizer
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.ui.components.CircularIconButton
import com.symbiux.memory.ui.theme.LocalIsDarkTheme

private val SelectedChipDark = Color(0xFF101820)

// "New photos" event organizer matching 22-Organize-new-photos mockup in Light and Dark modes.
// Uses strictly offline grouping and creates regular custom albums without moving/deleting originals.
@Composable
fun NewPhotosScreen(
    suggestions: List<EventSuggestion>,
    onCreateAlbum: (name: String, items: List<MediaItem>) -> Unit,
    onDismissSuggestion: (EventSuggestion) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var expandedId by remember(suggestions) {
        mutableStateOf(suggestions.firstOrNull()?.id)
    }

    val totalNewPhotos = remember(suggestions) {
        suggestions.sumOf { it.items.size }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("screen_new_photos")
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Top bar matching 22-Organize-new-photos: circular back + bold title + summary line.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                CircularIconButton(
                    onClick = onBack,
                    testTag = "new_photos_back_button"
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_navigate_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.new_photos_title),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (suggestions.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.new_photos_summary, totalNewPhotos, suggestions.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .testTag("new_photos_list")
            ) {
                if (suggestions.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("new_photos_empty_state")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 34.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.new_photos_empty_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = stringResource(R.string.new_photos_empty_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    val active = suggestions.firstOrNull { it.id == expandedId } ?: suggestions.first()
                    item(key = "expanded_${active.id}") {
                        ExpandedEventCard(
                            suggestion = active,
                            onCreateAlbum = { name -> onCreateAlbum(name, active.items) },
                            onNotNow = { onDismissSuggestion(active) }
                        )
                    }
                    val others = suggestions.filter { it.id != active.id }
                    items(others, key = { "collapsed_${it.id}" }) { suggestion ->
                        CollapsedEventCard(
                            suggestion = suggestion,
                            onClick = { expandedId = suggestion.id }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandedEventCard(
    suggestion: EventSuggestion,
    onCreateAlbum: (String) -> Unit,
    onNotNow: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    var selectedChip by remember(suggestion.id) { mutableStateOf(suggestion.selectedChip) }
    var albumName by remember(suggestion.id) { mutableStateOf(suggestion.defaultAlbumName) }

    val previewItems = remember(suggestion.items) { suggestion.items.take(4) }
    val firstDate = suggestion.items.firstOrNull()?.dateMillis ?: System.currentTimeMillis()
    val cityGuess = remember(suggestion.timePlaceSummary) {
        val parts = suggestion.timePlaceSummary.split(",").map { it.trim() }
        if (parts.size >= 3) parts.last() else null
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("new_photos_expanded_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = suggestion.timePlaceSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = suggestion.sourceSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = suggestion.suggestedTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // 4-up rounded thumbnail strip.
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                previewItems.forEach { item ->
                    val request = remember(item.uri, item.isVideo) {
                        ImageRequest.Builder(context)
                            .data(item.uri)
                            .size(280)
                            .apply { if (item.isVideo) videoFrameMillis(500) }
                            .build()
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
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
                    }
                }
                repeat((4 - previewItems.size).coerceAtLeast(0)) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }

            Text(
                text = suggestion.reasonNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Category chips matching 22-Organize-new-photos.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                suggestion.chips.forEach { chip ->
                    val active = chip == selectedChip
                    val bg = if (active) {
                        if (isDark) Color.White else SelectedChipDark
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                    val fg = if (active) {
                        if (isDark) SelectedChipDark else Color.White
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                    Surface(
                        onClick = {
                            selectedChip = chip
                            albumName = NewPhotosOrganizer.buildAlbumName(chip, firstDate, cityGuess)
                        },
                        shape = RoundedCornerShape(50),
                        color = bg,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("new_photos_chip_$chip")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = chip,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = fg
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = albumName,
                onValueChange = { albumName = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.new_photos_album_name_hint)) },
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_photos_album_name_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        val cleaned = albumName.trim()
                        if (cleaned.isNotEmpty()) onCreateAlbum(cleaned)
                    },
                    enabled = albumName.trim().isNotEmpty(),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1.45f)
                        .heightIn(min = 54.dp)
                        .testTag("new_photos_create_button")
                ) {
                    Text(
                        text = stringResource(R.string.new_photos_create_album),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Button(
                    onClick = onNotNow,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp)
                        .testTag("new_photos_not_now_button")
                ) {
                    Text(
                        text = stringResource(R.string.new_photos_not_now),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
private fun CollapsedEventCard(
    suggestion: EventSuggestion,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val cover = suggestion.items.firstOrNull()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("new_photos_collapsed_${suggestion.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (cover != null) {
                    AsyncImage(
                        model = remember(cover.uri, cover.isVideo) {
                            ImageRequest.Builder(context)
                                .data(cover.uri)
                                .size(200)
                                .apply { if (cover.isVideo) videoFrameMillis(500) }
                                .build()
                        },
                        contentDescription = suggestion.suggestedTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = suggestion.suggestedTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = suggestion.sourceSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
