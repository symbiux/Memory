package com.symbiux.memory.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// Counts shown on the All / Photos / Videos filter chips.
data class MediaCounts(
    val photos: Int = 0,
    val videos: Int = 0
) {
    val all: Int get() = photos + videos
}

// One paged MediaStore query result including raw row count so pagination stays exact.
data class MediaPageResult(
    val items: List<MediaItem>,
    val rawRowCount: Int
)

// Reads images and videos directly from MediaStore.Images and MediaStore.Video across every
// mounted external volume (internal storage + SD cards) with safe fallbacks for OEM Android
// 11–16+ quirks. Never logs file names, folders, URIs, or paths.
class MediaStoreReader(private val context: Context) {
    private val resolver: ContentResolver = context.contentResolver
    private val filesUri: Uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)

    private val snapshotMutex = Mutex()
    private var cachedSnapshot: List<MediaItem>? = null
    private var cachedCounts: MediaCounts = MediaCounts()

    // Reads one page newest-first. offset == 0 always performs a fresh multi-volume scan so
    // OEM Bundle LIMIT/OFFSET bugs and raw IS_TRASHED SQL issues can never hide photos or albums.
    suspend fun loadPageResult(offset: Int, limit: Int): MediaPageResult = withContext(Dispatchers.IO) {
        val safeLimit = limit.coerceAtLeast(1)
        val safeOffset = offset.coerceAtLeast(0)
        val snapshot = snapshotMutex.withLock {
            if (safeOffset == 0 || cachedSnapshot == null) {
                val scanned = scanAllMedia()
                cachedSnapshot = scanned
                cachedCounts = computeCounts(scanned)
                scanned
            } else {
                cachedSnapshot.orEmpty()
            }
        }
        if (safeOffset >= snapshot.size) {
            return@withContext MediaPageResult(items = emptyList(), rawRowCount = 0)
        }
        val end = (safeOffset + safeLimit).coerceAtMost(snapshot.size)
        val slice = snapshot.subList(safeOffset, end).toList()
        MediaPageResult(items = slice, rawRowCount = slice.size)
    }

    suspend fun loadPage(offset: Int, limit: Int): List<MediaItem> =
        loadPageResult(offset = offset, limit = limit).items

    // Lightweight exact image/video counts aligned with the same multi-volume Images/Video scan.
    suspend fun countMedia(): MediaCounts = withContext(Dispatchers.IO) {
        snapshotMutex.withLock {
            val existing = cachedSnapshot
            if (existing != null) return@withLock cachedCounts
            val scanned = scanAllMedia()
            cachedSnapshot = scanned
            val counts = computeCounts(scanned)
            cachedCounts = counts
            counts
        }
    }

    // Forces a fresh multi-volume MediaStore scan and returns accurate counts.
    suspend fun refreshCounts(): MediaCounts = withContext(Dispatchers.IO) {
        snapshotMutex.withLock {
            val scanned = scanAllMedia()
            cachedSnapshot = scanned
            val counts = computeCounts(scanned)
            cachedCounts = counts
            counts
        }
    }

    private fun scanAllMedia(): List<MediaItem> {
        val seenUris = LinkedHashSet<String>()
        val collected = ArrayList<MediaItem>(256)

        val volumes = discoverExternalVolumes()
        for (volume in volumes) {
            val imageUri = safeCollectionUri(isVideo = false, volumeName = volume)
            val videoUri = safeCollectionUri(isVideo = true, volumeName = volume)
            queryCollection(uri = imageUri, isVideo = false, fallbackVolume = volume, seenUris = seenUris, out = collected)
            queryCollection(uri = videoUri, isVideo = true, fallbackVolume = volume, seenUris = seenUris, out = collected)
        }

        // Safety fallback for custom ROMs where per-volume URIs return nothing.
        if (collected.isEmpty()) {
            queryCollection(
                uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                isVideo = false,
                fallbackVolume = MediaStore.VOLUME_EXTERNAL_PRIMARY,
                seenUris = seenUris,
                out = collected
            )
            queryCollection(
                uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                isVideo = true,
                fallbackVolume = MediaStore.VOLUME_EXTERNAL_PRIMARY,
                seenUris = seenUris,
                out = collected
            )
        }

        // Final fallback using MediaStore.Files with null-safe selection for rare edge cases.
        if (collected.isEmpty()) {
            queryFilesFallback(seenUris = seenUris, out = collected)
        }

        return MediaDateGrouper.sortCanonical(collected)
    }

    private fun discoverExternalVolumes(): List<String> {
        val discovered = runCatching {
            MediaStore.getExternalVolumeNames(context)
        }.getOrNull().orEmpty()
        val ordered = LinkedHashSet<String>()
        if (discovered.contains(MediaStore.VOLUME_EXTERNAL_PRIMARY)) {
            ordered.add(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        discovered.sorted().forEach { vol ->
            if (vol.isNotBlank()) ordered.add(vol)
        }
        if (ordered.isEmpty()) {
            ordered.add(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        return ordered.toList()
    }

    private fun safeCollectionUri(isVideo: Boolean, volumeName: String): Uri = runCatching {
        if (isVideo) {
            MediaStore.Video.Media.getContentUri(volumeName)
        } else {
            MediaStore.Images.Media.getContentUri(volumeName)
        }
    }.getOrElse {
        if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }

    private fun queryCollection(
        uri: Uri,
        isVideo: Boolean,
        fallbackVolume: String,
        seenUris: MutableSet<String>,
        out: MutableList<MediaItem>
    ) {
        val fullProjection = buildCollectionProjection(isVideo)
        val minimalProjection = buildMinimalProjection(isVideo)
        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC, ${MediaStore.MediaColumns._ID} DESC"

        val cursor = runCatching {
            resolver.query(uri, fullProjection, null, null, sortOrder)
        }.getOrNull() ?: runCatching {
            // Some OEM providers reject specific projection columns or compound sort strings.
            resolver.query(uri, minimalProjection, null, null, null)
        }.getOrNull()

        cursor?.use { c ->
            readCursorRows(
                cursor = c,
                isVideoFixed = isVideo,
                fallbackVolume = fallbackVolume,
                seenUris = seenUris,
                out = out
            )
        }
    }

    private fun queryFilesFallback(
        seenUris: MutableSet<String>,
        out: MutableList<MediaItem>
    ) {
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.DATE_TAKEN,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.WIDTH,
            MediaStore.Files.FileColumns.HEIGHT,
            MediaStore.Files.FileColumns.DURATION,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.VOLUME_NAME
        )
        val selection = buildMediaSelection()
        val selectionArgs = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
        )
        val cursor = runCatching {
            resolver.query(filesUri, projection, selection, selectionArgs, "${MediaStore.Files.FileColumns.DATE_ADDED} DESC")
        }.getOrNull() ?: runCatching {
            val simpleSelection = "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
            resolver.query(filesUri, projection, simpleSelection, selectionArgs, null)
        }.getOrNull()

        cursor?.use { c ->
            readCursorRows(
                cursor = c,
                isVideoFixed = null,
                fallbackVolume = MediaStore.VOLUME_EXTERNAL_PRIMARY,
                seenUris = seenUris,
                out = out
            )
        }
    }

    private fun readCursorRows(
        cursor: Cursor,
        isVideoFixed: Boolean?,
        fallbackVolume: String,
        seenUris: MutableSet<String>,
        out: MutableList<MediaItem>
    ) {
        val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
        if (idCol < 0) return
        val typeCol = if (isVideoFixed == null) cursor.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE) else -1
        val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
        val takenCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
        val addedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
        val modCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
        val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
        val widthCol = cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
        val heightCol = cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
        val durCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
        val bucketCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
        val relPathCol = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
        val volCol = cursor.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME)

        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            if (id <= 0L) continue
            val isVideo = isVideoFixed ?: when {
                typeCol < 0 -> continue
                cursor.getInt(typeCol) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> true
                cursor.getInt(typeCol) == MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> false
                else -> continue
            }
            val volumeName = (if (volCol >= 0) cursor.getString(volCol) else null)
                ?.trim()
                .orEmpty()
                .ifBlank { fallbackVolume.ifBlank { MediaStore.VOLUME_EXTERNAL_PRIMARY } }

            val itemUri = buildItemUri(isVideo = isVideo, id = id, volumeName = volumeName)
            val uriKey = itemUri.toString()
            if (!seenUris.add(uriKey)) continue

            val name = (if (nameCol >= 0) cursor.getString(nameCol) else null)
                ?.takeIf { it.isNotBlank() } ?: "Unnamed"
            val mime = (if (mimeCol >= 0) cursor.getString(mimeCol) else null)
                ?.takeIf { it.isNotBlank() } ?: if (isVideo) "video/*" else "image/*"
            val taken = if (takenCol >= 0) cursor.getLong(takenCol) else 0L
            val added = (if (addedCol >= 0) cursor.getLong(addedCol) else 0L) * 1000L
            val modified = (if (modCol >= 0) cursor.getLong(modCol) else 0L) * 1000L
            val dateMillis = when {
                taken > 0L -> taken
                added > 0L -> added
                modified > 0L -> modified
                else -> 0L
            }

            val bucketName = if (bucketCol >= 0) cursor.getString(bucketCol) else null
            val relativePath = (if (relPathCol >= 0) cursor.getString(relPathCol) else null)
                .orEmpty()
                .trim()
                .trimEnd('/')
            val folder = resolveFolderName(bucketDisplayName = bucketName, relativePath = relativePath)

            out.add(
                MediaItem(
                    id = id,
                    uri = itemUri,
                    displayName = name,
                    mimeType = mime,
                    isVideo = isVideo,
                    dateMillis = dateMillis,
                    sizeBytes = (if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L).coerceAtLeast(0L),
                    width = (if (widthCol >= 0) cursor.getInt(widthCol) else 0).coerceAtLeast(0),
                    height = (if (heightCol >= 0) cursor.getInt(heightCol) else 0).coerceAtLeast(0),
                    durationMillis = if (isVideo && durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L,
                    folderName = folder,
                    relativePath = relativePath,
                    volumeName = volumeName
                )
            )
        }
    }

    private fun computeCounts(items: List<MediaItem>): MediaCounts {
        var photos = 0
        var videos = 0
        items.forEach { if (it.isVideo) videos++ else photos++ }
        return MediaCounts(photos = photos, videos = videos)
    }

    // Emits whenever Android reports a photo or video was added, changed, or deleted on any volume.
    fun observeChanges(): Flow<Unit> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        val registered = LinkedHashSet<Uri>()
        registered.add(filesUri)
        registered.add(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        registered.add(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        discoverExternalVolumes().forEach { volume ->
            registered.add(safeCollectionUri(isVideo = false, volumeName = volume))
            registered.add(safeCollectionUri(isVideo = true, volumeName = volume))
        }
        registered.forEach { uri ->
            runCatching { resolver.registerContentObserver(uri, true, observer) }
        }
        awaitClose {
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }

    companion object {
        // Loads 300 items per page so initial render stays instant even with 10,000+ items.
        const val PAGE_SIZE = 300

        // Prefers Android's canonical BUCKET_DISPLAY_NAME so Camera, Screenshots, Downloads,
        // WhatsApp Images, Instagram, Telegram, etc. match other gallery apps reliably.
        fun resolveFolderName(bucketDisplayName: String?, relativePath: String?): String {
            val bucket = bucketDisplayName?.trim().orEmpty()
            if (bucket.isNotEmpty()) return bucket
            val relFolder = relativePath?.trim()?.trimEnd('/')?.substringAfterLast('/')?.trim().orEmpty()
            if (relFolder.isNotEmpty()) return relFolder
            return "Device"
        }

        private fun buildCollectionProjection(isVideo: Boolean): Array<String> = if (isVideo) {
            arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.DATE_TAKEN,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.DATE_MODIFIED,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.DURATION,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
                MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.VOLUME_NAME
            )
        } else {
            arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.MIME_TYPE,
                MediaStore.Images.Media.DATE_TAKEN,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.DATE_MODIFIED,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
                MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.VOLUME_NAME
            )
        }

        private fun buildMinimalProjection(isVideo: Boolean): Array<String> = if (isVideo) {
            arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.DATE_MODIFIED,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME
            )
        } else {
            arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.MIME_TYPE,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.DATE_MODIFIED,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME
            )
        }

        // Null-safe SQL filters used for the MediaStore.Files fallback query so files with
        // NULL IS_PENDING or NULL IS_TRASHED are never dropped.
        fun buildMediaSelection(): String =
            "(${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?) " +
                "AND (${MediaStore.MediaColumns.IS_PENDING}=0 OR ${MediaStore.MediaColumns.IS_PENDING} IS NULL) " +
                "AND (${MediaStore.MediaColumns.IS_TRASHED}=0 OR ${MediaStore.MediaColumns.IS_TRASHED} IS NULL)"

        fun buildCountSelection(): String =
            "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? " +
                "AND (${MediaStore.MediaColumns.IS_PENDING}=0 OR ${MediaStore.MediaColumns.IS_PENDING} IS NULL) " +
                "AND (${MediaStore.MediaColumns.IS_TRASHED}=0 OR ${MediaStore.MediaColumns.IS_TRASHED} IS NULL)"

        fun buildItemUri(isVideo: Boolean, id: Long, volumeName: String): Uri {
            val cleanVolume = volumeName.trim()
            val baseUri = if (cleanVolume.isNotEmpty() && !cleanVolume.equals(MediaStore.VOLUME_EXTERNAL, ignoreCase = true)) {
                runCatching {
                    if (isVideo) {
                        MediaStore.Video.Media.getContentUri(cleanVolume)
                    } else {
                        MediaStore.Images.Media.getContentUri(cleanVolume)
                    }
                }.getOrElse {
                    if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
            } else {
                if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            return ContentUris.withAppendedId(baseUri, id)
        }
    }
}
