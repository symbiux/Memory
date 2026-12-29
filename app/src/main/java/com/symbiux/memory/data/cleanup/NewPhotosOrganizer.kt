package com.symbiux.memory.data.cleanup

import com.symbiux.memory.data.media.MediaItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// Suggested offline event batch shown on the "New photos" screen (22-Organize-new-photos).
data class EventSuggestion(
    val id: String,
    val fingerprint: String,
    val suggestedTitle: String,
    val defaultAlbumName: String,
    val reasonNote: String,
    val chips: List<String>,
    val selectedChip: String,
    val timePlaceSummary: String,
    val sourceSummary: String,
    val items: List<MediaItem>
)

// Groups unorganized photos and videos into offline event suggestions using only local
// timestamps, folder names, and cached offline city names. Never contacts any server or logs names.
object NewPhotosOrganizer {

    private const val MAX_GAP_MILLIS = 4L * 60L * 60L * 1000L // 4 hours
    private const val MAX_SUGGESTIONS = 8
    private const val MAX_SOURCE_ITEMS = 250

    fun buildSuggestions(
        items: List<MediaItem>,
        placeNames: Map<Long, String>,
        alreadyOrganizedIds: Set<Long>,
        dismissedFingerprints: Set<String>
    ): List<EventSuggestion> {
        val candidates = items
            .filter { it.id !in alreadyOrganizedIds }
            .sortedByDescending { it.dateMillis }
            .take(MAX_SOURCE_ITEMS)

        if (candidates.size < 2) return emptyList()

        // Cluster consecutive items within 4 hours (and matching known city when both have one).
        val clusters = mutableListOf<MutableList<MediaItem>>()
        for (item in candidates) {
            val current = clusters.lastOrNull()
            if (current == null) {
                clusters += mutableListOf(item)
                continue
            }
            val prev = current.last()
            val gap = abs(prev.dateMillis - item.dateMillis)
            val prevCity = validCity(placeNames[prev.id])
            val currCity = validCity(placeNames[item.id])
            val sameCityOrUnknown = prevCity == null || currCity == null || prevCity == currCity
            val sameFolderGroup = folderGroup(prev) == folderGroup(item)

            if (gap <= MAX_GAP_MILLIS && sameCityOrUnknown && sameFolderGroup) {
                current += item
            } else {
                clusters += mutableListOf(item)
            }
        }

        val suggestions = mutableListOf<EventSuggestion>()
        for (cluster in clusters) {
            if (cluster.size < 2) continue
            val sortedCluster = cluster.sortedBy { it.dateMillis }
            val startMillis = sortedCluster.first().dateMillis
            val endMillis = sortedCluster.last().dateMillis
            val city = sortedCluster.mapNotNull { validCity(placeNames[it.id]) }
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
            val groupKind = folderGroup(sortedCluster.first())
            val fingerprint = computeFingerprint(sortedCluster, city, groupKind)
            if (fingerprint in dismissedFingerprints) continue

            val suggestion = classifyCluster(
                cluster = sortedCluster,
                startMillis = startMillis,
                endMillis = endMillis,
                city = city,
                groupKind = groupKind,
                fingerprint = fingerprint
            )
            suggestions += suggestion
            if (suggestions.size >= MAX_SUGGESTIONS) break
        }
        return suggestions
    }

