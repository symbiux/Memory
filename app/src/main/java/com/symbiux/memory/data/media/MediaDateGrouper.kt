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
        override val stableKey: String = "media_${if (media.isVideo) "v" else "i"}_${media.volumeName}_${media.id}"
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

    fun sortItems(items: List<MediaItem>, order: com.symbiux.memory.ui.theme.MediaSortOrder): List<MediaItem> =
        when (order) {
            com.symbiux.memory.ui.theme.MediaSortOrder.NEWEST -> sortCanonical(items)
            com.symbiux.memory.ui.theme.MediaSortOrder.OLDEST ->
                items.sortedWith(compareBy<MediaItem> { it.dateMillis }.thenBy { it.id })
            com.symbiux.memory.ui.theme.MediaSortOrder.NAME_ASC ->
                items.sortedWith(compareBy<MediaItem> { it.displayName.lowercase(Locale.getDefault()) }.thenByDescending { it.dateMillis })
            com.symbiux.memory.ui.theme.MediaSortOrder.SIZE_DESC ->
                items.sortedWith(compareByDescending<MediaItem> { it.sizeBytes }.thenByDescending { it.dateMillis })
        }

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

    // Groups items into bold Year headers + compact Month summary tiles for Month view.
    fun groupByYearAndMonth(
        items: List<MediaItem>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        unknownLabel: String = "Unknown"
    ): List<MonthGridRow> {
        if (items.isEmpty()) return emptyList()
        val sorted = sortCanonical(items)
        val monthShortFmt = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())

        val byYear = LinkedHashMap<Int, LinkedHashMap<Int, MutableList<MediaItem>>>()
        val unknownItems = mutableListOf<MediaItem>()

        sorted.forEach { item ->
            if (item.dateMillis <= 0L) {
                unknownItems.add(item)
            } else {
                val date = Instant.ofEpochMilli(item.dateMillis).atZone(zoneId).toLocalDate()
                byYear.getOrPut(date.year) { LinkedHashMap() }
                    .getOrPut(date.monthValue) { mutableListOf() }
                    .add(item)
            }
        }

        val rows = ArrayList<MonthGridRow>()
        byYear.keys.sortedDescending().forEach { year ->
            val months = byYear.getValue(year)
            val yearTotal = months.values.sumOf { it.size }
            rows.add(MonthGridRow.YearHeader(year = year, itemCount = yearTotal))
            months.keys.sortedDescending().forEach { month ->
                val list = months.getValue(month)
                val first = list.first()
                val label = LocalDate.of(year, month, 1).format(monthShortFmt)
                rows.add(
                    MonthGridRow.MonthTile(
                        key = "month_${year}_$month",
                        year = year,
                        month = month,
                        label = label,
                        itemCount = list.size,
                        coverItem = first,
                        firstMediaId = first.id
                    )
                )
            }
        }
        if (unknownItems.isNotEmpty()) {
            val first = unknownItems.first()
            rows.add(MonthGridRow.YearHeader(year = 0, itemCount = unknownItems.size, labelOverride = unknownLabel))
            rows.add(
                MonthGridRow.MonthTile(
                    key = "month_unknown",
                    year = 0,
                    month = 0,
                    label = unknownLabel,
                    itemCount = unknownItems.size,
                    coverItem = first,
                    firstMediaId = first.id
                )
            )
        }
        return rows
    }

    const val UNKNOWN_PLACE = "No location"
}

// Rows rendered inside the compact Month view (full-span year header + 3-column month tiles).
sealed interface MonthGridRow {
    val stableKey: String

    data class YearHeader(
        val year: Int,
        val itemCount: Int,
        val labelOverride: String? = null
    ) : MonthGridRow {
        override val stableKey: String = "year_${labelOverride ?: year}"
    }

    data class MonthTile(
        val key: String,
        val year: Int,
        val month: Int,
        val label: String,
        val itemCount: Int,
        val coverItem: MediaItem?,
        val firstMediaId: Long
    ) : MonthGridRow {
        override val stableKey: String = key
    }
}
