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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.symbiux.memory.data.EncryptionSettings
import com.symbiux.memory.ui.components.CircularBackHeader

// Automatic Encryption settings screen matching 11-Automatic-encryption mockup.
@Composable
fun EncryptionSettingsScreen(
    settings: EncryptionSettings,
    encryptedCount: Int,
    totalCount: Int,
    cameraCount: Int,
    whatsappCount: Int,
    downloadsCount: Int,
    onToggleAutoEncrypt: (Boolean) -> Unit,
    onToggleCamera: (Boolean) -> Unit,
    onToggleWhatsApp: (Boolean) -> Unit,
    onToggleDownloads: (Boolean) -> Unit,
    onSetRemoveAfterBackup: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val safeTotal = totalCount.coerceAtLeast(1)
    val progress = (encryptedCount.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("screen_encryption_settings")
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.encryption_title),
                onBack = onBack,
                backTestTag = "encryption_back_button"
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Dark summary card matching 11-Automatic-encryption.
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFF0D131C),
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(22.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "%,d".format(encryptedCount),
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.encryption_count_sub, totalCount),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            color = VaultDotStroke,
                            trackColor = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Text(
                            text = stringResource(R.string.encryption_charging_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                    }
                }
            }

            // Vault-only policy card — makes clear no regular gallery photos are encrypted.
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encryption_vault_only_card")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.encryption_vault_only_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.encryption_vault_only_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Read-only folder status card confirming regular folders stay unencrypted.
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.encryption_folders_heading),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val otherCount = (totalCount - encryptedCount - cameraCount - whatsappCount - downloadsCount).coerceAtLeast(0)
                        Column {
                            FolderStatusRow(
                                title = stringResource(R.string.albums_camera),
                                subtitle = "%,d items".format(cameraCount),
                                badge = stringResource(R.string.encryption_folder_unencrypted),
                                testTag = "encryption_folder_camera_status"
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                            FolderStatusRow(
                                title = stringResource(R.string.albums_whatsapp),
                                subtitle = "%,d items".format(whatsappCount),
                                badge = stringResource(R.string.encryption_folder_unencrypted),
                                testTag = "encryption_folder_whatsapp_status"
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                            FolderStatusRow(
                                title = stringResource(R.string.albums_downloads),
                                subtitle = "%,d items".format(downloadsCount),
                                badge = stringResource(R.string.encryption_folder_unencrypted),
                                testTag = "encryption_folder_downloads_status"
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                            FolderStatusRow(
                                title = stringResource(R.string.encryption_other_folders),
                                subtitle = if (otherCount > 0) {
                                    "%,d items".format(otherCount)
                                } else {
                                    stringResource(R.string.encryption_other_folders_sub)
                                },
                                badge = stringResource(R.string.encryption_folder_unencrypted),
                                testTag = "encryption_folder_other_status"
                            )
                        }
                    }
                }
            }

            // Remove unencrypted originals segmented pill.
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.encryption_remove_heading),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(4.dp)
                        ) {
                            val options = listOf(
                                true to stringResource(R.string.encryption_remove_after_backup),
                                false to stringResource(R.string.encryption_remove_never)
                            )
                            options.forEach { (isAfter, label) ->
                                val selected = settings.removeOriginalsAfterBackup == isAfter
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                        .clickable(role = Role.RadioButton) { onSetRemoveAfterBackup(isAfter) }
                                        .testTag(if (isAfter) "encryption_remove_after" else "encryption_remove_never")
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.encryption_remove_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderStatusRow(
    title: String,
    subtitle: String,
    badge: String,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}
