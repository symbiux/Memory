package com.symbiux.memory.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Light mode colours specified for Memory.
val LightBackground = Color(0xFFF3F5F8)
val LightCard = Color(0xFFFFFFFF)
val LightText = Color(0xFF101820)
val LightSecondaryText = Color(0xFF566270)
val LightSurfaceVariant = Color(0xFFE7ECF2)
val LightOutline = Color(0xFFC9D2DC)

// Dark mode colours specified for Memory.
val DarkBackground = Color(0xFF0B1016)
val DarkCard = Color(0xFF1A2430)
val DarkText = Color(0xFFFFFFFF)
val DarkSecondaryText = Color(0xFFAEBAC7)
val DarkSurfaceVariant = Color(0xFF233040)
val DarkOutline = Color(0xFF344456)

// Floating dark pill bar colour matching the attached Light & Dark mockups.
val FloatingPillLight = Color(0xFF101820)
val FloatingPillDark = Color(0xFF1A2430)

// Allowed accent colour choices (matching 09-Customize mockup, no pink).
enum class AccentOption(
    val storageKey: String,
    val label: String,
    val color: Color,
    val softContainerLight: Color,
    val softContainerDark: Color
) {
    COBALT("cobalt", "Cobalt", Color(0xFF1F4BFF), Color(0xFFDCE4FF), Color(0xFF15296B)),
    GREEN("green", "Green", Color(0xFF0B7A4B), Color(0xFFD5F0E3), Color(0xFF0E3D29)),
    ORANGE("orange", "Orange", Color(0xFFB84A00), Color(0xFFFBE1D1), Color(0xFF4D2308)),
    VIOLET("violet", "Violet", Color(0xFF6A3DE8), Color(0xFFE5DCFF), Color(0xFF2D1C66));

    companion object {
        fun fromKey(key: String?): AccentOption =
            entries.firstOrNull { it.storageKey == key } ?: COBALT
    }
}

// Theme mode choices persisted in Memory's encrypted database.
enum class ThemeMode(val storageKey: String) {
    LIGHT("light"),
    DARK("dark"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

// Corner style choices for gallery photo tiles in Customize.
enum class TileCornerStyle(val storageKey: String, val label: String, val radius: Dp) {
    SQUARE("square", "Square", 2.dp),
    SOFT("soft", "Soft", 12.dp),
    ROUND("round", "Round", 20.dp);

    companion object {
        fun fromKey(key: String?): TileCornerStyle =
            entries.firstOrNull { it.storageKey == key } ?: ROUND
    }
}

// All visual customization options stored in the encrypted database.
data class CustomizeSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentOption: AccentOption = AccentOption.COBALT,
    val photosPerRow: Int = 3,
    val cornerStyle: TileCornerStyle = TileCornerStyle.ROUND,
    val showPlaceNames: Boolean = true,
    val showVideoLength: Boolean = true
)
