package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.symbiux.memory.data.share.ShareAppHelper
import com.symbiux.memory.ui.components.CircularBackHeader
import com.symbiux.memory.ui.theme.FloatingPillDark
import com.symbiux.memory.ui.theme.FloatingPillLight
import com.symbiux.memory.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.launch

// Share app screen matching mockup 26-Share-the-app.
// Copies and sends ONLY the Memory APK file — never photos, Vault, database, or keys.
@Composable
fun ShareAppScreen(
    onOpenNearbyUpdate: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = LocalIsDarkTheme.current
    var busy by remember { mutableStateOf(false) }

    val preparingMsg = stringResource(R.string.share_app_preparing)
    val failedMsg = stringResource(R.string.share_app_failed)
    val whatsappMissingMsg = stringResource(R.string.share_app_whatsapp_missing)
    val chooserTitle = stringResource(R.string.share_app_title)

    fun shareApk(targetPackage: String? = null, missingFallbackMsg: String? = null) {
        if (busy) return
        busy = true
        onShowMessage(preparingMsg)
        scope.launch {
            val uri = ShareAppHelper.prepareAppApkUri(context)
            busy = false
            if (uri == null) {
                onShowMessage(failedMsg)
                return@launch
            }
            val ok = ShareAppHelper.launchShareApk(context, uri, targetPackage, chooserTitle)
            if (!ok && targetPackage != null) {
                if (missingFallbackMsg != null) onShowMessage(missingFallbackMsg)
                ShareAppHelper.launchShareApk(context, uri, null, chooserTitle)
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("screen_share_app")
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.share_app_title),
                onBack = onBack,
                backTestTag = "share_app_back_button"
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
            // App identity header card
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF0E131B))
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_memory_logo),
                            contentDescription = stringResource(R.string.cd_memory_logo),
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.share_app_version_meta, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 4-option share card matching mockup 26-Share-the-app
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    ShareAppOptionRow(
                        icon = Icons.Rounded.WifiTethering,
                        title = stringResource(R.string.share_app_quick_share),
                        subtitle = stringResource(R.string.share_app_quick_share_sub),
                        testTag = "share_app_quick_share_row",
                        onClick = { shareApk(targetPackage = null) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                    ShareAppOptionRow(
                        icon = Icons.Outlined.PhoneAndroid,
                        title = stringResource(R.string.share_app_has_memory),
                        subtitle = stringResource(R.string.share_app_has_memory_sub),
                        testTag = "share_app_memory_phone_row",
                        onClick = { shareApk(targetPackage = null); onOpenNearbyUpdate() }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                    ShareAppOptionRow(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = stringResource(R.string.share_app_whatsapp),
                        subtitle = stringResource(R.string.share_app_whatsapp_sub),
                        testTag = "share_app_whatsapp_row",
                        onClick = { shareApk(targetPackage = "com.whatsapp", missingFallbackMsg = whatsappMissingMsg) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                    ShareAppOptionRow(
                        icon = Icons.Outlined.Share,
                        title = stringResource(R.string.share_app_other),
                        subtitle = stringResource(R.string.share_app_other_sub),
                        testTag = "share_app_other_row",
                        onClick = { shareApk(targetPackage = null) }
                    )
                }
            }

            // "On the other phone" 1-2-3 steps card
            Text(
                text = stringResource(R.string.share_app_steps_heading),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    NumberedStepRow(1, stringResource(R.string.share_app_step_1), isDark)
                    NumberedStepRow(2, stringResource(R.string.share_app_step_2), isDark)
                    NumberedStepRow(3, stringResource(R.string.share_app_step_3), isDark)
                }
            }

            Text(
                text = stringResource(R.string.share_app_footer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 18.dp)
            )
        }
    }
}

@Composable
private fun ShareAppOptionRow(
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
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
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

@Composable
private fun NumberedStepRow(number: Int, text: String, isDark: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (isDark) Color.White else FloatingPillLight)
        ) {
            Text(
                text = "$number",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = if (isDark) FloatingPillDark else Color.White
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
