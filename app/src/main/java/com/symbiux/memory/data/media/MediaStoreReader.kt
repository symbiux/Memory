package com.symbiux.memory.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

// Counts shown on the All / Photos / Videos filter chips.
data class MediaCounts(
    val photos: Int = 0,
    val videos: Int = 0
) {
    val all: Int get() = photos + videos
}

// Reads images and videos from MediaStore in pages and watches for file changes.
// Never logs file names, folders, or paths.
class MediaStoreReader(context: Context) {
    private val resolver: ContentResolver = context.contentResolver
    private val filesUri: Uri = MediaStore.Files.getContentUri("external")

    // Reads one page of images and videos newest-first using Android 11+ Bundle query args.
    suspend fun loadPage(offset: Int, limit: Int): List<MediaItem> = withContext(Dispatchers.IO) {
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
            MediaStore.Files.FileColumns.RELATIVE_PATH
        )
        val selection =
            "(${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?) " +
                "AND ${MediaStore.MediaColumns.IS_PENDING}=0"
        val selectionArgs = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
        )
        val queryArgs = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
            putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                arrayOf(MediaStore.Files.FileColumns.DATE_ADDED, MediaStore.Files.FileColumns._ID)
            )
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
            putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
            putInt(ContentResolver.QUERY_ARG_OFFSET, offset)
        }

        val items = ArrayList<MediaItem>(limit.coerceAtLeast(16))
        runCatching {
            resolver.query(filesUri, projection, queryArgs, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val typeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                val takenCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_TAKEN)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.HEIGHT)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DURATION)
                val relPathCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.RELATIVE_PATH)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    if (id <= 0L) continue
                    val mediaType = cursor.getInt(typeCol)
                    val isVideo = when (mediaType) {
                        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> true
                        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> false
                        else -> continue
                    }
                    val baseUri = if (isVideo) {
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    } else {
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    }
                    val itemUri = ContentUris.withAppendedId(baseUri, id)
                    val name = cursor.getString(nameCol) ?: "Unnamed"
                    val mime = cursor.getString(mimeCol) ?: if (isVideo) "video/*" else "image/*"
                    val taken = cursor.getLong(takenCol)
                    val added = cursor.getLong(addedCol) * 1000L
                    val modified = cursor.getLong(modCol) * 1000L
                    val dateMillis = when {
                        taken > 0L -> taken
                        added > 0L -> added
                        modified > 0L -> modified
                        else -> 0L
                    }
                    val relativePath = cursor.getString(relPathCol).orEmpty().trimEnd('/')
                    val folder = relativePath.substringAfterLast('/').ifEmpty { "Device" }

                    items.add(
                        MediaItem(
                            id = id,
                            uri = itemUri,
                            displayName = name,
                            mimeType = mime,
                            isVideo = isVideo,
                            dateMillis = dateMillis,
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            width = cursor.getInt(widthCol).coerceAtLeast(0),
                            height = cursor.getInt(heightCol).coerceAtLeast(0),
                            durationMillis = if (isVideo) cursor.getLong(durCol).coerceAtLeast(0L) else 0L,
                            folderName = folder,
                            relativePath = relativePath
                        )
                    )
                }
            }
        }
        items
    }

    // Queries lightweight image/video counts so filter chips stay accurate even before all pages load.
    suspend fun countMedia(): MediaCounts = withContext(Dispatchers.IO) {
        val photos = countType(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE)
        val videos = countType(MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO)
        MediaCounts(photos = photos, videos = videos)
    }

    private fun countType(mediaType: Int): Int = runCatching {
        resolver.query(
            filesUri,
            arrayOf(MediaStore.Files.FileColumns._ID),
            "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? AND ${MediaStore.MediaColumns.IS_PENDING}=0",
            arrayOf(mediaType.toString()),
            null
        )?.use { it.count } ?: 0
    }.getOrDefault(0)

    // Emits whenever Android reports a photo or video was added, changed, or deleted.
    fun observeChanges(): Flow<Unit> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer)
        resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
        awaitClose {
            resolver.unregisterContentObserver(observer)
        }
    }

    companion object {
        // Loads 300 items per page so even 10,000 items feel instant and light on RAM.
        const val PAGE_SIZE = 300
    }
}
