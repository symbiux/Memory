package com.symbiux.memory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.symbiux.memory.data.settings.AppIconOption
import com.symbiux.memory.ui.components.CircularBackHeader

// App icon picker matching 30-App-icon-options mockup:
// 2x2 selectable grid + dark "On the home screen" preview dock.
@Composable
fun AppIconScreen(
    selectedIcon: AppIconOption,
    onSelectIcon: (AppIconOption) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("screen_app_icon")
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.app_icon_title),
                onBack = onBack,
                backTestTag = "app_icon_back_button"
            )
        }

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppIconChoiceCard(
                            option = AppIconOption.LETTER_M,
                            isSelected = selectedIcon == AppIconOption.LETTER_M,
                            onClick = { onSelectIcon(AppIconOption.LETTER_M) },
                            modifier = Modifier.weight(1f)
                        )
                        AppIconChoiceCard(
                            option = AppIconOption.PHOTO_STACK,
                            isSelected = selectedIcon == AppIconOption.PHOTO_STACK,
                            onClick = { onSelectIcon(AppIconOption.PHOTO_STACK) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppIconChoiceCard(
                            option = AppIconOption.PRIVATE_LENS,
                            isSelected = selectedIcon == AppIconOption.PRIVATE_LENS,
                            onClick = { onSelectIcon(AppIconOption.PRIVATE_LENS) },
                            modifier = Modifier.weight(1f)
                        )
                        AppIconChoiceCard(
                            option = AppIconOption.RIBBON_M,
                            isSelected = selectedIcon == AppIconOption.RIBBON_M,
                            onClick = { onSelectIcon(AppIconOption.RIBBON_M) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // "On the home screen" dark dock preview matching 30-App-icon-options.
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.app_icon_home_preview),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color(0xFF2B3544),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 22.dp)
                        ) {
                            AppIconOption.entries.forEach { option ->
                                val active = option == selectedIcon
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { onSelectIcon(option) }
                                        .padding(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .then(
                                                if (active) {
                                                    Modifier.border(2.dp, Color.White, RoundedCornerShape(18.dp)).padding(2.dp)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                    ) {
                                        AppIconArtwork(option = option, size = 56.dp, cornerRadius = 15.dp)
                                    }
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (active) Color.White else Color.White.copy(alpha = 0.78f)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.app_icon_preview_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun AppIconChoiceCard(
    option: AppIconOption,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .aspectRatio(0.86f)
            .clip(RoundedCornerShape(26.dp))
            .then(
                if (isSelected) {
                    Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(26.dp))
                } else {
                    Modifier
                }
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { selected = isSelected }
            .testTag("app_icon_option_${option.storageKey}")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            AppIconArtwork(option = option, size = 96.dp, cornerRadius = 26.dp)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = option.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            if (isSelected) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.app_icon_your_choice),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

// Reusable crisp vector-style artwork matching all 4 Memory icons in 30-App-icon-options.
@Composable
fun AppIconArtwork(
    option: AppIconOption,
    size: Dp,
    cornerRadius: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            when (option) {
                AppIconOption.LETTER_M -> {
                    drawRect(color = Color(0xFF1F4BFF))
                    val path = Path().apply {
                        moveTo(w * 0.25f, h * 0.72f)
                        lineTo(w * 0.25f, h * 0.42f)
                        lineTo(w * 0.50f, h * 0.60f)
                        lineTo(w * 0.75f, h * 0.42f)
                        lineTo(w * 0.75f, h * 0.72f)
                    }
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawCircle(color = Color(0xFFFFC233), radius = w * 0.085f, center = Offset(w * 0.50f, h * 0.28f))
                }

                AppIconOption.PHOTO_STACK -> {
                    drawRect(color = Color(0xFF101820))
                    rotate(degrees = -12f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                        drawRoundRect(
                            color = Color(0xFF7B9BFF),
                            topLeft = Offset(w * 0.24f, h * 0.23f),
                            size = Size(w * 0.50f, h * 0.50f),
                            cornerRadius = CornerRadius(w * 0.09f)
                        )
                    }
                    rotate(degrees = 6f, pivot = Offset(w * 0.5f, h * 0.52f)) {
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(w * 0.27f, h * 0.28f),
                            size = Size(w * 0.50f, h * 0.49f),
                            cornerRadius = CornerRadius(w * 0.09f)
                        )
                        // Inner cobalt sky
                        drawRoundRect(
                            color = Color(0xFF1F4BFF),
                            topLeft = Offset(w * 0.33f, h * 0.34f),
                            size = Size(w * 0.38f, h * 0.35f),
                            cornerRadius = CornerRadius(w * 0.045f)
                        )
                        // Sun
                        drawCircle(color = Color(0xFFFFC233), radius = w * 0.055f, center = Offset(w * 0.62f, h * 0.43f))
                        // Mountains
                        val mtn = Path().apply {
                            moveTo(w * 0.33f, h * 0.69f)
                            lineTo(w * 0.46f, h * 0.48f)
                            lineTo(w * 0.57f, h * 0.61f)
                            lineTo(w * 0.63f, h * 0.54f)
                            lineTo(w * 0.71f, h * 0.69f)
                            close()
                        }
                        drawPath(mtn, color = Color.White)
                    }
                }

                AppIconOption.PRIVATE_LENS -> {
                    drawRect(color = Color(0xFFFFC943))
                    drawCircle(
                        color = Color(0xFF101820),
                        radius = w * 0.29f,
                        center = Offset(w * 0.5f, h * 0.5f),
                        style = Stroke(width = w * 0.11f)
                    )
                    drawCircle(color = Color.White, radius = w * 0.235f, center = Offset(w * 0.5f, h * 0.5f))
                    // Keyhole
                    drawCircle(color = Color(0xFF101820), radius = w * 0.068f, center = Offset(w * 0.5f, h * 0.45f))
                    val stem = Path().apply {
                        moveTo(w * 0.46f, h * 0.47f)
                        lineTo(w * 0.54f, h * 0.47f)
                        lineTo(w * 0.56f, h * 0.62f)
                        lineTo(w * 0.44f, h * 0.62f)
                        close()
                    }
                    drawPath(stem, color = Color(0xFF101820))
                }

                AppIconOption.RIBBON_M -> {
                    drawRect(color = Color(0xFFF2F4FA))
                    // Left ribbon stroke
                    drawLine(
                        color = Color(0xFF1F4BFF),
                        start = Offset(w * 0.28f, h * 0.74f),
                        end = Offset(w * 0.28f, h * 0.28f),
                        strokeWidth = w * 0.14f,
                        cap = StrokeCap.Round
                    )
                    // Back diagonal
                    drawLine(
                        color = Color(0xFF1F4BFF),
                        start = Offset(w * 0.28f, h * 0.28f),
                        end = Offset(w * 0.50f, h * 0.56f),
                        strokeWidth = w * 0.13f,
                        cap = StrokeCap.Round
                    )
                    // Right diagonal (soft gradient periwinkle)
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF7B9BFF), Color(0xFF3159FF)),
                            start = Offset(w * 0.50f, h * 0.56f),
                            end = Offset(w * 0.72f, h * 0.28f)
                        ),
                        start = Offset(w * 0.50f, h * 0.56f),
                        end = Offset(w * 0.72f, h * 0.28f),
                        strokeWidth = w * 0.13f,
                        cap = StrokeCap.Round
                    )
                    // Right ribbon stroke
                    drawLine(
                        color = Color(0xFF1F4BFF),
                        start = Offset(w * 0.72f, h * 0.28f),
                        end = Offset(w * 0.72f, h * 0.74f),
                        strokeWidth = w * 0.14f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}
