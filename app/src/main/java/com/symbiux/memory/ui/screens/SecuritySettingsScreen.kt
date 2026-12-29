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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.symbiux.memory.data.security.BiometricAvailability
import com.symbiux.memory.ui.components.CircularBackHeader

// App Settings screen inside nested navigation: Photos -> Settings -> App Settings -> Security -> Fingerprint Settings.
@Composable
fun AppSettingsScreen(
    appLockEnabled: Boolean,
    onOpenSecurity: () -> Unit,
    onOpenEncryption: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenPermissions: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("screen_app_settings")
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.settings_app_settings_title),
                onBack = onBack,
                backTestTag = "app_settings_back"
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        NestedSettingsRow(
                            icon = Icons.Outlined.Lock,
                            title = stringResource(R.string.security_title),
                            subtitle = if (appLockEnabled) {
                                stringResource(R.string.security_app_lock_on)
                            } else {
                                stringResource(R.string.security_app_lock_off)
                            },
                            testTag = "app_settings_security_row",
                            onClick = onOpenSecurity
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        NestedSettingsRow(
                            icon = Icons.Outlined.Shield,
                            title = stringResource(R.string.encryption_row_title),
                            subtitle = stringResource(R.string.encryption_row_subtitle),
                            testTag = "app_settings_encryption_row",
                            onClick = onOpenEncryption
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        NestedSettingsRow(
                            icon = Icons.Outlined.Download,
                            title = stringResource(R.string.backup_title),
                            subtitle = stringResource(R.string.backup_row_subtitle_none),
                            testTag = "app_settings_backup_row",
                            onClick = onOpenBackup
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        NestedSettingsRow(
                            icon = Icons.Outlined.Shield,
                            title = stringResource(R.string.settings_permissions_title),
                            subtitle = stringResource(R.string.settings_permissions_subtitle),
                            testTag = "app_settings_permissions_row",
                            onClick = onOpenPermissions
                        )
                    }
                }
            }
        }
    }
}

// Security screen managing ONLY App Lock (completely independent from Photo Vault Lock).
@Composable
fun SecuritySettingsScreen(
    appLockEnabled: Boolean,
    appLockFingerprintEnabled: Boolean,
    autoLockOnBackground: Boolean,
    onEnableAppLock: () -> Unit,
    onDisableAppLock: (currentPin: String, onResult: (String?) -> Unit) -> Unit,
    onChangeAppLockPin: (currentPin: String, newPin: String, onResult: (String?) -> Unit) -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onLockAppNow: () -> Unit,
    onOpenFingerprintSettings: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showChangePin by remember { mutableStateOf(false) }
    var showDisableDialog by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("screen_security_settings")
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.security_title),
                onBack = onBack,
                backTestTag = "security_settings_back"
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        NestedSettingsRow(
                            icon = Icons.Outlined.Lock,
                            title = stringResource(R.string.security_app_lock_title),
                            subtitle = if (appLockEnabled) {
                                stringResource(R.string.security_app_lock_on)
                            } else {
                                stringResource(R.string.security_app_lock_off)
                            },
                            testTag = "security_app_lock_row",
                            onClick = {
                                if (appLockEnabled) showDisableDialog = true else onEnableAppLock()
                            }
                        )
                        if (appLockEnabled) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                            NestedSettingsRow(
                                icon = Icons.Outlined.Pin,
                                title = stringResource(R.string.security_change_app_pin),
                                subtitle = stringResource(R.string.vault_change_pin_sub),
                                testTag = "security_change_pin_row",
                                onClick = { showChangePin = true }
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 68.dp)
                                    .clickable { onToggleAutoLock(!autoLockOnBackground) }
                                    .padding(horizontal = 20.dp, vertical = 14.dp)
                                    .testTag("security_auto_lock_row")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.security_auto_lock_bg_title),
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = stringResource(R.string.security_auto_lock_bg_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = autoLockOnBackground,
                                    onCheckedChange = onToggleAutoLock,
                                    modifier = Modifier.testTag("security_auto_lock_switch")
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        NestedSettingsRow(
                            icon = Icons.Outlined.Fingerprint,
                            title = stringResource(R.string.security_fingerprint_title),
                            subtitle = if (appLockFingerprintEnabled) {
                                stringResource(R.string.app_lock_fp_on)
                            } else {
                                stringResource(R.string.security_fingerprint_subtitle)
                            },
                            testTag = "security_fingerprint_row",
                            onClick = onOpenFingerprintSettings
                        )
                    }
                }
            }

            if (appLockEnabled) {
                item {
                    Button(
                        onClick = onLockAppNow,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("security_lock_now_button")
                    ) {
                        Text(
                            text = stringResource(R.string.security_lock_now),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.security_independent_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }
    }

    if (showChangePin) {
        ChangeSixDigitPinDialog(
            title = stringResource(R.string.security_change_app_pin),
            onSubmit = { currentPin, newPin, onResult ->
                onChangeAppLockPin(currentPin, newPin) { err ->
                    if (err == null) showChangePin = false
                    onResult(err)
                }
            },
            onDismiss = { showChangePin = false }
        )
    }

    if (showDisableDialog) {
        var pin by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        val invalidMsg = stringResource(R.string.pin_invalid_msg)
        AlertDialog(
            onDismissRequest = { showDisableDialog = false },
            title = { Text(stringResource(R.string.security_disable_app_lock), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = {
                            if (it.length <= 6 && it.all(Char::isDigit)) {
                                pin = it
                                err = null
                            }
                        },
                        label = { Text(stringResource(R.string.pin_current_label)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth().testTag("disable_app_lock_pin_input")
                    )
                    if (!err.isNullOrBlank()) {
                        Text(err.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pin.length != 6) {
                            err = invalidMsg
                        } else {
                            onDisableAppLock(pin) { error ->
                                if (error == null) showDisableDialog = false else err = error
                            }
                        }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("disable_app_lock_confirm")
                ) {
                    Text(stringResource(R.string.security_disable_app_lock))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisableDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

// Fingerprint Settings dedicated strictly to App Lock (independent from Photo Vault Lock).
@Composable
fun FingerprintSettingsScreen(
    appLockEnabled: Boolean,
    fingerprintEnabled: Boolean,
    availability: BiometricAvailability,
    isBusy: Boolean,
    onToggleFingerprint: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("screen_fingerprint_settings")
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.security_fingerprint_title),
                onBack = onBack,
                backTestTag = "fingerprint_settings_back"
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 76.dp)
                            .clickable(enabled = !isBusy && appLockEnabled && availability == BiometricAvailability.AVAILABLE) {
                                onToggleFingerprint(!fingerprintEnabled)
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                            .testTag("app_lock_fp_toggle_row")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.security_fingerprint_title),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = when {
                                    !appLockEnabled -> stringResource(R.string.app_lock_fp_setup_pin_first)
                                    availability == BiometricAvailability.NONE_ENROLLED ->
                                        stringResource(R.string.app_lock_fp_none_enrolled)
                                    availability == BiometricAvailability.UNAVAILABLE ->
                                        stringResource(R.string.app_lock_fp_unavailable)
                                    fingerprintEnabled -> stringResource(R.string.app_lock_fp_on)
                                    else -> stringResource(R.string.app_lock_fp_off)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = fingerprintEnabled,
                            enabled = !isBusy && appLockEnabled && availability == BiometricAvailability.AVAILABLE,
                            onCheckedChange = onToggleFingerprint,
                            modifier = Modifier.testTag("app_lock_fp_switch")
                        )
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.security_independent_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun NestedSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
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
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = subtitle,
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
