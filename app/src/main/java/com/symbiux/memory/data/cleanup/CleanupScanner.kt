package com.symbiux.memory.data.cleanup

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.symbiux.memory.data.media.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import kotlin.math.abs

enum class CleanupGroupKind {
    EXACT_PHOTOS,
    EXACT_VIDEOS,
    SIMILAR_SHOTS
}

data class CleanupGroup(
    val id: String,
    val kind: CleanupGroupKind,
    val items: List<MediaItem>,
    val keepItemId: Long,
    // Pre-selected items to remove (non-empty only for exact copies; similar shots are always "You choose").
    val defaultDeleteIds: Set<Long>
)

enum class PoorPhotoReason {
    BLURRY,
    TOO_DARK,
    OVEREXPOSED
}

data class PoorPhotoItem(
    val item: MediaItem,
    val reason: PoorPhotoReason,
    val sharpnessScore: Double,
    val avgBrightness: Double
)

data class CleanupScanResult(
    val exactGroups: List<CleanupGroup> = emptyList(),
    val similarGroups: List<CleanupGroup> = emptyList(),
    val poorItems: List<PoorPhotoItem> = emptyList(),
    val scannedCount: Int = 0
) {
    val totalIssueCount: Int
        get() = exactGroups.sumOf { (it.items.size - 1).coerceAtLeast(0) } +
            similarGroups.size +
            poorItems.size
}

// Strictly offline duplicate, similar-shot, and image-quality scanner.
// Never modifies or deletes files, and never logs file names, URIs, hashes, or locations.
object CleanupScanner {

    private const val MAX_IMAGES_TO_ANALYZE = 180
    private const val BLUR_SHARPNESS_THRESHOLD = 65.0
    private const val DARK_BRIGHTNESS_THRESHOLD = 26.0
    private const val OVEREXPOSED_BRIGHTNESS_THRESHOLD = 236.0
    private const val SIMILAR_MAX_HAMMING = 10

    suspend fun scanMedia(
        context: Context,
        items: List<MediaItem>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): CleanupScanResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext CleanupScanResult()

        // 1. Exact duplicates: only hash files that share a non-zero file size with another item.
        val sizeCandidates = items
            .filter { it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .filterValues { it.size >= 2 }
            .values
            .flatten()

        val imageCandidates = items
            .filter { !it.isVideo }
            .take(MAX_IMAGES_TO_ANALYZE)

        val totalWork = (sizeCandidates.size + imageCandidates.size).coerceAtLeast(1)
        var done = 0

        val hashById = HashMap<Long, String>(sizeCandidates.size)
        for (candidate in sizeCandidates) {
            sha256OfUri(context, candidate)?.let { hashById[candidate.id] = it }
            done++
            onProgress(done, totalWork)
        }

        val exactGroups = buildExactGroups(sizeCandidates, hashById)
        val exactDuplicateIds = exactGroups
            .flatMap { group -> group.items.map { it.id } }
            .toSet()

        // 2. Perceptual similarity & basic quality checks on downsampled thumbnails (no OOM risk).
        val dHashById = HashMap<Long, Long>(imageCandidates.size)
        val sharpnessById = HashMap<Long, Double>(imageCandidates.size)
        val poorItems = mutableListOf<PoorPhotoItem>()

        for (item in imageCandidates) {
            val metrics = analyzeImageThumbnail(context, item)
            if (metrics != null) {
                dHashById[item.id] = metrics.dHash
                sharpnessById[item.id] = metrics.sharpness
                if (item.id !in exactDuplicateIds) {
                    classifyPoorReason(metrics.sharpness, metrics.avgBrightness)?.let { reason ->
                        poorItems += PoorPhotoItem(
                            item = item,
                            reason = reason,
                            sharpnessScore = metrics.sharpness,
                            avgBrightness = metrics.avgBrightness
                        )
                    }
                }
            }
            done++
            onProgress(done, totalWork)
        }

        val similarGroups = buildSimilarGroups(
            items = imageCandidates,
            dHashById = dHashById,
            alreadyExactIds = exactDuplicateIds,
            sharpnessById = sharpnessById,
            maxHamming = SIMILAR_MAX_HAMMING
        )

        // Sort worst quality first so the most clearly blurry/dark photos appear at the top.
        val sortedPoor = poorItems.sortedBy {
            when (it.reason) {
                PoorPhotoReason.BLURRY -> it.sharpnessScore
                PoorPhotoReason.TOO_DARK -> it.avgBrightness
                PoorPhotoReason.OVEREXPOSED -> 255.0 - it.avgBrightness
            }
        }

        CleanupScanResult(
            exactGroups = exactGroups,
            similarGroups = similarGroups,
            poorItems = sortedPoor,
            scannedCount = imageCandidates.size.coerceAtLeast(sizeCandidates.size)
        )
    }

