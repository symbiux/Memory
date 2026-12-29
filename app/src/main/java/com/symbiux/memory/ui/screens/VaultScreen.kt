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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.symbiux.memory.data.db.VaultAlbumEntity
import com.symbiux.memory.data.db.VaultItemEntity
import com.symbiux.memory.data.media.formatFileSize
import com.symbiux.memory.data.vault.VaultEncryptProgress
import java.io.File

// Always-dark Private Vault home screen matching 07-Vault mockup.
// Enables FLAG_SECURE so locked thumbnails never leak into screenshots or recents.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    albums: List<VaultAlbumEntity>,
    lockedItems: List<VaultItemEntity>,
    encryptProgress: VaultEncryptProgress,
    onDecryptPreview: suspend (VaultItemEntity) -> File?,
    onCreateLockedAlbum: (String) -> Unit,
    onMoveOutItem: (VaultItemEntity) -> Unit,
    onAddPhotosAndVideos: () -> Unit,
    onLockAndExit: () -> Unit,
    onOpenVaultSettings: () -> Unit = {}
) {
    VaultSecureFlagEffect()
    BackHandler(onBack = onLockAndExit)

    var showCreateAlbum by rememberSaveable { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<VaultItemEntity?>(null) }
    val accentColor = MaterialTheme.colorScheme.primary

    Surface(
        color = VaultBackgroundDark,
        contentColor = Color.White,
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_vault_home")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                // Header: bold "Vault" + circular accent Lock button matching 07-Vault.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.vault_title),
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = onOpenVaultSettings,
                        shape = CircleShape,
                        color = VaultCardDark,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("vault_settings_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.cd_vault_settings),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        onClick = onLockAndExit,
                        shape = CircleShape,
                        color = accentColor,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("vault_lock_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = stringResource(R.string.cd_vault_lock),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 108.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("vault_list")
                ) {
                    // Live encrypting progress card shown only when active (matches 07-Vault).
                    if (encryptProgress.active) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = VaultCardDark,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vault_encrypt_progress_card")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(18.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = accentColor.copy(alpha = 0.25f),
                                            modifier = Modifier.size(54.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Lock,
                                                    contentDescription = null,
                                                    tint = VaultDotStroke,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.vault_encrypt_progress_title),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.vault_encrypt_progress_sub,
                                                    formatFileSize(encryptProgress.doneBytes),
                                                    formatFileSize(encryptProgress.totalBytes.coerceAtLeast(1L))
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.72f)
                                            )
                                        }
                                    }
                                    val fraction = if (encryptProgress.totalBytes > 0L) {
                                        (encryptProgress.doneBytes.toFloat() / encryptProgress.totalBytes.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        color = VaultDotStroke,
                                        trackColor = Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(50))
                                    )
                                }
                            }
                        }
                    }

                    // Locked albums 2-column landscape cards matching 07-Vault.
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.vault_locked_albums),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${albums.size}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White.copy(alpha = 0.65f)
                                    )
                                    Surface(
                                        onClick = { showCreateAlbum = true },
                                        shape = CircleShape,
                                        color = VaultCardDark,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("vault_create_album_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Add,
                                                contentDescription = stringResource(R.string.cd_new_album),
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (albums.isNotEmpty()) {
                                val rows = albums.chunked(2)
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    rows.forEach { rowAlbums ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            rowAlbums.forEach { album ->
                                                val albumItems = lockedItems.filter { it.vaultAlbumId == album.id }
                                                VaultAlbumCard(
                                                    name = album.name,
                                                    count = albumItems.size,
                                                    coverItem = albumItems.firstOrNull(),
                                                    onDecryptPreview = onDecryptPreview,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            if (rowAlbums.size == 1) Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // "All locked items" 3-column grid or empty state.
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = stringResource(R.string.vault_all_locked_items),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            if (lockedItems.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(26.dp),
                                    color = VaultCardDark,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vault_empty_state")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = null,
                                            tint = VaultDotStroke,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.vault_empty_title),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                        Text(
                                            text = stringResource(R.string.vault_empty_body),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.72f)
                                        )
                                    }
                                }
                            } else {
                                val rows = lockedItems.chunked(3)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rows.forEach { rowItems ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            rowItems.forEach { entry ->
                                                VaultMediaTile(
                                                    entry = entry,
                                                    onDecryptPreview = onDecryptPreview,
                                                    onClick = { selectedItem = entry },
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
            }

            // Bottom white pill button matching 07-Vault mockup.
            Button(
                onClick = onAddPhotosAndVideos,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF0B1016)
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("vault_add_photos_button")
            ) {
                Text(
                    text = stringResource(R.string.vault_add_button),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }

    if (showCreateAlbum) {
        var name by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateAlbum = false },
            containerColor = VaultCardDark,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text(stringResource(R.string.album_new_title), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.album_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateLockedAlbum(name.trim())
                        showCreateAlbum = false
                    },
                    enabled = name.trim().isNotEmpty(),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(stringResource(R.string.action_create))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateAlbum = false }) {
                    Text(stringResource(R.string.action_cancel), color = Color.White.copy(alpha = 0.78f))
                }
            }
        )
    }

    selectedItem?.let { item ->
        ModalBottomSheet(
            onDismissRequest = { selectedItem = null },
            containerColor = VaultCardDark,
            contentColor = Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatFileSize(item.sizeBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        selectedItem = null
                        onMoveOutItem(item)
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0B1016)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("vault_move_out_button")
                ) {
                    Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.vault_unhide_action), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun VaultAlbumCard(
    name: String,
    count: Int,
    coverItem: VaultItemEntity?,
    onDecryptPreview: suspend (VaultItemEntity) -> File?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var coverFile by remember(coverItem?.id) { mutableStateOf<File?>(null) }
    LaunchedEffect(coverItem?.id) {
        if (coverItem != null) {
            coverFile = onDecryptPreview(coverItem)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.35f)
                .clip(RoundedCornerShape(22.dp))
                .background(VaultCardDark)
        ) {
            if (coverFile != null) {
                AsyncImage(
                    model = remember(coverFile) {
                        ImageRequest.Builder(context).data(coverFile).size(360).build()
                    },
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "$count items",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.65f)
        )
    }
}

@Composable
private fun VaultMediaTile(
    entry: VaultItemEntity,
    onDecryptPreview: suspend (VaultItemEntity) -> File?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var previewFile by remember(entry.id) { mutableStateOf<File?>(null) }
    LaunchedEffect(entry.id) {
        previewFile = onDecryptPreview(entry)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(VaultCardDark)
            .clickable(onClick = onClick)
            .testTag("vault_item_${entry.id}")
    ) {
        if (previewFile != null) {
            AsyncImage(
                model = remember(previewFile) {
                    ImageRequest.Builder(context).data(previewFile).size(280).build()
                },
                contentDescription = entry.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = entry.displayName,
                tint = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(22.dp)
            )
        }
        if (entry.isVideo) {
            Icon(
                imageVector = Icons.Outlined.PlayCircleOutline,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}
