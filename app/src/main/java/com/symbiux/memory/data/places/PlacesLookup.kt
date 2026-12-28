package com.symbiux.memory.data.places

import android.content.Context
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import com.symbiux.memory.data.media.MediaDateGrouper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// One city entry loaded from the bundled offline GeoNames TSV asset (CC BY 4.0).
data class CityCoordinate(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

// Pure offline nearest-city lookup and EXIF GPS reader.
// Privacy rule: NEVER log latitude, longitude, or photo file names.
object PlacesLookup {
    const val ASSET_FILE = "geonames_cities.tsv"
    // Maximum distance (km) to match a photo to a city; farther away shows "No location".
    const val MAX_MATCH_DISTANCE_KM = 120.0

    fun parseCities(tsvText: String): List<CityCoordinate> {
        val result = ArrayList<CityCoordinate>(200)
        tsvText.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val parts = line.split('\t')
            if (parts.size < 3) return@forEach
            val name = parts[0].trim()
            val lat = parts[1].trim().toDoubleOrNull() ?: return@forEach
            val lon = parts[2].trim().toDoubleOrNull() ?: return@forEach
            if (name.isNotEmpty()) {
                result.add(CityCoordinate(name, lat, lon))
            }
        }
        return result
    }

    fun loadBundledCities(context: Context): List<CityCoordinate> = runCatching {
        context.assets.open(ASSET_FILE).bufferedReader().use { parseCities(it.readText()) }
    }.getOrDefault(emptyList())

    fun nearestCity(
        latitude: Double,
        longitude: Double,
        cities: List<CityCoordinate>,
        maxDistanceKm: Double = MAX_MATCH_DISTANCE_KM
    ): String {
        if (cities.isEmpty()) return MediaDateGrouper.UNKNOWN_PLACE
        var bestName = MediaDateGrouper.UNKNOWN_PLACE
        var bestDistance = Double.MAX_VALUE
        for (city in cities) {
            val km = haversineKm(latitude, longitude, city.latitude, city.longitude)
            if (km < bestDistance) {
                bestDistance = km
                bestName = city.name
            }
        }
        return if (bestDistance <= maxDistanceKm) bestName else MediaDateGrouper.UNKNOWN_PLACE
    }

    // Reads EXIF GPS tags offline using MediaStore.setRequireOriginal (needs ACCESS_MEDIA_LOCATION).
    // Returns "No location" if permission is absent, tags are missing, or file cannot be parsed.
    suspend fun resolveCityForUri(
        context: Context,
        uri: Uri,
        isVideo: Boolean,
        cities: List<CityCoordinate>
    ): String = withContext(Dispatchers.IO) {
        if (isVideo || cities.isEmpty()) return@withContext MediaDateGrouper.UNKNOWN_PLACE
        runCatching {
            val readableUri = runCatching { MediaStore.setRequireOriginal(uri) }.getOrDefault(uri)
            context.contentResolver.openInputStream(readableUri)?.use { stream ->
                val exif = ExifInterface(stream)
                val latLong = FloatArray(2)
                if (exif.getLatLong(latLong)) {
                    nearestCity(latLong[0].toDouble(), latLong[1].toDouble(), cities)
                } else {
                    MediaDateGrouper.UNKNOWN_PLACE
                }
            } ?: MediaDateGrouper.UNKNOWN_PLACE
        }.getOrDefault(MediaDateGrouper.UNKNOWN_PLACE)
    }

    internal fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }
}
