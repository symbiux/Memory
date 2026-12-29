package com.symbiux.memory.data.albums

import com.symbiux.memory.data.media.MediaItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// One offline auto-suggested event story built purely from local dates, places, and counts.
data class EventStory(
    val id: String,
    val title: String,
    val subtitle: String,
    val coverItem: MediaItem,
    val items: List<MediaItem>
)

// Builds friendly, offline event story cards from the user's existing MediaStore items.
// No AI, cloud, or network calls — groups purely by date bursts, cities, and video highlights.
object EventStoriesGenerator {

    fun generateStories(
        items: List<MediaItem>,
        placeNames: Map<Long, String>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        maxStories: Int = 8
    ): List<EventStory> {
        if (items.size < 2) return emptyList()
        val stories = mutableListOf<EventStory>()
        val usedIds = mutableSetOf<Long>()
        val monthDayFmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
        val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

        // 1. Place-based trip stories (3+ photos from the same known city)
        val byCity = items
            .mapNotNull { item ->
                val city = placeNames[item.id]
                if (!city.isNullOrBlank() && city != "No location") city to item else null
            }
            .groupBy({ it.first }, { it.second })
            .entries
            .filter { it.value.size >= 3 }
            .sortedByDescending { it.value.maxOfOrNull { m -> m.dateMillis } ?: 0L }

        for ((city, cityItems) in byCity.take(3)) {
            val sorted = cityItems.sortedByDescending { it.dateMillis }
            val newestDate = Instant.ofEpochMilli(sorted.first().dateMillis).atZone(zoneId).toLocalDate()
            stories += EventStory(
                id = "place_${city.lowercase().replace(" ", "_")}",
                title = "Trip to $city",
                subtitle = "${newestDate.format(monthFmt)} · ${sorted.size} moments",
                coverItem = sorted.first(),
                items = sorted
            )
            usedIds.addAll(sorted.map { it.id })
        }

        // 2. Date-burst event stories (same day or consecutive days with 3+ items)
        val byDate = items
            .filter { it.dateMillis > 0L && it.id !in usedIds }
            .groupBy { Instant.ofEpochMilli(it.dateMillis).atZone(zoneId).toLocalDate() }
            .entries
            .sortedByDescending { it.key }

        val burstGroups = mutableListOf<Pair<List<LocalDate>, List<MediaItem>>>()
        var currentDates = mutableListOf<LocalDate>()
        var currentItems = mutableListOf<MediaItem>()

        for ((date, dayItems) in byDate) {
            if (currentDates.isEmpty()) {
                currentDates.add(date)
                currentItems.addAll(dayItems)
            } else {
                val prev = currentDates.last()
                if (prev.minusDays(1) == date) {
                    currentDates.add(date)
                    currentItems.addAll(dayItems)
                } else {
                    if (currentItems.size >= 3) {
                        burstGroups.add(currentDates.toList() to currentItems.sortedByDescending { it.dateMillis })
                    }
                    currentDates = mutableListOf(date)
                    currentItems = dayItems.toMutableList()
                }
            }
        }
        if (currentItems.size >= 3) {
            burstGroups.add(currentDates.toList() to currentItems.sortedByDescending { it.dateMillis })
        }

        for ((dates, groupItems) in burstGroups.take(4)) {
            val newest = dates.first()
            val oldest = dates.last()
            val cityHint = groupItems.firstNotNullOfOrNull { item ->
                placeNames[item.id]?.takeIf { it.isNotBlank() && it != "No location" }
            }
            val title = when {
                cityHint != null -> "$cityHint days"
                dates.size >= 2 && (newest.dayOfWeek.value in 6..7 || oldest.dayOfWeek.value in 6..7) -> "Weekend moments"
                newest.dayOfWeek.value == 7 -> "Sunday highlights"
                newest.dayOfWeek.value == 6 -> "Saturday highlights"
                else -> "Day to remember"
            }
            val dateLabel = if (oldest == newest) {
                newest.format(monthDayFmt)
            } else {
                "${oldest.format(monthDayFmt)} – ${newest.format(monthDayFmt)}"
            }
            stories += EventStory(
                id = "event_$oldest",
                title = title,
                subtitle = "$dateLabel · ${groupItems.size} items",
                coverItem = groupItems.first(),
                items = groupItems
            )
            usedIds.addAll(groupItems.map { it.id })
        }

        // 3. Video highlights reel (2+ videos if room remains)
        val videos = items.filter { it.isVideo }.sortedByDescending { it.dateMillis }
        if (videos.size >= 2 && stories.size < maxStories) {
            stories += EventStory(
                id = "video_highlights",
                title = "Video highlights",
                subtitle = "${videos.size} clips ready to watch",
                coverItem = videos.first(),
                items = videos
            )
        }

        // 4. Fallback "Recent memories" card when user only has a handful of photos
        if (stories.isEmpty() && items.size >= 2) {
            val recent = items.sortedByDescending { it.dateMillis }.take(12)
            stories += EventStory(
                id = "recent_memories",
                title = "Recent memories",
                subtitle = "${recent.size} items saved on phone",
                coverItem = recent.first(),
                items = recent
            )
        }

        return stories.take(maxStories)
    }
}
