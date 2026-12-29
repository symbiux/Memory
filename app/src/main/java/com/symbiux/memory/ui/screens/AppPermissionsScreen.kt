package com.symbiux.memory.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.symbiux.memory.data.media.MediaAccessState
import com.symbiux.memory.data.media.MediaPermissionHelper
import com.symbiux.memory.ui.components.CircularBackHeader

// Transparent offline permissions screen (Settings -> Privacy -> App permissions).
// Clicking any permission row directly launches Android's runtime permission dialog,
// falling back to App Settings when the system suppresses repeated prompts.
@Composable
fun AppPermissionsScreen(
    onPermissionsChanged: () -> Unit = {},
    onShowMessage: (text: String, actionLabel: String?, onAction: (() -> Unit)?) -> Unit = { _, _, _ -> },
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTick by remember { mutableIntStateOf(0) }

    fun openSystemSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        runCatching { context.startActivity(intent) }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
                onPermissionsChanged()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val alreadyAllowedMsg = stringResource(R.string.perms_already_allowed_msg)
    val openSettingsLabel = stringResource(R.string.perm_open_settings)
    val deniedSettingsMsg = stringResource(R.string.perms_denied_settings_msg)
    val partialSettingsMsg = stringResource(R.string.perm_partial_banner)

    val mediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshTick++
        onPermissionsChanged()
        val nowState = MediaPermissionHelper.currentAccessState(context)
        if (nowState != MediaAccessState.FULL) {
            onShowMessage(
                if (nowState == MediaAccessState.PARTIAL) partialSettingsMsg else deniedSettingsMsg,
                openSettingsLabel,
                ::openSystemSettings
            )
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshTick++
        onPermissionsChanged()
        if (!granted) {
            onShowMessage(deniedSettingsMsg, openSettingsLabel, ::openSystemSettings)
        }
    }

    val nearbyPermissions = remember {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.NEARBY_WIFI_DEVICES
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT
            )
            else -> arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    val nearbyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        refreshTick++
        onPermissionsChanged()
        if (!grants.values.all { it }) {
            onShowMessage(deniedSettingsMsg, openSettingsLabel, ::openSystemSettings)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshTick++
        onPermissionsChanged()
        if (!granted) {
            onShowMessage(deniedSettingsMsg, openSettingsLabel, ::openSystemSettings)
        }
    }

    // Touch refreshTick so every return from dialog / Settings recalculates live statuses.
    val mediaState = remember(refreshTick) { MediaPermissionHelper.currentAccessState(context) }
    val mediaStatus = when (mediaState) {
        MediaAccessState.FULL -> stringResource(R.string.perms_status_allowed)
        MediaAccessState.PARTIAL -> stringResource(R.string.perms_status_partial)
        MediaAccessState.DENIED -> stringResource(R.string.perms_status_off)
    }

    val mediaLocationGranted = remember(refreshTick) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_MEDIA_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    val cameraGranted = remember(refreshTick) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    val nearbyGranted = remember(refreshTick) {
        nearbyPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun requestSingleWithFallback(
        permission: String,
        isGranted: Boolean,
        launch: () -> Unit
    ) {
        if (isGranted) {
            onShowMessage(alreadyAllowedMsg, null, null)
            return
        }
        val act = activity
        val canPrompt = act == null ||
            ActivityCompat.shouldShowRequestPermissionRationale(act, permission) ||
            ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
        if (canPrompt) {
            launch()
        } else {
            openSystemSettings()
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("screen_app_permissions")
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.settings_permissions_title),
                onBack = onBack,
                backTestTag = "permissions_back_button"
            )
        }

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp)
                .testTag("permissions_list"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Guaranteed offline hero card
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF0E6E46),
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.perms_internet_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = stringResource(R.string.perms_internet_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.perms_tap_to_allow_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        PermissionAuditRow(
                            icon = Icons.Outlined.PhotoLibrary,
                            title = stringResource(R.string.perms_photos_title),
                            reason = stringResource(R.string.perms_photos_reason),
                            status = mediaStatus,
                            isPositive = mediaState == MediaAccessState.FULL,
                            isPartial = mediaState == MediaAccessState.PARTIAL,
                            testTag = "permission_row_photos",
                            onClick = {
                                if (mediaState == MediaAccessState.FULL) {
                                    onShowMessage(alreadyAllowedMsg, null, null)
                                } else {
                                    mediaLauncher.launch(MediaPermissionHelper.permissionsToRequest())
                                }
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        PermissionAuditRow(
                            icon = Icons.Outlined.LocationOn,
                            title = stringResource(R.string.perms_location_title),
                            reason = stringResource(R.string.perms_location_reason),
                            status = stringResource(if (mediaLocationGranted) R.string.perms_status_allowed else R.string.perms_status_off),
                            isPositive = mediaLocationGranted,
                            testTag = "permission_row_location",
                            onClick = {
                                requestSingleWithFallback(
                                    Manifest.permission.ACCESS_MEDIA_LOCATION,
                                    mediaLocationGranted
                                ) {
                                    locationLauncher.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
                                }
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        PermissionAuditRow(
                            icon = Icons.Outlined.Bluetooth,
                            title = stringResource(R.string.perms_nearby_title),
                            reason = stringResource(R.string.perms_nearby_reason),
                            status = stringResource(if (nearbyGranted) R.string.perms_status_allowed else R.string.perms_status_off),
                            isPositive = nearbyGranted,
                            testTag = "permission_row_nearby",
                            onClick = {
                                if (nearbyGranted) {
                                    onShowMessage(alreadyAllowedMsg, null, null)
                                } else {
                                    nearbyLauncher.launch(nearbyPermissions)
                                }
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        PermissionAuditRow(
                            icon = Icons.Outlined.CameraAlt,
                            title = stringResource(R.string.perms_camera_title),
                            reason = stringResource(R.string.perms_camera_reason),
                            status = stringResource(if (cameraGranted) R.string.perms_status_allowed else R.string.perms_status_off),
                            isPositive = cameraGranted,
                            testTag = "permission_row_camera",
                            onClick = {
                                requestSingleWithFallback(
                                    Manifest.permission.CAMERA,
                                    cameraGranted
                                ) {
                                    cameraLauncher.launch(Manifest.permission.CAMERA)
                                }
                            }
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = ::openSystemSettings,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("permissions_open_system_button")
                ) {
                    Text(
                        text = stringResource(R.string.perm_open_settings),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun PermissionAuditRow(
    icon: ImageVector,
    title: String,
    reason: String,
    status: String,
    isPositive: Boolean,
    isPartial: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        val pillBg = when {
            isPositive -> Color(0xFF0E6E46).copy(alpha = 0.14f)
            isPartial -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceVariant
        }
        val pillText = when {
            isPositive -> Color(0xFF0E6E46)
            isPartial -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = pillBg
        ) {
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = pillText,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}
