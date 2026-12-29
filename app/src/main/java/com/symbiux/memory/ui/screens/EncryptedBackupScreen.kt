package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.symbiux.memory.data.backup.BackupResult
import com.symbiux.memory.data.backup.EncryptedBackupManager
import com.symbiux.memory.data.backup.RestoreResult
import com.symbiux.memory.ui.components.CircularBackHeader
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Encrypted offline backup & restore screen (Settings → Privacy → Encrypted backup).
// Uses Android Storage Access Framework (zero storage permission, zero internet).
@Composable
fun EncryptedBackupScreen(
    lastBackupMillis: Long,
    lastBackupCount: Int,
    vaultUnlocked: Boolean,
    lockedVaultCount: Int,
    onCreateBackup: suspend (android.net.Uri, String, String) -> BackupResult,
    onRestoreBackup: suspend (android.net.Uri, String) -> RestoreResult,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()

    var createPassphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var restorePassphrase by remember { mutableStateOf("") }
    var showCreatePw by remember { mutableStateOf(false) }
    var showRestorePw by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val defaultFileName = remember {
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        "Memory_Backup_$stamp${EncryptedBackupManager.DEFAULT_FILE_EXTENSION}"
    }

    val createLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isWorking = true
        statusMessage = null
        isError = false
        scope.launch {
            val result = onCreateBackup(uri, createPassphrase, defaultFileName)
            isWorking = false
            when (result) {
                is BackupResult.Success -> {
                    createPassphrase = ""
                    confirmPassphrase = ""
                    val msg = if (result.includedVault) {
                        "Saved verified backup (${result.albumCount} albums, ${result.favouriteCount} favourites, ${result.vaultItemCount} Vault items)."
                    } else {
                        "Saved verified backup (${result.albumCount} albums, ${result.favouriteCount} favourites). Vault was locked so locked items were not included."
                    }
                    statusMessage = msg
                    onShowMessage(msg)
                }
                is BackupResult.Failed -> {
                    isError = true
                    statusMessage = result.reason
                    onShowMessage(result.reason)
                }
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isWorking = true
        statusMessage = null
        isError = false
        scope.launch {
            val result = onRestoreBackup(uri, restorePassphrase)
            isWorking = false
            when (result) {
                is RestoreResult.Success -> {
                    restorePassphrase = ""
                    val base = "Restored ${result.albumCount} albums, ${result.favouriteCount} favourites, ${result.vaultItemCount} Vault items, and ${result.preferencesCount} settings."
                    val msg = if (result.skippedVaultReason != null) "$base ${result.skippedVaultReason}" else base
                    statusMessage = msg
                    onShowMessage(msg)
                }
                is RestoreResult.Failed -> {
                    isError = true
                    statusMessage = result.reason
                    onShowMessage(result.reason)
                }
            }
        }
    }

    val formattedLastBackup = remember(lastBackupMillis) {
        if (lastBackupMillis <= 0L) null
        else SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(lastBackupMillis))
    }

    val canSaveBackup = createPassphrase.length >= EncryptedBackupManager.MIN_PASSPHRASE_LENGTH &&
        createPassphrase == confirmPassphrase &&
        !isWorking

    val canRestoreBackup = restorePassphrase.isNotEmpty() && !isWorking

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("screen_encrypted_backup")
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.backup_title),
                onBack = onBack,
                backTestTag = "backup_back_button"
            )
        }

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp)
                .testTag("backup_list"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Backup status banner
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (formattedLastBackup == null) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = if (formattedLastBackup == null) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (formattedLastBackup == null) {
                                    stringResource(R.string.backup_status_none_title)
                                } else {
                                    stringResource(R.string.backup_status_done_title)
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (formattedLastBackup == null) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                            Text(
                                text = if (formattedLastBackup == null) {
                                    stringResource(R.string.backup_status_none_sub)
                                } else {
                                    stringResource(R.string.backup_status_done_sub, formattedLastBackup, lastBackupCount)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (formattedLastBackup == null) {
                                    MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                }
                            )
                        }
                    }
                }
            }

            if (statusMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            // Create encrypted backup card
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Upload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.backup_create_heading),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Text(
                            text = if (vaultUnlocked) {
                                stringResource(R.string.backup_vault_included_note, lockedVaultCount)
                            } else {
                                stringResource(R.string.backup_vault_locked_note)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = createPassphrase,
                            onValueChange = { createPassphrase = it },
                            label = { Text(stringResource(R.string.backup_passphrase_label)) },
                            singleLine = true,
                            visualTransformation = if (showCreatePw) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showCreatePw = !showCreatePw }) {
                                    Icon(
                                        imageVector = if (showCreatePw) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = stringResource(R.string.backup_toggle_passphrase)
                                    )
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_create_passphrase_input")
                        )
                        OutlinedTextField(
                            value = confirmPassphrase,
                            onValueChange = { confirmPassphrase = it },
                            label = { Text(stringResource(R.string.backup_confirm_passphrase_label)) },
                            singleLine = true,
                            visualTransformation = if (showCreatePw) VisualTransformation.None else PasswordVisualTransformation(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_confirm_passphrase_input")
                        )
                        Button(
                            onClick = { createLauncher.launch(defaultFileName) },
                            enabled = canSaveBackup,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("backup_save_button")
                        ) {
                            if (isWorking) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            Text(
                                text = stringResource(R.string.backup_save_cta),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Restore from backup card
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.backup_restore_heading),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Text(
                            text = stringResource(R.string.backup_restore_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = restorePassphrase,
                            onValueChange = { restorePassphrase = it },
                            label = { Text(stringResource(R.string.backup_passphrase_label)) },
                            singleLine = true,
                            visualTransformation = if (showRestorePw) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showRestorePw = !showRestorePw }) {
                                    Icon(
                                        imageVector = if (showRestorePw) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = stringResource(R.string.backup_toggle_passphrase)
                                    )
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_restore_passphrase_input")
                        )
                        OutlinedButton(
                            onClick = { restoreLauncher.launch(arrayOf("*/*")) },
                            enabled = canRestoreBackup,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("backup_restore_button")
                        ) {
                            Text(
                                text = stringResource(R.string.backup_restore_cta),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Security explanation
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.backup_security_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(28.dp)) }
        }
    }
}
