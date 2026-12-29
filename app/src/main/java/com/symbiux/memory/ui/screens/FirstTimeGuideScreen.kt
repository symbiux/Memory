package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.symbiux.memory.data.media.MediaPermissionHelper
import com.symbiux.memory.ui.components.CircularIconButton

// Full 5-step first-time guide matching mockups 31–35:
// 1. Welcome (+ media permission)
// 2. The basics
// 3. Open the vault (interactive pull-down preview)
// 4. Hide a photo (3-step walkthrough)
// 5. Stay safe (PIN, recovery code on paper, backup warning)
@Composable
fun FirstTimeGuideScreen(
    currentStep: Int,
    onStepChange: (Int) -> Unit,
    onComplete: () -> Unit,
    onPermissionResult: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalSteps = 5
    val clampedStep = currentStep.coerceIn(0, totalSteps - 1)
    val isLastStep = clampedStep == totalSteps - 1

    BackHandler(enabled = clampedStep > 0) {
        onStepChange(clampedStep - 1)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onPermissionResult()
        onStepChange(1)
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("first_time_guide_screen")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                // Top row: circular Back (on steps 2–5) + "X of 5" counter right.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (clampedStep > 0) {
                        CircularIconButton(
                            onClick = { onStepChange(clampedStep - 1) },
                            testTag = "guide_back_button"
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.guide_back),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(48.dp))
                    }
                    Text(
                        text = stringResource(R.string.guide_step_counter, clampedStep + 1, totalSteps),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("guide_step_counter")
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(modifier = Modifier.height(18.dp))
                    when (clampedStep) {
                        0 -> GuideWelcomeStep()
                        1 -> GuideBasicsStep()
                        2 -> GuideOpenVaultStep()
                        3 -> GuideHidePhotoStep()
                        else -> GuideStaySafeStep()
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // Full-width pill CTA matching mockups. Intentionally no Skip button.
                Button(
                    onClick = {
                        when {
                            clampedStep == 0 -> permissionLauncher.launch(MediaPermissionHelper.permissionsToRequest())
                            isLastStep -> onComplete()
                            else -> onStepChange(clampedStep + 1)
                        }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .testTag(if (isLastStep) "guide_start_button" else "guide_next_button")
                ) {
                    Text(
                        text = stringResource(if (isLastStep) R.string.guide_start else R.string.guide_next),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun GuideWelcomeStep() {
    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF101820),
            shadowElevation = 6.dp,
            modifier = Modifier.size(88.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_memory_logo),
                contentDescription = stringResource(R.string.cd_memory_logo),
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(26.dp))
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.guide_welcome_title),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.guide_welcome_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                text = "${stringResource(R.string.about_internet_label)}: ${stringResource(R.string.about_internet_value)}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun GuideBasicsStep() {
    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.guide_basics_title),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.guide_basics_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                GuideFeatureRow(Icons.Outlined.CalendarToday, stringResource(R.string.guide_basics_browse))
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
                GuideFeatureRow(Icons.Outlined.TouchApp, stringResource(R.string.guide_basics_select))
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
                GuideFeatureRow(Icons.Outlined.AutoAwesomeMosaic, stringResource(R.string.guide_basics_albums))
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
                GuideFeatureRow(Icons.Outlined.DeleteOutline, stringResource(R.string.guide_basics_trash))
            }
        }
    }
}

