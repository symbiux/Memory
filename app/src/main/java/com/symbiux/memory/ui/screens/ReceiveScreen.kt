package com.symbiux.memory.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.symbiux.memory.data.share.QrCodeHelper
import com.symbiux.memory.data.share.SharePairingSession
import com.symbiux.memory.data.share.ShareReceiveFolder
import com.symbiux.memory.ui.components.CircularBackHeader
import com.symbiux.memory.ui.components.ShareSaveFolderCard
import com.symbiux.memory.ui.theme.FloatingPillDark
import com.symbiux.memory.ui.theme.FloatingPillLight
import com.symbiux.memory.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay

// Secure pairing receiver screen matching mockup 24-Secure-pairing.
// Generates a fresh 256-bit QR code every time and counts down its 2-minute lifetime.
@Composable
fun ReceiveScreen(
    session: SharePairingSession?,
    hasNearbyPermissions: Boolean,
    onRequestNearbyPermissions: () -> Unit,
    onRefreshSession: () -> Unit,
    onSeeTransfer: () -> Unit,
    onBack: () -> Unit,
    shareSaveFolder: String = ShareReceiveFolder.DEFAULT_KEY,
    onShareSaveFolderChange: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val isDark = LocalIsDarkTheme.current
    var remainingSeconds by remember(session?.token) {
        mutableIntStateOf(session?.remainingSeconds() ?: 0)
    }

    LaunchedEffect(session?.token, session?.expiresAtMillis) {
        while (session != null) {
            val left = session.remainingSeconds()
            remainingSeconds = left
            if (left <= 0) break
            delay(1000L)
        }
    }

    val qrBitmap: Bitmap? = remember(session?.token) {
        session?.let { QrCodeHelper.generateQrBitmap(it.toQrPayload(), sizePx = 680) }
    }
    val isExpired = session == null || remainingSeconds <= 0

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("screen_receive")
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.receive_title),
                onBack = onBack,
                backTestTag = "receive_back_button"
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // QR card
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp)
                ) {
                    if (qrBitmap != null && !isExpired) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White)
                                .padding(12.dp)
                                .testTag("receive_qr_image")
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.receive_scan_heading),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .aspectRatio(1f)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(20.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.receive_expired),
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = onRefreshSession,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("receive_refresh_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(stringResource(R.string.receive_refresh))
                                }
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.receive_scan_heading),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    val timerText = if (isExpired) {
                        stringResource(R.string.receive_expired)
                    } else {
                        val min = remainingSeconds / 60
                        val sec = remainingSeconds % 60
                        stringResource(R.string.receive_expires_in, "$min:${"%02d".format(sec)}")
                    }
                    Text(
                        text = timerText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (remainingSeconds in 1..20) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (!hasNearbyPermissions) {
                Button(
                    onClick = onRequestNearbyPermissions,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("receive_grant_nearby_button")
                ) {
                    Text(stringResource(R.string.share_grant_permissions))
                }
            }

            // Three-row offline security assurance card matching 24-Secure-pairing.
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 22.dp)
                ) {
                    SecurityCheckRow(
                        title = stringResource(R.string.receive_sec_1_title),
                        subtitle = stringResource(R.string.receive_sec_1_sub)
                    )
                    SecurityCheckRow(
                        title = stringResource(R.string.receive_sec_2_title),
                        subtitle = stringResource(R.string.receive_sec_2_sub)
                    )
                    SecurityCheckRow(
                        title = stringResource(R.string.receive_sec_3_title),
                        subtitle = stringResource(R.string.receive_sec_3_sub)
                    )
                }
            }

            ShareSaveFolderCard(
                selectedFolderKey = shareSaveFolder,
                onSelectFolder = onShareSaveFolderChange,
                testTag = "receive_save_folder_card"
            )
        }

        // Bottom dark pill button matching mockup 24-Secure-pairing.
        Box(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Button(
                onClick = onSeeTransfer,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDark) Color.White else FloatingPillLight,
                    contentColor = if (isDark) FloatingPillDark else Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("receive_see_transfer_button")
            ) {
                Text(
                    text = stringResource(R.string.receive_see_transfer),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun SecurityCheckRow(title: String, subtitle: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
