package com.symbiux.memory.data.media

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// One row shown inside the lazy gallery grid: either a group header or a photo/video tile.
sealed interface GalleryRow {
    val stableKey: String

    data class Header(
        val id: String,
        val title: String,
        val subtitle: String? = null,
        val placeLabel: String? = null,
        val memberIds: List<Long> = emptyList(),
        val localDate: LocalDate? = null
    ) : GalleryRow {
        override val stableKey: String = "header_$id"
    }

    data class Item(
        val media: MediaItem,
        val globalIndex: Int
    ) : GalleryRow {
        override val stableKey: String = "media_${media.id}"
    }
}

// Groups photos and videos clearly by day/month/year or by offline city name.
object MediaDateGrouper {
    private val dayFormatter = DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault())
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    private val fullDateFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault())
    private val scrollbarDateFormatter = DateTimeFormatter.ofPattern("d-MMM-yy", Locale.ENGLISH)

    // Single canonical order shared by gallery grids, albums, search results, and viewer.
    val MEDIA_COMPARATOR: Comparator<MediaItem> =
        compareByDescending<MediaItem> { it.dateMillis }.thenByDescending { it.id }

    fun sortCanonical(items: List<MediaItem>): List<MediaItem> =
        items.sortedWith(MEDIA_COMPARATOR)

    fun formatScrollbarDate(date: LocalDate?): String =
        date?.format(scrollbarDateFormatter) ?: "Unknown"

    fun groupByDayMonthYear(
        items: List<MediaItem>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        todayLabel: String = "Today",
        yesterdayLabel: String = "Yesterday",
        placeNames: Map<Long, String> = emptyMap()
    ): List<GalleryRow> {
        if (items.isEmpty()) return emptyList()

        val sorted = sortCanonical(items)
        val result = ArrayList<GalleryRow>(sorted.size + 32)
        val bucketMap = LinkedHashMap<String, MutableList<Pair<Int, MediaItem>>>()
        val bucketDate = HashMap<String, LocalDate>()
        val bucketUnknown = HashMap<String, Boolean>()

        sorted.forEachIndexed { index, item ->
            val isUnknown = item.dateMillis <= 0L
            val date = if (!isUnknown) {
                Instant.ofEpochMilli(item.dateMillis).atZone(zoneId).toLocalDate()
            } else {
                LocalDate.of(1970, 1, 1)
            }
            val key = if (isUnknown) "unknown" else date.toString()
            bucketMap.getOrPut(key) { mutableListOf() }.add(index to item)
            bucketDate[key] = date
            bucketUnknown[key] = isUnknown
        }

        bucketMap.forEach { (bucketKey, pairs) ->
            val date = bucketDate.getValue(bucketKey)
            val isUnknown = bucketUnknown.getValue(bucketKey)
            val title = when {
                isUnknown -> "Unknown date"
                date == today -> todayLabel
                date == today.minusDays(1) -> yesterdayLabel
                date.year == today.year -> date.format(dayFormatter)
                else -> date.format(fullDateFormatter)
            }
            val subtitle = when {
                isUnknown -> null
                date == today || date == today.minusDays(1) -> date.format(shortDateFormatter)
                else -> date.format(monthYearFormatter)
            }
            // Pick the most frequent known city in this day bucket for the right-hand label.
            val topPlace = pairs
                .mapNotNull { placeNames[it.second.id]?.takeIf { name -> name.isNotBlank() && name != UNKNOWN_PLACE } }
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key

            result.add(
                GalleryRow.Header(
                    id = bucketKey,
                    title = title,
                    subtitle = subtitle,
                    placeLabel = topPlace,
                    memberIds = pairs.map { it.second.id },
                    localDate = if (isUnknown) null else date
                )
            )
            pairs.forEach { (globalIdx, media) ->
                result.add(GalleryRow.Item(media = media, globalIndex = globalIdx))
            }
        }
        return result
    }

    // Groups items by resolved city name (used when Location is selected in hold-to-select mode).
    fun groupByLocation(
        items: List<MediaItem>,
        placeNames: Map<Long, String>,
        unknownLocationLabel: String = UNKNOWN_PLACE
    ): List<GalleryRow> {
        if (items.isEmpty()) return emptyList()

        val sorted = sortCanonical(items)
        val grouped = LinkedHashMap<String, MutableList<Pair<Int, MediaItem>>>()
        sorted.forEachIndexed { index, item ->
            val city = placeNames[item.id]?.takeIf { it.isNotBlank() } ?: unknownLocationLabel
            grouped.getOrPut(city) { mutableListOf() }.add(index to item)
        }

        val orderedKeys = grouped.keys.sortedWith(
            compareBy<String> { it == unknownLocationLabel }.thenBy { it.lowercase(Locale.getDefault()) }
        )

        val result = ArrayList<GalleryRow>(sorted.size + orderedKeys.size)
        orderedKeys.forEach { city ->
            val pairs = grouped.getValue(city)
            result.add(
                GalleryRow.Header(
                    id = "loc_$city",
                    title = city,
                    subtitle = "${pairs.size}",
                    placeLabel = null,
                    memberIds = pairs.map { it.second.id }
                )
            )
            pairs.forEach { (globalIdx, media) ->
                result.add(GalleryRow.Item(media = media, globalIndex = globalIdx))
            }
        }
        return result
    }

    const val UNKNOWN_PLACE = "No location"
}