    // Pure helper: groups items sharing the exact same SHA-256 hash and selects one best copy to keep.
    fun buildExactGroups(
        items: List<MediaItem>,
        hashById: Map<Long, String>
    ): List<CleanupGroup> {
        return items
            .mapNotNull { item -> hashById[item.id]?.let { it to item } }
            .groupBy({ it.first }, { it.second })
            .filterValues { it.size >= 2 }
            .entries
            .mapIndexed { idx, (_, groupItems) ->
                val ordered = sortKeepFirst(groupItems, emptyMap())
                val keepId = ordered.first().id
                val allVideos = ordered.all { it.isVideo }
                CleanupGroup(
                    id = "exact_${idx}_${keepId}",
                    kind = if (allVideos) CleanupGroupKind.EXACT_VIDEOS else CleanupGroupKind.EXACT_PHOTOS,
                    items = ordered,
                    keepItemId = keepId,
                    defaultDeleteIds = ordered.drop(1).map { it.id }.toSet()
                )
            }
            .sortedByDescending { group -> group.items.drop(1).sumOf { it.sizeBytes } }
    }

    // Pure helper: clusters visually similar shots using 64-bit dHash Hamming distance.
    // Never pre-selects similar shots for deletion ("You choose").
    fun buildSimilarGroups(
        items: List<MediaItem>,
        dHashById: Map<Long, Long>,
        alreadyExactIds: Set<Long>,
        sharpnessById: Map<Long, Double> = emptyMap(),
        maxHamming: Int = SIMILAR_MAX_HAMMING
    ): List<CleanupGroup> {
        val eligible = items.filter { !it.isVideo && it.id !in alreadyExactIds && it.id in dHashById }
        val visited = HashSet<Long>(eligible.size)
        val groups = mutableListOf<CleanupGroup>()

        for (i in eligible.indices) {
            val seed = eligible[i]
            if (seed.id in visited) continue
            val seedHash = dHashById[seed.id] ?: continue
            val cluster = mutableListOf(seed)
            visited += seed.id

            for (j in i + 1 until eligible.size) {
                val other = eligible[j]
                if (other.id in visited) continue
                val otherHash = dHashById[other.id] ?: continue
                // Compare shots taken within 2 days so unrelated graphics don't falsely merge.
                val timeDeltaMillis = abs(seed.dateMillis - other.dateMillis)
                if (timeDeltaMillis <= 2L * 24L * 60L * 60L * 1000L && hammingDistance(seedHash, otherHash) <= maxHamming) {
                    cluster += other
                    visited += other.id
                }
            }

            if (cluster.size >= 2) {
                val ordered = sortKeepFirst(cluster, sharpnessById)
                val keepId = ordered.first().id
                groups += CleanupGroup(
                    id = "similar_${groups.size}_${keepId}",
                    kind = CleanupGroupKind.SIMILAR_SHOTS,
                    items = ordered,
                    keepItemId = keepId,
                    defaultDeleteIds = emptySet()
                )
            }
        }
        return groups.sortedByDescending { it.items.size }
    }

    // Ranks the best copy first: sharpest/highest-res, preferring Camera over WhatsApp/Downloads, then earliest.
    fun pickKeepItem(
        items: List<MediaItem>,
        sharpnessById: Map<Long, Double> = emptyMap()
    ): MediaItem = sortKeepFirst(items, sharpnessById).first()

    private fun sortKeepFirst(
        items: List<MediaItem>,
        sharpnessById: Map<Long, Double>
    ): List<MediaItem> = items.sortedWith(
        compareByDescending<MediaItem> { it.width.toLong() * it.height.toLong() }
            .thenByDescending { sharpnessById[it.id] ?: 0.0 }
            .thenByDescending { folderPriority(it.folderName, it.relativePath) }
            .thenBy { it.dateMillis }
            .thenByDescending { it.sizeBytes }
    )

