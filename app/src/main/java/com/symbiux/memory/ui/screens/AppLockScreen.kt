package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.delay

enum class AppLockScreenMode {
    UNLOCK,
    SETUP
}

// Independent App Lock gate protecting the entire Memory app.
// Never shares state, PIN, or Keystore keys with Photo Vault Lock.
@Composable
fun AppLockScreen(
    mode: AppLockScreenMode = AppLockScreenMode.UNLOCK,
    isBusy: Boolean = false,
    errorMessage: String? = null,
    lockoutSeconds: Int = 0,
    fingerprintEnabled: Boolean = false,
    onUnlockPin: (String) -> Unit = {},
    onSetupPin: (String) -> Unit = {},
    onBiometricUnlock: (() -> Unit)? = null,
    onClearError: () -> Unit = {},
    onClose: (() -> Unit)? = null
) {
    VaultSecureFlagEffect()
    if (onClose != null) {
        BackHandler(onBack = onClose)
    } else {
        // Consume Back on the lock gate so a locked app cannot be bypassed via Back.
        BackHandler(enabled = true) {}
    }

    var pin by rememberSaveable { mutableStateOf("") }
    var firstSetupPin by rememberSaveable { mutableStateOf("") }
    var confirmingSetup by rememberSaveable(mode) { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var countdown by remember(lockoutSeconds) { mutableIntStateOf(lockoutSeconds) }

    LaunchedEffect(countdown) {
        if (countdown > 0) {
            delay(1000L)
            countdown -= 1
        }
    }

    val mismatchMsg = stringResource(R.string.pin_mismatch_msg)
    val accent = MaterialTheme.colorScheme.primary

    fun onDigit(d: String) {
        if (isBusy || countdown > 0 || pin.length >= 6) return
        localError = null
        onClearError()
        val next = pin + d
        pin = next
        if (next.length == 6) {
            if (mode == AppLockScreenMode.UNLOCK) {
                onUnlockPin(next)
                pin = ""
            } else if (!confirmingSetup) {
                firstSetupPin = next
                pin = ""
                confirmingSetup = true
            } else {
                if (next == firstSetupPin) {
                    pin = ""
                    firstSetupPin = ""
                    confirmingSetup = false
                    onSetupPin(next)
                } else {
                    localError = mismatchMsg
                    pin = ""
                    firstSetupPin = ""
                    confirmingSetup = false
                }
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_app_lock")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Box(modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth()) {
                if (onClose != null) {
                    Surface(
                        onClick = onClose,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .align(Alignment.CenterStart)
                            .testTag("app_lock_close")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_navigate_back)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.9f))

            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(60.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val heading = when {
                mode == AppLockScreenMode.UNLOCK -> stringResource(R.string.app_lock_unlock_title)
                confirmingSetup -> stringResource(R.string.app_lock_confirm_title)
                else -> stringResource(R.string.app_lock_setup_title)
            }
            Text(
                text = heading,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("app_lock_heading")
            )

            Spacer(modifier = Modifier.height(22.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(6) { idx ->
                    val filled = idx < pin.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) accent else Color.Transparent)
                            .border(2.dp, if (filled) accent else MaterialTheme.colorScheme.outline, CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val status = when {
                countdown > 0 -> stringResource(R.string.app_lock_locked_out, countdown)
                !localError.isNullOrBlank() -> localError
                !errorMessage.isNullOrBlank() -> errorMessage
                else -> null
            }
            Box(contentAlignment = Alignment.Center, modifier = Modifier.height(28.dp)) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                } else if (status != null) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("app_lock_error")
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth()
            ) {
                listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                ).forEach { rowDigits ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                        rowDigits.forEach { d ->
                            AppLockKeyButton(
                                label = d,
                                onClick = { onDigit(d) },
                                testTag = "app_lock_key_$d",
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
                    if (mode == AppLockScreenMode.UNLOCK && fingerprintEnabled && onBiometricUnlock != null) {
                        Surface(
                            onClick = onBiometricUnlock,
                            shape = RoundedCornerShape(50),
                            color = accent,
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                                .testTag("app_lock_fingerprint_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Fingerprint,
                                    contentDescription = stringResource(R.string.app_lock_use_fingerprint),
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    AppLockKeyButton(
                        label = "0",
                        onClick = { onDigit("0") },
                        testTag = "app_lock_key_0",
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                if (!isBusy && pin.isNotEmpty()) {
                                    pin = pin.dropLast(1)
                                    localError = null
                                }
                            }
                            .testTag("app_lock_key_backspace")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Backspace,
                            contentDescription = stringResource(R.string.cd_vault_backspace),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            if (mode == AppLockScreenMode.UNLOCK && fingerprintEnabled && onBiometricUnlock != null) {
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(
                    onClick = onBiometricUnlock,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.app_lock_use_fingerprint))
                }
            } else {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun AppLockKeyButton(
    label: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .height(64.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}
