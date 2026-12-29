package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.media.formatFileSize
import com.symbiux.memory.data.share.TransferDirection
import com.symbiux.memory.data.share.TransferPhase
import com.symbiux.memory.data.share.TransferState
import com.symbiux.memory.ui.theme.FloatingPillLight

// Full-screen accent transfer progress screen matching mockup 05-Sharing.
@Composable
fun TransferProgressScreen(
    state: TransferState,
    previewItems: List<MediaItem>,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    val isFinished = state.phase == TransferPhase.DONE ||
        state.phase == TransferPhase.CANCELLED ||
        state.phase == TransferPhase.FAILED

    BackHandler(onBack = { if (isFinished) onDone() else onCancel() })

    val animatedProgress by animateFloatAsState(
        targetValue = state.progressFraction,
        label = "transfer_progress"
    )
    val percent = (animatedProgress * 100f).toInt().coerceIn(0, 100)

    val titleText = when {
        state.peerName.isBlank() -> stringResource(R.string.transfer_waiting)
        state.direction == TransferDirection.SENDING -> stringResource(R.string.transfer_to_title, state.peerName)
        else -> stringResource(R.string.transfer_from_title, state.peerName)
    }

    val statusText = when (state.phase) {
        TransferPhase.IDLE -> stringResource(R.string.transfer_waiting)
        TransferPhase.CONNECTING -> stringResource(R.string.transfer_connecting)
        TransferPhase.TRANSFERRING -> if (state.direction == TransferDirection.SENDING) {
            stringResource(R.string.transfer_encrypting)
        } else {
            stringResource(R.string.transfer_receiving)
        }
        TransferPhase.DONE -> if (state.direction == TransferDirection.SENDING) {
            stringResource(R.string.transfer_done_sent, state.completedItems)
        } else {
            stringResource(R.string.transfer_done_received, state.completedItems)
        }
        TransferPhase.CANCELLED -> stringResource(R.string.transfer_cancelled)
        TransferPhase.FAILED -> stringResource(R.string.transfer_failed)
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primary)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("screen_transfer")
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            // Top bar with white circular back button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    onClick = { if (isFinished) onDone() else onCancel() },
                    shape = CircleShape,
                    color = Color.White,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("transfer_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                            tint = FloatingPillLight,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp)
            ) {
                // Stacked tilted photo cards matching mockup 05-Sharing.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(236.dp)
                ) {
                    FanPreviewCard(
                        item = previewItems.getOrNull(1),
                        modifier = Modifier
                            .size(width = 152.dp, height = 186.dp)
                            .offset(x = (-64).dp, y = 8.dp)
                            .rotate(-10f)
                    )
                    FanPreviewCard(
                        item = previewItems.getOrNull(2),
                        modifier = Modifier
                            .size(width = 152.dp, height = 186.dp)
                            .offset(x = 64.dp, y = 8.dp)
                            .rotate(10f)
                    )
                    FanPreviewCard(
                        item = previewItems.getOrNull(0),
                        highlighted = true,
                        modifier = Modifier
                            .size(width = 184.dp, height = 220.dp)
                    )
                }

                // Large bold percentage + progress bar + item/byte stats
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$percent%",
                        fontSize = 58.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        lineHeight = 62.sp
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.transfer_items_progress, state.completedItems, state.totalItems),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                        Text(
                            text = stringResource(
                                R.string.transfer_bytes_progress,
                                formatFileSize(state.transferredBytes),
                                formatFileSize(state.totalBytes)
                            ),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }

                    if (state.rejectedCorruptCount > 0) {
                        Text(
                            text = "${stringResource(R.string.transfer_rejected_corrupt)}: ${state.rejectedCorruptCount}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFFFD8A8)
                        )
                    }

                    // Visual 4-digit pairing code security pill
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Black.copy(alpha = 0.18f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.transfer_lock_note),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color.White.copy(alpha = 0.94f),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = state.visualCode.ifBlank { "----" },
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 2.sp
                                ),
                                color = Color.White,
                                modifier = Modifier.testTag("transfer_visual_code")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // White pill CTA: Cancel while running, Done when finished
            Button(
                onClick = { if (isFinished) onDone() else onCancel() },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = FloatingPillLight
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("transfer_action_button")
            ) {
                Text(
                    text = stringResource(if (isFinished) R.string.action_done else R.string.action_cancel),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun FanPreviewCard(
    item: MediaItem?,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White.copy(alpha = if (highlighted) 0.24f else 0.14f))
            .then(
                if (highlighted) {
                    Modifier.border(2.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
                } else {
                    Modifier
                }
            )
    ) {
        if (item != null) {
            SubcomposeAsyncImage(
                model = remember(item.uri, item.isVideo) {
                    ImageRequest.Builder(context)
                        .data(item.uri)
                        .size(400)
                        .apply { if (item.isVideo) videoFrameMillis(500) }
                        .build()
                },
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.PhotoLibrary,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(44.dp)
            )
        }
    }
}