    private fun folderPriority(folderName: String, relativePath: String): Int {
        val combined = "$folderName $relativePath".lowercase()
        return when {
            "camera" in combined || "dcim" in combined -> 3
            "whatsapp" in combined -> 1
            "download" in combined -> 0
            else -> 2
        }
    }

    fun classifyPoorReason(sharpness: Double, avgBrightness: Double): PoorPhotoReason? = when {
        avgBrightness < DARK_BRIGHTNESS_THRESHOLD -> PoorPhotoReason.TOO_DARK
        avgBrightness > OVEREXPOSED_BRIGHTNESS_THRESHOLD -> PoorPhotoReason.OVEREXPOSED
        sharpness < BLUR_SHARPNESS_THRESHOLD -> PoorPhotoReason.BLURRY
        else -> null
    }

    // Computes a 64-bit difference hash (dHash) from a 9x8 grayscale luminance array.
    fun computeDHashFrom9x8(gray9x8: IntArray): Long {
        require(gray9x8.size == 72) { "Expected 9x8 luminance grid (72 samples)." }
        var hash = 0L
        var bit = 0
        for (row in 0 until 8) {
            for (col in 0 until 8) {
                val left = gray9x8[row * 9 + col]
                val right = gray9x8[row * 9 + col + 1]
                if (left > right) {
                    hash = hash or (1L shl bit)
                }
                bit++
            }
        }
        return hash
    }

    fun hammingDistance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    // Variance of a simple 3x3 Laplacian kernel; low variance indicates a soft/blurry image.
    fun computeLaplacianVariance(gray: IntArray, width: Int, height: Int): Double {
        if (width < 3 || height < 3 || gray.size < width * height) return 0.0
        var sum = 0.0
        var sumSq = 0.0
        var count = 0
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val center = gray[y * width + x]
                val lap = (
                    gray[(y - 1) * width + x] +
                        gray[(y + 1) * width + x] +
                        gray[y * width + (x - 1)] +
                        gray[y * width + (x + 1)] -
                        4 * center
                    ).toDouble()
                sum += lap
                sumSq += lap * lap
                count++
            }
        }
        if (count == 0) return 0.0
        val mean = sum / count
        return (sumSq / count) - (mean * mean)
    }

    fun computeAverageBrightness(gray: IntArray): Double {
        if (gray.isEmpty()) return 0.0
        return gray.sum().toDouble() / gray.size.toDouble()
    }

    private data class ImageMetrics(
        val dHash: Long,
        val sharpness: Double,
        val avgBrightness: Double
    )

    private fun analyzeImageThumbnail(context: Context, item: MediaItem): ImageMetrics? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sample = 1
            while (bounds.outWidth / sample > 128 && bounds.outHeight / sample > 128) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = context.contentResolver.openInputStream(item.uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null

            try {
                // Quality metrics on a small <= 64x64 bitmap.
                val qW = bitmap.width.coerceAtMost(64)
                val qH = bitmap.height.coerceAtMost(64)
                val scaledQuality = Bitmap.createScaledBitmap(bitmap, qW, qH, true)
                val gray = toGrayscale(scaledQuality)
                val sharpness = computeLaplacianVariance(gray, qW, qH)
                val brightness = computeAverageBrightness(gray)
                if (scaledQuality !== bitmap) scaledQuality.recycle()

                // dHash on 9x8 bitmap.
                val scaledHash = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
                val gray9x8 = toGrayscale(scaledHash)
                val dHash = computeDHashFrom9x8(gray9x8)
                if (scaledHash !== bitmap) scaledHash.recycle()

                ImageMetrics(dHash = dHash, sharpness = sharpness, avgBrightness = brightness)
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()
    }

    private fun toGrayscale(bitmap: Bitmap): IntArray {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        return IntArray(pixels.size) { i ->
            val p = pixels[i]
            val r = Color.red(p)
            val g = Color.green(p)
            val b = Color.blue(p)
            (0.299 * r + 0.587 * g + 0.114 * b).toInt().coerceIn(0, 255)
        }
    }

    private fun sha256OfUri(context: Context, item: MediaItem): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            context.contentResolver.openInputStream(item.uri)?.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            } ?: return@runCatching null
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }
}