// Step 3 of 5 matching 33-Guide-open-the-vault with an interactive pull-down Photos preview.
@Composable
private fun GuideOpenVaultStep() {
    val density = LocalDensity.current
    val maxPullPx = with(density) { 108.dp.toPx() }
    val triggerPx = with(density) { 72.dp.toPx() }
    var rawPull by remember { mutableFloatStateOf(0f) }
    var triedSuccess by remember { mutableStateOf(false) }
    val animatedPull by animateFloatAsState(targetValue = rawPull, label = "guide_vault_pull")
    val progress = (animatedPull / triggerPx).coerceIn(0f, 1f)

    val tileGradients = remember {
        listOf(
            listOf(Color(0xFF5D4674), Color(0xFFD68C70)),
            listOf(Color(0xFF7B4A2E), Color(0xFFD9B28A)),
            listOf(Color(0xFF7CB7E2), Color(0xFF6B9349)),
            listOf(Color(0xFFEDBAA0), Color(0xFFB36E3E)),
            listOf(Color(0xFF285F66), Color(0xFFF6C244)),
            listOf(Color(0xFF285E63), Color(0xFFE07D42)),
            listOf(Color(0xFF56B7CF), Color(0xFFE9D8A6)),
            listOf(Color(0xFF6E3556), Color(0xFFF4BD6B)),
            listOf(Color(0xFF1A1F4A), Color(0xFF3E63A8))
        )
    }

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guide_step_open_vault")
    ) {
        // Interactive mini Photos card showing dark Vault pull-down reveal.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(if (animatedPull > 4f || triedSuccess) VaultBackgroundDark else MaterialTheme.colorScheme.surfaceVariant)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (rawPull >= triggerPx) triedSuccess = true
                            rawPull = 0f
                        },
                        onDragCancel = { rawPull = 0f },
                        onVerticalDrag = { _, delta ->
                            rawPull = (rawPull + delta * 0.8f).coerceIn(0f, maxPullPx)
                            if (rawPull >= triggerPx) triedSuccess = true
                        }
                    )
                }
        ) {
            if (animatedPull > 8f) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp)) {
                        CircularProgressIndicator(
                            progress = { progress },
                            color = VaultDotStroke,
                            trackColor = Color.White.copy(alpha = 0.2f),
                            strokeWidth = 3.5.dp,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier.fillMaxSize()
                        )
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = stringResource(if (progress >= 1f) R.string.vault_pull_release else R.string.vault_pull_keep_holding),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = animatedPull }
                    .clip(RoundedCornerShape(30.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.nav_photos),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                        tileGradients.chunked(3).forEach { rowColors ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) {
                                rowColors.forEach { grad ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Brush.linearGradient(grad))
                                    )
                                }
                            }
                        }
                    }

                    // Pull-down arrow + touch circle illustration matching 33-Guide-open-the-vault.
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val startY = size.height * 0.08f
                        val endY = size.height * 0.44f
                        drawLine(Color(0xFF101820), Offset(cx, startY), Offset(cx, endY), strokeWidth = 22f, cap = StrokeCap.Round)
                        drawLine(Color.White, Offset(cx, startY), Offset(cx, endY), strokeWidth = 10f, cap = StrokeCap.Round)
                        drawLine(Color(0xFF101820), Offset(cx - 26f, endY - 24f), Offset(cx, endY), strokeWidth = 20f, cap = StrokeCap.Round)
                        drawLine(Color(0xFF101820), Offset(cx + 26f, endY - 24f), Offset(cx, endY), strokeWidth = 20f, cap = StrokeCap.Round)
                        drawLine(Color.White, Offset(cx - 26f, endY - 24f), Offset(cx, endY), strokeWidth = 8f, cap = StrokeCap.Round)
                        drawLine(Color.White, Offset(cx + 26f, endY - 24f), Offset(cx, endY), strokeWidth = 8f, cap = StrokeCap.Round)
                        drawCircle(Color(0xFF101820), radius = 38f, center = Offset(cx, endY + 46f))
                        drawCircle(Color.White, radius = 32f, center = Offset(cx, endY + 46f))
                    }
                }
            }
        }

        if (triedSuccess) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.guide_vault_try_done),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.guide_vault_open_title),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.guide_vault_open_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// Step 4 of 5 matching 34-Guide-hide-a-photo.
@Composable
private fun GuideHidePhotoStep() {
    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guide_step_hide_photo")
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                GuideNumberedRow(
                    number = "1",
                    title = stringResource(R.string.guide_vault_hide_s1_title),
                    subtitle = stringResource(R.string.guide_vault_hide_s1_body)
                )
                GuideNumberedRow(
                    number = "2",
                    title = stringResource(R.string.guide_vault_hide_s2_title),
                    subtitle = stringResource(R.string.guide_vault_hide_s2_body)
                )
                GuideNumberedRow(
                    number = "3",
                    title = stringResource(R.string.guide_vault_hide_s3_title),
                    subtitle = stringResource(R.string.guide_vault_hide_s3_body)
                )
            }
        }

        Text(
            text = stringResource(R.string.guide_vault_hide_title),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.guide_vault_hide_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// Step 5 of 5 matching 35-Guide-stay-safe.
@Composable
private fun GuideStaySafeStep() {
    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guide_step_stay_safe")
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                GuideIconDetailRow(
                    icon = Icons.Outlined.Dialpad,
                    title = stringResource(R.string.guide_vault_safe_s1_title),
                    subtitle = stringResource(R.string.guide_vault_safe_s1_body)
                )
                GuideIconDetailRow(
                    icon = Icons.Outlined.Description,
                    title = stringResource(R.string.guide_vault_safe_s2_title),
                    subtitle = stringResource(R.string.guide_vault_safe_s2_body)
                )
                GuideIconDetailRow(
                    icon = Icons.Outlined.WarningAmber,
                    title = stringResource(R.string.guide_vault_safe_s3_title),
                    subtitle = stringResource(R.string.guide_vault_safe_s3_body)
                )
            }
        }

        Text(
            text = stringResource(R.string.guide_vault_safe_title),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.guide_vault_safe_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GuideNumberedRow(
    number: String,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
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

@Composable
private fun GuideIconDetailRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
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

@Composable
private fun GuideFeatureRow(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
