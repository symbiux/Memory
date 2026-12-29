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

// Global gallery grid zoom density shared across Photos, folders, and albums.
enum class GridDensity(val columns: Int, val isMonthView: Boolean = false) {
    COL_2(columns = 2),
    COL_3(columns = 3),
    COL_4(columns = 4),
    COL_5(columns = 5),
    COL_7(columns = 7),
    MONTH(columns = 3, isMonthView = true);

    // Pinching fingers closer together shows more/smaller items (2 -> 3 -> 4 -> 5 -> 7 -> Month).
    fun stepDenser(): GridDensity = when (this) {
        COL_2 -> COL_3
        COL_3 -> COL_4
        COL_4 -> COL_5
        COL_5 -> COL_7
        COL_7 -> MONTH
        MONTH -> MONTH
    }

    // Pinching fingers farther apart shows fewer/larger items (Month -> 7 -> 5 -> 4 -> 3 -> 2).
    fun stepLarger(): GridDensity = when (this) {
        MONTH -> COL_7
        COL_7 -> COL_5
        COL_5 -> COL_4
        COL_4 -> COL_3
        COL_3 -> COL_2
        COL_2 -> COL_2
    }

    companion object {
        val SUPPORTED_COLUMNS = listOf(2, 3, 4, 5, 7)

        fun normalizeColumns(raw: Int): Int = when {
            raw <= 2 -> 2
            raw == 3 -> 3
            raw == 4 -> 4
            raw in 5..6 -> 5
            else -> 7
        }

        fun from(columns: Int, isMonthView: Boolean): GridDensity {
            if (isMonthView) return MONTH
            return when (normalizeColumns(columns)) {
                2 -> COL_2
                3 -> COL_3
                4 -> COL_4
                5 -> COL_5
                else -> COL_7
            }
        }
    }
}

// All visual customization options stored in the encrypted database.
val AmoledBackground = Color(0xFF000000)
val AmoledCard = Color(0xFF0D1117)
val AmoledSurfaceVariant = Color(0xFF161B22)
val AmoledOutline = Color(0xFF28303D)
val AmoledFloatingPill = Color(0xFF1C2330)

// Grid gap spacing choices.
enum class TileSpacing(val storageKey: String, val label: String, val gap: Dp) {
    TIGHT("tight", "Tight", 2.dp),
    NORMAL("normal", "Normal", 4.dp),
    AIRY("airy", "Airy", 8.dp);

    companion object {
        fun fromKey(key: String?): TileSpacing =
            entries.firstOrNull { it.storageKey == key } ?: NORMAL
    }
}

// Grid thumbnail aspect ratio choices.
enum class TileAspect(val storageKey: String, val label: String, val ratio: Float) {
    SQUARE("square", "Square", 1f),
    NATURAL("natural", "Portrait", 0.8f);

    companion object {
        fun fromKey(key: String?): TileAspect =
            entries.firstOrNull { it.storageKey == key } ?: SQUARE
    }
}

// Sort order synced across Photos and Albums.
enum class MediaSortOrder(val storageKey: String, val label: String) {
    NEWEST("newest", "Newest"),
    OLDEST("oldest", "Oldest"),
    NAME_ASC("name_asc", "Name"),
    SIZE_DESC("size_desc", "Largest");

    companion object {
        fun fromKey(key: String?): MediaSortOrder =
            entries.firstOrNull { it.storageKey == key } ?: NEWEST
    }
}

// All visual customization options stored in the encrypted database.
data class CustomizeSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoledBlack: Boolean = false,
    val accentOption: AccentOption = AccentOption.COBALT,
    val photosPerRow: Int = 3,
    val isMonthView: Boolean = false,
    val cornerStyle: TileCornerStyle = TileCornerStyle.ROUND,
    val tileSpacing: TileSpacing = TileSpacing.NORMAL,
    val tileAspect: TileAspect = TileAspect.SQUARE,
    val sortOrder: MediaSortOrder = MediaSortOrder.NEWEST,
    val showPlaceNames: Boolean = true,
    val showVideoLength: Boolean = true,
    val showFilenames: Boolean = false,
    val showFavouriteBadge: Boolean = true,
    val showItemCounts: Boolean = true,
    val slideshowIntervalSec: Int = 3,
    val slideshowLoop: Boolean = true
) {
    val gridDensity: GridDensity
        get() = GridDensity.from(photosPerRow, isMonthView)
}
