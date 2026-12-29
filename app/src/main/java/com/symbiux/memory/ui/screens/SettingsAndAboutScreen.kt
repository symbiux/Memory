package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.symbiux.memory.debug.DebugToolsProvider
import com.symbiux.memory.ui.components.CircularBackHeader

// Settings screen matching 08-Settings (Light) and 21-Settings-dark (Dark).
// Shows only features built in Phases 0-2: Customize, Trash, App permissions, About Memory,
// plus Phase 0 encrypted DB check and debug-only Nearby test.
@Composable
fun SettingsAndAboutScreen(
    trashCount: Int,
    savedTestNote: String,
    checkEntryCount: Int,
    onSaveTestNote: (String) -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenCleanUp: () -> Unit = {},
    onOpenNewPhotos: () -> Unit = {},
    onOpenTrash: () -> Unit,
    onOpenAppSettings: () -> Unit = {},
    onOpenEncryption: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenPermissions: () -> Unit = {},
    onOpenShareApp: () -> Unit = {},
    onOpenAbout: () -> Unit,
    onOpenDebugNearby: () -> Unit,
    lastBackupMillis: Long = 0L,
    lastBackupCount: Int = 0,
    onBack: () -> Unit,
    onShowMessage: (text: String, actionLabel: String?, onAction: (() -> Unit)?) -> Unit
) {
    BackHandler(onBack = onBack)

    var draftNote by rememberSaveable { mutableStateOf(savedTestNote) }
    LaunchedEffect(savedTestNote) { draftNote = savedTestNote }

    val undoLabel = stringResource(R.string.action_undo)
    val noteSavedMsg = stringResource(R.string.storage_note_saved_msg)
    val noteClearedMsg = stringResource(R.string.storage_note_cleared_msg)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.settings_title),
                onBack = onBack,
                backTestTag = "settings_back_button"
            )
        }

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp)
                .testTag("settings_list"),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Hero solid-accent Customize card matching 08-Settings / 21-Settings-dark.
            item {
                Surface(
                    onClick = onOpenCustomize,
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_customize_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 22.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_customize_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = stringResource(R.string.settings_customize_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                }
            }

            // Gallery section: Clean up, New photos, Trash (60-day recovery)
            item {
                SettingsGroupHeader(stringResource(R.string.settings_section_gallery))
                SettingsGroupCard {
                    Column {
                        SettingsRow(
                            icon = Icons.Outlined.CleaningServices,
                            title = stringResource(R.string.cleanup_title),
                            subtitle = stringResource(R.string.cleanup_row_subtitle),
                            testTag = "settings_cleanup_row",
                            onClick = onOpenCleanUp
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        SettingsRow(
                            icon = Icons.Outlined.AutoAwesome,
                            title = stringResource(R.string.new_photos_title),
                            subtitle = stringResource(R.string.new_photos_row_subtitle),
                            testTag = "settings_new_photos_row",
                            onClick = onOpenNewPhotos
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        SettingsRow(
                            icon = Icons.Outlined.DeleteOutline,
                            title = stringResource(R.string.settings_trash_title),
                            subtitle = if (trashCount == 0) {
                                stringResource(R.string.settings_trash_subtitle_empty)
                            } else {
                                stringResource(R.string.settings_trash_subtitle_count, trashCount)
                            },
                            testTag = "settings_trash_row",
                            onClick = onOpenTrash
                        )
                    }
                }
            }

            // Privacy section: Encryption & Offline status (Vault opens only via pull-down on Photos)
            item {
                SettingsGroupHeader(stringResource(R.string.settings_section_privacy))
                SettingsGroupCard {
                    Column {
                        SettingsRow(
                            icon = Icons.Outlined.Settings,
                            title = stringResource(R.string.settings_app_settings_title),
                            subtitle = stringResource(R.string.settings_app_settings_subtitle),
                            testTag = "settings_app_settings_row",
                            onClick = onOpenAppSettings
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        SettingsRow(
                            icon = Icons.Outlined.Lock,
                            title = stringResource(R.string.encryption_row_title),
                            subtitle = stringResource(R.string.encryption_row_subtitle),
                            testTag = "settings_encryption_row",
                            onClick = onOpenEncryption
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        SettingsRow(
                            icon = Icons.Outlined.Download,
                            title = stringResource(R.string.backup_title),
                            subtitle = if (lastBackupMillis <= 0L) {
                                stringResource(R.string.backup_row_subtitle_none)
                            } else {
                                stringResource(R.string.backup_row_subtitle_count, lastBackupCount)
                            },
                            testTag = "settings_backup_row",
                            onClick = onOpenBackup
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        SettingsRow(
                            icon = Icons.Outlined.Shield,
                            title = stringResource(R.string.settings_permissions_title),
                            subtitle = stringResource(R.string.settings_permissions_subtitle),
                            testTag = "settings_internet_row",
                            onClick = onOpenPermissions
                        )
                    }
                }
            }

            // About section
            item {
                SettingsGroupHeader(stringResource(R.string.settings_section_about))
                SettingsGroupCard {
                    Column {
                        SettingsRow(
                            icon = Icons.Outlined.SystemUpdateAlt,
                            title = stringResource(R.string.share_app_row_title),
                            subtitle = stringResource(R.string.share_app_row_subtitle),
                            testTag = "settings_share_app_row",
                            onClick = onOpenShareApp
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        SettingsRow(
                            icon = Icons.Outlined.Info,
                            title = stringResource(R.string.settings_about_title),
                            subtitle = stringResource(R.string.settings_about_subtitle, BuildConfig.VERSION_NAME),
                            testTag = "settings_about_row",
                            onClick = onOpenAbout
                        )
                    }
                }
            }

            // Debug-only verification tools (omitted in release builds so Settings matches the clean final design).
            if (DebugToolsProvider.isAvailable) {
                item {
                    SettingsGroupHeader(stringResource(R.string.settings_section_storage))
                    SettingsGroupCard {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.storage_status_title),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = stringResource(R.string.storage_entries_count, checkEntryCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = draftNote,
                                onValueChange = { draftNote = it },
                                label = { Text(stringResource(R.string.storage_note_label)) },
                                placeholder = { Text(stringResource(R.string.storage_note_hint)) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("db_check_note_input")
                            )
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        val previous = savedTestNote
                                        val next = draftNote.trim()
                                        onSaveTestNote(next)
                                        onShowMessage(
                                            if (next.isEmpty()) noteClearedMsg else noteSavedMsg,
                                            undoLabel
                                        ) { onSaveTestNote(previous) }
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("db_check_save_button")
                                ) {
                                    Text(stringResource(R.string.action_save))
                                }
                            }
                        }
                    }
                }
                item {
                    SettingsGroupHeader(stringResource(R.string.settings_section_debug))
                    SettingsGroupCard {
                        SettingsRow(
                            icon = Icons.Outlined.BugReport,
                            title = stringResource(R.string.debug_nearby_title),
                            subtitle = stringResource(R.string.debug_nearby_subtitle),
                            testTag = "debug_nearby_row",
                            onClick = onOpenDebugNearby
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun SettingsGroupHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
        content = content
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
