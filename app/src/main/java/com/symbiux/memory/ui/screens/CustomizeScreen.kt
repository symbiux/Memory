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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.symbiux.memory.data.settings.AppIconOption
import com.symbiux.memory.ui.components.CircularBackHeader
import com.symbiux.memory.ui.theme.AccentOption
import com.symbiux.memory.ui.theme.CustomizeSettings
import com.symbiux.memory.ui.theme.LocalIsDarkTheme
import com.symbiux.memory.ui.theme.MediaSortOrder
import com.symbiux.memory.ui.theme.ThemeMode
import com.symbiux.memory.ui.theme.TileAspect
import com.symbiux.memory.ui.theme.TileCornerStyle
import com.symbiux.memory.ui.theme.TileSpacing

// Customize screen matching 09-Customize mockup with a live preview card at the top.
@Composable
fun CustomizeScreen(
    settings: CustomizeSettings,
    onSelectAccent: (AccentOption) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectPhotosPerRow: (Int) -> Unit,
    onSelectCornerStyle: (TileCornerStyle) -> Unit,
    onToggleShowPlaceNames: (Boolean) -> Unit,
    onToggleShowVideoLength: (Boolean) -> Unit,
    onToggleAmoledBlack: (Boolean) -> Unit = {},
    onSelectTileSpacing: (TileSpacing) -> Unit = {},
    onSelectTileAspect: (TileAspect) -> Unit = {},
    onSelectSortOrder: (MediaSortOrder) -> Unit = {},
    onToggleShowFilenames: (Boolean) -> Unit = {},
    onToggleShowFavouriteBadge: (Boolean) -> Unit = {},
    onToggleShowItemCounts: (Boolean) -> Unit = {},
    onSelectSlideshowInterval: (Int) -> Unit = {},
    onToggleSlideshowLoop: (Boolean) -> Unit = {},
    onReset: () -> Unit,
    onBack: () -> Unit,
    onShowMessage: (text: String) -> Unit,
    selectedIcon: AppIconOption = AppIconOption.PHOTO_STACK,
    onOpenAppIcon: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val isDark = LocalIsDarkTheme.current
    val resetMsg = stringResource(R.string.customize_reset_msg)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("customize_screen")
    ) {
        Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CircularBackHeader(
                title = stringResource(R.string.customize_title),
                onBack = onBack,
                backTestTag = "customize_back_button",
                trailingContent = {
                    TextButton(
                        onClick = {
                            onReset()
                            onShowMessage(resetMsg)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("customize_reset_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_reset),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            )
        }

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp)
                .testTag("customize_list"),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Live preview card mirroring 09-Customize.
            item {
                CustomizeLivePreviewCard(settings = settings)
            }

            // Colour swatches
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.customize_colour),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AccentOption.entries.forEach { option ->
                            val isSelected = option == settings.accentOption
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (isSelected) 3.dp else 0.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .padding(if (isSelected) 5.dp else 2.dp)
                                    .clip(CircleShape)
                                    .background(option.color)
                                    .clickable(role = Role.RadioButton) { onSelectAccent(option) }
                                    .semantics {
                                        selected = isSelected
                                        contentDescription = option.label
                                    }
                                    .testTag("accent_option_${option.storageKey}")
                            ) {}
                        }
                    }
                }
            }

            // Theme segmented pill + quick dark/light toggle link
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.customize_theme),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(
                                if (isDark) R.string.customize_see_light else R.string.customize_see_dark
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectTheme(if (isDark) ThemeMode.LIGHT else ThemeMode.DARK)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("customize_quick_theme_toggle")
                        )
                    }
                    PillSegmentedSelector(
                        options = listOf(
                            ThemeMode.LIGHT to stringResource(R.string.theme_light),
                            ThemeMode.DARK to stringResource(R.string.theme_dark),
                            ThemeMode.SYSTEM to stringResource(R.string.theme_system)
                        ),
                        selected = settings.themeMode,
                        onSelect = onSelectTheme,
                        tagPrefix = "theme_option_"
                    ) { it.storageKey }
                }
            }

            // Photos per row (2..5)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.customize_photos_per_row),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    PillSegmentedSelector(
                        options = listOf(2 to "2", 3 to "3", 4 to "4", 5 to "5", 7 to "7"),
                        selected = settings.photosPerRow,
                        onSelect = onSelectPhotosPerRow,
                        tagPrefix = "columns_option_"
                    ) { it.toString() }
                }
            }

            // Corners (Square / Soft / Round)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.customize_corners),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    PillSegmentedSelector(
                        options = TileCornerStyle.entries.map { it to it.label },
                        selected = settings.cornerStyle,
                        onSelect = onSelectCornerStyle,
                        tagPrefix = "corners_option_"
                    ) { it.storageKey }
                }
            }

            // Tile spacing (Tight / Normal / Airy)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.customize_tile_spacing),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    PillSegmentedSelector(
                        options = TileSpacing.entries.map { it to it.label },
                        selected = settings.tileSpacing,
                        onSelect = onSelectTileSpacing,
                        tagPrefix = "spacing_option_"
                    ) { it.storageKey }
                }
            }

            // Tile shape (Square / Portrait)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.customize_tile_aspect),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    PillSegmentedSelector(
                        options = TileAspect.entries.map { it to it.label },
                        selected = settings.tileAspect,
                        onSelect = onSelectTileAspect,
                        tagPrefix = "aspect_option_"
                    ) { it.storageKey }
                }
            }

            // Sort order synced across Photos and Albums
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.customize_sort_order),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    PillSegmentedSelector(
                        options = MediaSortOrder.entries.map { it to it.label },
                        selected = settings.sortOrder,
                        onSelect = onSelectSortOrder,
                        tagPrefix = "sort_option_"
                    ) { it.storageKey }
                }
            }

            // Theme & badge switches
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CustomizeSwitchRow(
                        title = stringResource(R.string.customize_amoled_black),
                        checked = settings.amoledBlack,
                        onCheckedChange = onToggleAmoledBlack,
                        testTag = "switch_amoled_black"
                    )
                    CustomizeSwitchRow(
                        title = stringResource(R.string.customize_show_places),
                        checked = settings.showPlaceNames,
                        onCheckedChange = onToggleShowPlaceNames,
                        testTag = "switch_show_place_names"
                    )
                    CustomizeSwitchRow(
                        title = stringResource(R.string.customize_show_video_length),
                        checked = settings.showVideoLength,
                        onCheckedChange = onToggleShowVideoLength,
                        testTag = "switch_show_video_length"
                    )
                    CustomizeSwitchRow(
                        title = stringResource(R.string.customize_show_filenames),
                        checked = settings.showFilenames,
                        onCheckedChange = onToggleShowFilenames,
                        testTag = "switch_show_filenames"
                    )
                    CustomizeSwitchRow(
                        title = stringResource(R.string.customize_show_favourite_badge),
                        checked = settings.showFavouriteBadge,
                        onCheckedChange = onToggleShowFavouriteBadge,
                        testTag = "switch_show_favourite_badge"
                    )
                    CustomizeSwitchRow(
                        title = stringResource(R.string.customize_show_item_counts),
                        checked = settings.showItemCounts,
                        onCheckedChange = onToggleShowItemCounts,
                        testTag = "switch_show_item_counts"
                    )
                }
            }

            // Slideshow preferences
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.customize_slideshow_heading),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    PillSegmentedSelector(
                        options = listOf(3 to "3s", 5 to "5s", 10 to "10s"),
                        selected = settings.slideshowIntervalSec,
                        onSelect = onSelectSlideshowInterval,
                        tagPrefix = "slideshow_interval_"
                    ) { it.toString() }
                    CustomizeSwitchRow(
                        title = stringResource(R.string.customize_slideshow_loop),
                        checked = settings.slideshowLoop,
                        onCheckedChange = onToggleSlideshowLoop,
                        testTag = "switch_slideshow_loop"
                    )
                }
            }

            // App icon picker entry matching 30-App-icon-options.
            item {
                Surface(
                    onClick = onOpenAppIcon,
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customize_app_icon_row")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        AppIconArtwork(option = selectedIcon, size = 48.dp, cornerRadius = 14.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_icon_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = selectedIcon.title,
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
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun CustomizeLivePreviewCard(settings: CustomizeSettings) {
    val cols = settings.photosPerRow.coerceIn(2, 5)
    val radius = settings.cornerStyle.radius
    val totalTiles = cols * 2

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customize_live_preview")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.date_today),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (settings.showPlaceNames) {
                        Text(
                            text = "Pune",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = settings.accentOption.color
                ) {
                    Text(
                        text = stringResource(R.string.filter_all),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            val rows = (0 until totalTiles).chunked(cols)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEachIndexed { rowIdx, rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEachIndexed { colIdx, itemIdx ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(if (rowIdx == 0) 1f else 1.55f)
                                    .clip(RoundedCornerShape(radius))
                            ) {
                                SampleArtworkTile(variant = itemIdx % 5)
                                if (itemIdx == 2 && settings.showVideoLength) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.Black.copy(alpha = 0.72f),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = "2:14",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Simple vector-painted scenic tiles for the Customize live preview (zero real photos).
@Composable
private fun SampleArtworkTile(variant: Int) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        when (variant) {
            0 -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF3E4A72), Color(0xFFD59B8E))))
                val path = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(size.width * 0.38f, size.height * 0.25f)
                    lineTo(size.width * 0.65f, size.height * 0.65f)
                    lineTo(size.width * 0.85f, size.height * 0.4f)
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(path, Color(0xFF282D50))
            }
            1 -> {
                drawRect(Color(0xFF6B3E26))
                drawCircle(Color(0xFFF3EFEA), radius = size.minDimension * 0.34f)
                drawCircle(Color(0xFFB57B4C), radius = size.minDimension * 0.19f)
            }
            2 -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF83C5EB), Color(0xFF82B366))))
                val road = Path().apply {
                    moveTo(size.width * 0.46f, size.height * 0.42f)
                    lineTo(size.width * 0.54f, size.height * 0.42f)
                    lineTo(size.width * 0.82f, size.height)
                    lineTo(size.width * 0.18f, size.height)
                    close()
                }
                drawPath(road, Color(0xFF3B4754))
            }
            3 -> {
                drawRect(Color(0xFFE7B89E))
                drawCircle(Color(0xFF9C6644), radius = size.minDimension * 0.28f, center = Offset(size.width * 0.5f, size.height * 0.65f))
                drawCircle(Color(0xFF222222), radius = size.minDimension * 0.05f, center = Offset(size.width * 0.5f, size.height * 0.72f))
            }
            else -> {
                drawRect(Color(0xFF2F5D5B))
                drawCircle(Color(0xFFF6B93B), radius = size.minDimension * 0.3f)
                drawCircle(Color(0xFF5D4037), radius = size.minDimension * 0.12f)
            }
        }
    }
}

@Composable
private fun <T> PillSegmentedSelector(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    tagPrefix: String,
    keySelector: (T) -> String
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(4.dp)
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable(role = Role.RadioButton) { onSelect(value) }
                        .semantics {
                            this.selected = isSelected
                            contentDescription = label
                        }
                        .testTag("$tagPrefix${keySelector(value)}")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomizeSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(testTag)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}
