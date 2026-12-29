package com.symbiux.memory.data.media

import android.net.Uri
import androidx.compose.runtime.Immutable
import java.util.Locale

// One photo or video item loaded from Android MediaStore.
// Kept small and immutable so a 10,000-item gallery scrolls smoothly with low memory.
@Immutable
data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val dateMillis: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMillis: Long,
    val folderName: String,
    val relativePath: String = "",
    val volumeName: String = ""
)

// Filter chips shown at the top of the Photos screen.
enum class MediaFilter {
    ALL,
    PHOTOS,
    VIDEOS,
    FAVOURITES
}

// Grouping toggle inside hold-to-select mode.
enum class SelectionGroupMode {
    DATE,
    LOCATION
}

// Type filter inside hold-to-select mode (All | Photos | Videos).
enum class SelectionTypeFilter {
    ALL,
    PHOTOS,
    VIDEOS
}

// Formats video duration like "0:42" or "1:05:18".
fun formatDuration(durationMillis: Long): String {
    if (durationMillis <= 0L) return "0:00"
    val totalSeconds = durationMillis / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

// Formats file sizes cleanly (B, KB, MB, GB).
fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

// Formats a friendly selection summary like "1 photo, 4.2 MB" or "3 items, 18.0 MB".
fun formatSelectionSummary(items: List<MediaItem>): String {
    val totalSize = formatFileSize(items.sumOf { it.sizeBytes })
    val videos = items.count { it.isVideo }
    val photos = items.size - videos
    val label = when {
        items.size == 1 && videos == 1 -> "1 video"
        items.size == 1 -> "1 photo"
        videos == 0 -> "$photos photos"
        photos == 0 -> "$videos videos"
        else -> "${items.size} items"
    }
    return "$label, $totalSize"
}
