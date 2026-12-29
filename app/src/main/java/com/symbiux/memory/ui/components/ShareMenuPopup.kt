package com.symbiux.memory.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R

// Floating rounded popover menu matching mockup 23-Share-menu:
// "Another phone" (Nearby, no internet) and "Other apps" (WhatsApp, Gmail, others).
@Composable
fun ShareMenuCard(
    onAnotherPhone: () -> Unit,
    onOtherApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        modifier = modifier
            .widthIn(min = 240.dp, max = 300.dp)
            .testTag("share_menu_popover")
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            ShareMenuOptionRow(
                icon = Icons.Outlined.PhoneAndroid,
                title = stringResource(R.string.share_menu_another_phone),
                subtitle = stringResource(R.string.share_menu_another_phone_sub),
                testTag = "share_menu_another_phone",
                onClick = onAnotherPhone
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp))
            ShareMenuOptionRow(
                icon = Icons.Outlined.Share,
                title = stringResource(R.string.share_menu_other_apps),
                subtitle = stringResource(R.string.share_menu_other_apps_sub),
                testTag = "share_menu_other_apps",
                onClick = onOtherApps
            )
        }
    }
}

@Composable
private fun ShareMenuOptionRow(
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
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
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
    }
}
