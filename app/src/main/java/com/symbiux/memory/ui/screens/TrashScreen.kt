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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.symbiux.memory.data.db.TrashItemEntity
import com.symbiux.memory.data.trash.TrashManager
import com.symbiux.memory.ui.components.CircularBackHeader
import java.io.File

// 60-day Trash screen matching 12-Trash mockup.
// Displays items removed from phone storage with "X days left" (red when <= 7 days).
// Permanent delete always asks confirmation first (no Undo).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    items: List<TrashItemEntity>,
    onRestore: (TrashItemEntity) -> Unit,
    onDeletePermanently: (TrashItemEntity) -> Unit,
    onEmptyAll: () -> Unit,
    onBack: () -> Unit,
    nowMillis: Long = System.currentTimeMillis()
) {
    BackHandler(onBack = onBack)

    var selectedItem by remember { mutableStateOf<TrashItemEntity?>(null) }
    var confirmPermanentItem by remember { mutableStateOf<TrashItemEntity?>(null) }
    var confirmEmptyAll by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("trash_screen")
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.trash_title),
                onBack = onBack,
                backTestTag = "trash_back_button",
                trailingContent = if (items.isNotEmpty()) {
                    {
                        TextButton(
                            onClick = { confirmEmptyAll = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("trash_empty_all_button")
                        ) {
                            Text(
                                text = stringResource(R.string.trash_empty_all),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                } else null
            )
        }

        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Text(
                text = stringResource(R.string.trash_explanation),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )

            if (items.isEmpty()) {
                PlaceholderTabScreen(
                    title = stringResource(R.string.trash_empty_title),
                    body = stringResource(R.string.trash_empty_body),
                    icon = Icons.Outlined.DeleteOutline,
                    showBrandLogo = false,
                    testTag = "trash_empty_state"
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("trash_grid")
                ) {
                    items(items, key = { it.id }) { item ->
                        TrashTile(
                            item = item,
                            nowMillis = nowMillis,
                            onClick = { selectedItem = item }
                        )
                    }
                }
            }
        }
    }

    // Action sheet for a tapped Trash item: Restore or Delete permanently.
    selectedItem?.let { item ->
        ModalBottomSheet(
            onDismissRequest = { selectedItem = null },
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
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Button(
                    onClick = {
                        selectedItem = null
                        onRestore(item)
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("trash_restore_button")
                ) {
                    Icon(Icons.Outlined.Restore, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(stringResource(R.string.action_restore))
                }
                OutlinedButton(
                    onClick = {
                        selectedItem = null
                        confirmPermanentItem = item
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("trash_delete_forever_button")
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(stringResource(R.string.action_delete))
                }
            }
        }
    }

    // Confirmation dialog before permanent deletion (no Undo).
    confirmPermanentItem?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmPermanentItem = null },
            title = { Text(stringResource(R.string.trash_permanent_title)) },
            text = { Text(stringResource(R.string.trash_permanent_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmPermanentItem = null
                        onDeletePermanently(item)
                    },
                    modifier = Modifier.testTag("trash_confirm_permanent_delete")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmPermanentItem = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (confirmEmptyAll) {
        AlertDialog(
            onDismissRequest = { confirmEmptyAll = false },
            title = { Text(stringResource(R.string.trash_empty_all)) },
            text = { Text(stringResource(R.string.trash_empty_all_body, items.size)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmEmptyAll = false
                        onEmptyAll()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmptyAll = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun TrashTile(
    item: TrashItemEntity,
    nowMillis: Long,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val daysLeft = remember(item.expiresAtMillis, nowMillis) {
        TrashManager.daysRemaining(item.expiresAtMillis, nowMillis)
    }
    val label = if (daysLeft == 1) {
        stringResource(R.string.trash_one_day_left)
    } else {
        stringResource(R.string.trash_days_left, daysLeft)
    }
    val isUrgent = daysLeft <= 7

    val request = remember(item.privateFilePath) {
        ImageRequest.Builder(context)
            .data(File(item.privateFilePath))
            .size(320)
            .build()
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("trash_item_${item.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            var loadFailed by remember(item.id) { mutableStateOf(false) }
            if (loadFailed) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Outlined.BrokenImage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (isUrgent) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
