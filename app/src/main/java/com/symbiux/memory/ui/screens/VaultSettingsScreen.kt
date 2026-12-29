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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R

// Dedicated Photo Vault Settings screen (only reachable after unlocking Vault).
// Completely independent from App Lock settings. Always protected with FLAG_SECURE in release builds.
@Composable
fun VaultSettingsScreen(
    fingerprintEnabled: Boolean,
    autoLockOnBackground: Boolean,
    isBusy: Boolean,
    onToggleFingerprint: (Boolean) -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onChangePin: (currentPin: String, newPin: String, onResult: (String?) -> Unit) -> Unit,
    onLockImmediately: () -> Unit,
    onBack: () -> Unit
) {
    VaultSecureFlagEffect()
    BackHandler(onBack = onBack)

    var showChangePinDialog by remember { mutableStateOf(false) }

    Surface(
        color = VaultBackgroundDark,
        contentColor = Color.White,
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_vault_settings")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = VaultCardDark,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("vault_settings_back")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                            tint = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = stringResource(R.string.vault_settings_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White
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
                        color = VaultCardDark,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            // Change Vault PIN (verifies current PIN before setting new one)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 72.dp)
                                    .clickable { showChangePinDialog = true }
                                    .padding(horizontal = 20.dp, vertical = 14.dp)
                                    .testTag("vault_change_pin_row")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Pin,
                                    contentDescription = null,
                                    tint = VaultDotStroke,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.vault_change_pin_title),
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = stringResource(R.string.vault_change_pin_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                }
                            }

                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.1f),
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )

                            // Vault Fingerprint toggle (BiometricPrompt + separate Keystore key)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 72.dp)
                                    .clickable(enabled = !isBusy) { onToggleFingerprint(!fingerprintEnabled) }
                                    .padding(horizontal = 20.dp, vertical = 14.dp)
                                    .testTag("vault_fingerprint_row")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Fingerprint,
                                    contentDescription = null,
                                    tint = VaultDotStroke,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.vault_fp_title),
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = stringResource(R.string.vault_fp_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                }
                                Switch(
                                    checked = fingerprintEnabled,
                                    enabled = !isBusy,
                                    onCheckedChange = onToggleFingerprint,
                                    modifier = Modifier.testTag("vault_fingerprint_switch")
                                )
                            }

                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.1f),
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )

                            // Automatic Vault Locking on background
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 72.dp)
                                    .clickable { onToggleAutoLock(!autoLockOnBackground) }
                                    .padding(horizontal = 20.dp, vertical = 14.dp)
                                    .testTag("vault_auto_lock_row")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = VaultDotStroke,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.vault_auto_lock_bg_title),
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = stringResource(R.string.vault_auto_lock_bg_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                }
                                Switch(
                                    checked = autoLockOnBackground,
                                    onCheckedChange = onToggleAutoLock,
                                    modifier = Modifier.testTag("vault_auto_lock_switch")
                                )
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = onLockImmediately,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = VaultBackgroundDark
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("vault_lock_immediately_button")
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.vault_lock_immediately),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.vault_independent_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }
        }
    }

    if (showChangePinDialog) {
        ChangeSixDigitPinDialog(
            title = stringResource(R.string.vault_change_pin_title),
            onSubmit = { currentPin, newPin, onResult ->
                onChangePin(currentPin, newPin) { err ->
                    if (err == null) showChangePinDialog = false
                    onResult(err)
                }
            },
            onDismiss = { showChangePinDialog = false }
        )
    }
}

// Reusable 6-digit Change PIN dialog verifying current PIN + confirming new PIN.
@Composable
fun ChangeSixDigitPinDialog(
    title: String,
    onSubmit: (currentPin: String, newPin: String, onResult: (errorMsg: String?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    val invalidMsg = stringResource(R.string.pin_invalid_msg)
    val mismatchMsg = stringResource(R.string.pin_mismatch_msg)

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text(text = title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            currentPin = it
                            errorMsg = null
                        }
                    },
                    label = { Text(stringResource(R.string.pin_current_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_pin_current_input")
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            newPin = it
                            errorMsg = null
                        }
                    },
                    label = { Text(stringResource(R.string.pin_new_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_pin_new_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            confirmPin = it
                            errorMsg = null
                        }
                    },
                    label = { Text(stringResource(R.string.pin_confirm_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_pin_confirm_input")
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("change_pin_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !submitting,
                onClick = {
                    when {
                        currentPin.length != 6 || newPin.length != 6 || confirmPin.length != 6 -> {
                            errorMsg = invalidMsg
                        }
                        newPin != confirmPin -> {
                            errorMsg = mismatchMsg
                        }
                        else -> {
                            submitting = true
                            onSubmit(currentPin, newPin) { err ->
                                submitting = false
                                errorMsg = err
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("change_pin_confirm_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(enabled = !submitting, onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