    fun buildAlbumName(chip: String, dateMillis: Long, city: String?): String {
        val dateStr = SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(dateMillis))
        return if (!city.isNullOrBlank() && chip.equals("Trip", ignoreCase = true)) {
            "$city, $dateStr"
        } else {
            "$chip, $dateStr"
        }
    }

    private fun classifyCluster(
        cluster: List<MediaItem>,
        startMillis: Long,
        endMillis: Long,
        city: String?,
        groupKind: String,
        fingerprint: String
    ): EventSuggestion {
        val startCal = Calendar.getInstance().apply { timeInMillis = startMillis }
        val startHour = startCal.get(Calendar.HOUR_OF_DAY)
        val spanMinutes = ((endMillis - startMillis) / 60_000L).coerceAtLeast(0L)
        val dateLabel = formatDayLabel(startMillis)
        val timeRange = formatTimeRange(startMillis, endMillis)
        val timePlaceSummary = buildString {
            append(dateLabel)
            if (timeRange.isNotEmpty()) {
                append(", ")
                append(timeRange)
            }
            if (!city.isNullOrBlank()) {
                append(", ")
                append(city)
            }
        }

        val sourcePrefix = when (groupKind) {
            "screenshots" -> "Screenshots"
            "whatsapp" -> "WhatsApp"
            "downloads" -> "Downloads"
            else -> "Your camera"
        }
        val sourceSummary = "$sourcePrefix, ${cluster.size} items"

        val (title, chips, reason) = when {
            groupKind == "screenshots" -> Triple(
                "Saved screenshots",
                listOf("Screenshots", "Notes", "Receipts", "Reference", "Ideas"),
                "Grouped by folder and time on this phone."
            )
            groupKind == "downloads" -> Triple(
                "Saved downloads",
                listOf("Downloads", "Documents", "Recipes", "Reading", "Ideas"),
                "Grouped by folder and time on this phone."
            )
            startHour in 5..9 && cluster.size >= 4 && spanMinutes <= 120L -> Triple(
                "Looks like a morning run",
                listOf("Run", "Walk", "Morning", "Nature", "Fitness"),
                "Grouped by morning time and quick burst."
            )
            startHour in 17..23 && cluster.size >= 8 -> Triple(
                "Looks like a celebration",
                listOf("Wedding", "Engagement", "Reception", "Birthday", "Festival"),
                "Grouped by evening time, place, and photo burst."
            )
            !city.isNullOrBlank() && cluster.size >= 3 -> Triple(
                "Trip to $city",
                listOf("Trip", "Weekend", "Family", "Friends", "Food"),
                "Grouped by time and offline place name."
            )
            (startHour in 12..14 || startHour in 19..22) && cluster.size in 2..7 -> Triple(
                "Looks like dinner",
                listOf("Dinner", "Lunch", "Cafe", "Friends", "Family"),
                "Grouped by mealtime and burst count."
            )
            groupKind == "whatsapp" -> Triple(
                "From WhatsApp",
                listOf("Family", "Friends", "Events", "Chat", "Saved"),
                "Grouped by WhatsApp folder and time."
            )
            else -> Triple(
                "New memories",
                listOf("Family", "Friends", "Day out", "Highlights", "Work"),
                "Grouped by time and folder on this phone."
            )
        }

        val selectedChip = chips.first()
        val albumName = buildAlbumName(selectedChip, startMillis, city)

        return EventSuggestion(
            id = fingerprint,
            fingerprint = fingerprint,
            suggestedTitle = title,
            defaultAlbumName = albumName,
            reasonNote = reason,
            chips = chips,
            selectedChip = selectedChip,
            timePlaceSummary = timePlaceSummary,
            sourceSummary = sourceSummary,
            items = cluster
        )
    }

    private fun validCity(city: String?): String? =
        city?.takeIf { it.isNotBlank() && it != "No location" }

    private fun folderGroup(item: MediaItem): String {
        val combined = "${item.folderName} ${item.relativePath}".lowercase()
        return when {
            "screenshot" in combined -> "screenshots"
            "whatsapp" in combined -> "whatsapp"
            "download" in combined -> "downloads"
            else -> "camera"
        }
    }

    private fun computeFingerprint(cluster: List<MediaItem>, city: String?, groupKind: String): String {
        val dayKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(cluster.first().dateMillis))
        val cityKey = city?.lowercase(Locale.US)?.replace(" ", "_") ?: "local"
        return "${dayKey}_${groupKind}_${cityKey}_${cluster.first().id}_${cluster.last().id}_${cluster.size}"
    }

    private fun formatDayLabel(timeMillis: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
        val dayDiff = now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayDiff == 0 -> "Today"
            sameYear && dayDiff == 1 -> "Yesterday"
            else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(timeMillis))
        }
    }

    private fun formatTimeRange(startMillis: Long, endMillis: Long): String {
        val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        val start = fmt.format(Date(startMillis))
        val end = fmt.format(Date(endMillis))
        return if (start == end) start else "$start to $end"
    }
}
