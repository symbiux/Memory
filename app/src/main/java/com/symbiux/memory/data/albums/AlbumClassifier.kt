package com.symbiux.memory.data.albums

import com.symbiux.memory.data.media.MediaItem
import java.util.Locale

// Built-in automatic albums sorted from phone folders and file sizes.
enum class AutoAlbumType(val id: String) {
    CAMERA("auto_camera"),
    SCREENSHOTS("auto_screenshots"),
    SCREEN_RECORDINGS("auto_screen_recordings"),
    WHATSAPP("auto_whatsapp"),
    DOWNLOADS("auto_downloads"),
    LARGE_VIDEOS("auto_large_videos"),
    PLACES("auto_places")
}

// One automatic album card with its items ready to open.
data class AutoAlbumSummary(
    val type: AutoAlbumType,
    val items: List<MediaItem>,
    val cityCount: Int = 0
)

object AlbumClassifier {
    // Videos at or above 50 MB appear in "Large videos".
    const val LARGE_VIDEO_MIN_BYTES = 50L * 1024L * 1024L

    fun classifyAutoAlbums(
        items: List<MediaItem>,
        placeNames: Map<Long, String>
    ): List<AutoAlbumSummary> {
        val camera = mutableListOf<MediaItem>()
        val screenshots = mutableListOf<MediaItem>()
        val screenRecordings = mutableListOf<MediaItem>()
        val whatsapp = mutableListOf<MediaItem>()
        val downloads = mutableListOf<MediaItem>()
        val largeVideos = mutableListOf<MediaItem>()
        val withPlaces = mutableListOf<MediaItem>()
        val cities = LinkedHashSet<String>()

        items.forEach { item ->
            val path = "${item.relativePath}/${item.folderName}".lowercase(Locale.US)
            val name = item.displayName.lowercase(Locale.US)

            if (path.contains("dcim/camera") || item.folderName.equals("Camera", ignoreCase = true)) {
                camera.add(item)
            }
            if (path.contains("screenshot") || name.startsWith("screenshot")) {
                screenshots.add(item)
            }
            if (path.contains("screenrecord") || path.contains("screen record") || path.contains("screen_record")) {
                screenRecordings.add(item)
            }
            if (path.contains("whatsapp")) {
                whatsapp.add(item)
            }
            if (path.contains("download")) {
                downloads.add(item)
            }
            if (item.isVideo && item.sizeBytes >= LARGE_VIDEO_MIN_BYTES) {
                largeVideos.add(item)
            }
            val place = placeNames[item.id]
            if (!place.isNullOrBlank() && place != "No location") {
                withPlaces.add(item)
                cities.add(place)
            }
        }

        // Keep Cards clean: show Camera, Places, and any non-empty automatic buckets (plus Downloads/Large videos when available).
        val summaries = mutableListOf(
            AutoAlbumSummary(AutoAlbumType.CAMERA, camera),
            AutoAlbumSummary(AutoAlbumType.SCREENSHOTS, screenshots),
            AutoAlbumSummary(AutoAlbumType.SCREEN_RECORDINGS, screenRecordings),
            AutoAlbumSummary(AutoAlbumType.WHATSAPP, whatsapp),
            AutoAlbumSummary(AutoAlbumType.DOWNLOADS, downloads),
            AutoAlbumSummary(AutoAlbumType.LARGE_VIDEOS, largeVideos),
            AutoAlbumSummary(AutoAlbumType.PLACES, withPlaces, cityCount = cities.size)
        )
        return summaries.filter { summary ->
            summary.type == AutoAlbumType.CAMERA ||
                summary.type == AutoAlbumType.PLACES ||
                summary.items.isNotEmpty()
        }
    }
}
