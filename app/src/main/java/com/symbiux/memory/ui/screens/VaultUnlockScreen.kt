package com.symbiux.memory.ui.screens

import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import kotlinx.coroutines.delay

// Always-dark Vault surface palette matching 06-Vault-unlock & 07-Vault mockups.
val VaultBackgroundDark = Color(0xFF0B1016)
val VaultCardDark = Color(0xFF1A222E)
val VaultKeyDark = Color(0xFF1C2430)
val VaultDotStroke = Color(0xFF8AA4FF)

// Blocks screenshots and app-switcher previews in release builds while keeping Vault visible
// inside debug/streaming emulator views (where FLAG_SECURE blacks out the entire screen).
@Composable
fun VaultSecureFlagEffect() {
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        if (!BuildConfig.DEBUG) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (!BuildConfig.DEBUG) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
}

private enum class VaultAuthMode {
    UNLOCK_PIN,
    SETUP_PIN,
    SETUP_CONFIRM,
    SHOW_RECOVERY,
    ENTER_RECOVERY
}

// PIN unlock / first-time setup / recovery screen matching 06-Vault-unlock.
// Uses real Argon2id key derivation via MemoryViewModel. Never logs PINs or recovery codes.
@Composable
fun VaultUnlockScreen(
    isConfigured: Boolean,
    isBusy: Boolean,
    errorMessage: String?,
    lockoutSeconds: Int,
    generatedRecoveryCode: String?,
    onSetupPin: (String) -> Unit,
    onConfirmRecoverySaved: () -> Unit,
    onUnlockPin: (String) -> Unit,
    onUnlockRecovery: (String) -> Unit,
    onClearError: () -> Unit,
    onClose: () -> Unit,
    fingerprintEnabled: Boolean = false,
    onBiometricUnlock: (() -> Unit)? = null
) {
    VaultSecureFlagEffect()
    BackHandler(onBack = onClose)
    val context = LocalContext.current

    var mode by remember(isConfigured, generatedRecoveryCode) {
        mutableStateOf(
            when {
                generatedRecoveryCode != null -> VaultAuthMode.SHOW_RECOVERY
                isConfigured -> VaultAuthMode.UNLOCK_PIN
                else -> VaultAuthMode.SETUP_PIN
            }
        )
    }

    var pin by rememberSaveable { mutableStateOf("") }
    var firstSetupPin by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var recoveryInput by rememberSaveable { mutableStateOf("") }
    var countdown by remember(lockoutSeconds) { mutableIntStateOf(lockoutSeconds) }

    LaunchedEffect(countdown) {
        if (countdown > 0) {
            delay(1000L)
            countdown -= 1
        }
    }

    val mismatchMsg = stringResource(R.string.vault_setup_mismatch)
    val accentColor = MaterialTheme.colorScheme.primary

    fun handleDigit(digit: String) {
        if (isBusy || countdown > 0) return
        if (pin.length >= 6) return
        localError = null
        onClearError()
        val next = pin + digit
        pin = next
        if (next.length == 6) {
            when (mode) {
                VaultAuthMode.UNLOCK_PIN -> {
                    onUnlockPin(next)
                    pin = ""
                }
                VaultAuthMode.SETUP_PIN -> {
                    firstSetupPin = next
                    pin = ""
                    mode = VaultAuthMode.SETUP_CONFIRM
                }
                VaultAuthMode.SETUP_CONFIRM -> {
                    if (next == firstSetupPin) {
                        pin = ""
                        firstSetupPin = ""
                        onSetupPin(next)
                    } else {
                        localError = mismatchMsg
                        pin = ""
                        firstSetupPin = ""
                        mode = VaultAuthMode.SETUP_PIN
                    }
                }
                else -> Unit
            }
        }
    }

    fun handleBackspace() {
        if (isBusy) return
        if (pin.isNotEmpty()) {
            pin = pin.dropLast(1)
            localError = null
        }
    }

    Surface(
        color = VaultBackgroundDark,
        contentColor = Color.White,
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_vault_unlock")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            // Top bar with circular close button matching 06-Vault-unlock.
            Box(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
            ) {
                Surface(
                    onClick = onClose,
                    shape = CircleShape,
                    color = VaultCardDark,
                    modifier = Modifier
                        .size(48.dp)
                        .align(Alignment.CenterStart)
                        .testTag("vault_unlock_close")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            when (mode) {
                VaultAuthMode.SHOW_RECOVERY -> {
                    Spacer(modifier = Modifier.weight(1f))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.widthIn(max = 400.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.vault_recovery_save_title),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.vault_recovery_save_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center
                        )
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = VaultCardDark,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = generatedRecoveryCode.orEmpty(),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.5.sp
                                ),
                                color = VaultDotStroke,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .padding(horizontal = 20.dp, vertical = 22.dp)
                                    .testTag("vault_recovery_code_text")
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val shareChooserTitle = stringResource(R.string.vault_recovery_share_chooser)
                        val shareBody = stringResource(
                            R.string.vault_recovery_share_text,
                            generatedRecoveryCode.orEmpty()
                        )
                        OutlinedButton(
                            enabled = !generatedRecoveryCode.isNullOrBlank(),
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareBody)
                                }
                                val chooser = Intent.createChooser(sendIntent, shareChooserTitle)
                                runCatching { context.startActivity(chooser) }
                            },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .testTag("vault_share_recovery_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.vault_recovery_share_cta),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Button(
                            onClick = onConfirmRecoverySaved,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF0B1016)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("vault_recovery_saved_button")
                        ) {
                            Text(
                                text = stringResource(R.string.vault_recovery_saved_cta),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1.2f))
                }

                VaultAuthMode.ENTER_RECOVERY -> {
                    Spacer(modifier = Modifier.weight(1f))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.widthIn(max = 400.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.vault_recovery_enter_title),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                        OutlinedTextField(
                            value = recoveryInput,
                            onValueChange = {
                                recoveryInput = it.uppercase()
                                onClearError()
                            },
                            placeholder = { Text(stringResource(R.string.vault_recovery_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentColor,
                                unfocusedBorderColor = VaultCardDark,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedContainerColor = VaultCardDark,
                                unfocusedContainerColor = VaultCardDark
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_recovery_input")
                        )
                        if (!errorMessage.isNullOrBlank()) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFFF8A80)
                            )
                        }
                        Button(
                            onClick = { onUnlockRecovery(recoveryInput) },
                            enabled = !isBusy && recoveryInput.length >= 16,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("vault_recovery_submit_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            } else {
                                Text(stringResource(R.string.vault_biometric_title), fontWeight = FontWeight.Bold)
                            }
                        }
                        TextButton(
                            onClick = {
                                onClearError()
                                mode = VaultAuthMode.UNLOCK_PIN
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.vault_unlock_title),
                                color = Color.White.copy(alpha = 0.8f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1.2f))
                }

                else -> {
                    Spacer(modifier = Modifier.weight(0.9f))

                    val title = when (mode) {
                        VaultAuthMode.SETUP_PIN -> stringResource(R.string.vault_setup_title)
                        VaultAuthMode.SETUP_CONFIRM -> stringResource(R.string.vault_setup_confirm_title)
                        else -> stringResource(R.string.vault_unlock_title)
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("vault_unlock_heading")
                    )

                    if (mode == VaultAuthMode.SETUP_PIN) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.vault_setup_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.68f),
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // 6 PIN dots matching 06-Vault-unlock.
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(6) { idx ->
                            val filled = idx < pin.length
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (filled) Color.White else Color.Transparent)
                                    .border(
                                        width = 2.dp,
                                        color = if (filled) Color.White else VaultDotStroke,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val statusText = when {
                        countdown > 0 -> stringResource(R.string.vault_unlock_locked_out, countdown)
                        !localError.isNullOrBlank() -> localError
                        !errorMessage.isNullOrBlank() -> errorMessage
                        else -> null
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.height(28.dp)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = VaultDotStroke,
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp
                            )
                        } else if (statusText != null) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFFF8A80),
                                modifier = Modifier.testTag("vault_unlock_error")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // 3x4 rounded pill keypad matching 06-Vault-unlock.
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .fillMaxWidth()
                    ) {
                        val rows = listOf(
                            listOf("1", "2", "3"),
                            listOf("4", "5", "6"),
                            listOf("7", "8", "9")
                        )
                        rows.forEach { rowDigits ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowDigits.forEach { d ->
                                    KeypadPillButton(
                                        label = d,
                                        onClick = { handleDigit(d) },
                                        testTag = "vault_key_$d",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (mode == VaultAuthMode.UNLOCK_PIN) {
                                Surface(
                                    onClick = {
                                        onClearError()
                                        mode = VaultAuthMode.ENTER_RECOVERY
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = accentColor,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(64.dp)
                                        .testTag("vault_key_recovery")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Key,
                                            contentDescription = stringResource(R.string.vault_use_recovery),
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            KeypadPillButton(
                                label = "0",
                                onClick = { handleDigit("0") },
                                testTag = "vault_key_0",
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = ::handleBackspace)
                                    .testTag("vault_key_backspace")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                    contentDescription = stringResource(R.string.cd_vault_backspace),
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    if (mode == VaultAuthMode.UNLOCK_PIN) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (fingerprintEnabled && onBiometricUnlock != null) {
                                TextButton(
                                    onClick = onBiometricUnlock,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("vault_biometric_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Fingerprint,
                                        contentDescription = null,
                                        tint = VaultDotStroke,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.vault_use_fingerprint),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = VaultDotStroke
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    onClearError()
                                    mode = VaultAuthMode.ENTER_RECOVERY
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("vault_use_recovery_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.vault_use_recovery),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(48.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun KeypadPillButton(
    label: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = VaultKeyDark,
        modifier = modifier
            .height(64.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
    }
}
