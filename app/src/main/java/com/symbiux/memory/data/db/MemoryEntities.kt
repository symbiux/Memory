package com.symbiux.memory.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

// Stores small app settings (theme, accent, customize options, guide progress) inside the encrypted database.
@Entity(tableName = "app_preferences")
data class AppPreferenceEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAtMillis: Long
)

// Simple record table used in Phase 0 to verify encrypted persistence across restarts.
@Entity(tableName = "db_check_entries")
data class DbCheckEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val createdAtMillis: Long
)

@Dao
interface MemoryCoreDao {
    @Query("SELECT value FROM app_preferences WHERE `key` = :key LIMIT 1")
    fun observePreference(key: String): Flow<String?>

    @Query("SELECT value FROM app_preferences WHERE `key` = :key LIMIT 1")
    suspend fun getPreference(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putPreference(entity: AppPreferenceEntity)

    @Query("DELETE FROM app_preferences WHERE `key` = :key")
    suspend fun deletePreference(key: String)

    @Query("SELECT COUNT(*) FROM db_check_entries")
    fun observeCheckCount(): Flow<Int>

    @Query("SELECT * FROM app_preferences")
    suspend fun getAllPreferences(): List<AppPreferenceEntity>

    @Insert
    suspend fun insertCheckEntry(entry: DbCheckEntryEntity)
}

// Tracks photos and videos marked as favourites inside Memory's own encrypted database.
@Entity(tableName = "favourites")
data class FavouriteEntity(
    @PrimaryKey val mediaId: Long,
    val contentUri: String,
    val addedAtMillis: Long
)

@Dao
interface FavouriteDao {
    @Query("SELECT mediaId FROM favourites")
    fun observeFavouriteIds(): Flow<List<Long>>

    @Query("SELECT COUNT(*) FROM favourites WHERE mediaId = :mediaId")
    suspend fun countByMediaId(mediaId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavourite(entity: FavouriteEntity)

    @Query("SELECT * FROM favourites")
    suspend fun getAllFavourites(): List<FavouriteEntity>

    @Query("DELETE FROM favourites WHERE mediaId = :mediaId")
    suspend fun deleteFavourite(mediaId: Long)
}

// User-created custom albums. Deleting an album never deletes the underlying photos or videos.
@Entity(tableName = "custom_albums")
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int,
    val createdAtMillis: Long
)

// Links photos and videos to custom albums by MediaStore ID.
@Entity(
    tableName = "album_media",
    primaryKeys = ["albumId", "mediaId"],
    indices = [Index(value = ["albumId"]), Index(value = ["mediaId"])]
)
data class AlbumMediaEntity(
    val albumId: Long,
    val mediaId: Long,
    val contentUri: String,
    val addedAtMillis: Long
)

@Dao
interface AlbumDao {
    @Query("SELECT * FROM custom_albums ORDER BY sortOrder ASC, createdAtMillis ASC")
    fun observeAlbums(): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM custom_albums ORDER BY sortOrder ASC, createdAtMillis ASC")
    suspend fun getAlbums(): List<AlbumEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM custom_albums")
    suspend fun maxSortOrder(): Int

    @Insert
    suspend fun insertAlbum(album: AlbumEntity): Long

    @Query("UPDATE custom_albums SET name = :newName WHERE id = :albumId")
    suspend fun renameAlbum(albumId: Long, newName: String)

    @Query("UPDATE custom_albums SET sortOrder = :sortOrder WHERE id = :albumId")
    suspend fun updateSortOrder(albumId: Long, sortOrder: Int)

    @Query("DELETE FROM custom_albums WHERE id = :albumId")
    suspend fun deleteAlbum(albumId: Long)

    @Query("DELETE FROM album_media WHERE albumId = :albumId")
    suspend fun clearAlbumMedia(albumId: Long)

    @Query("SELECT * FROM album_media ORDER BY addedAtMillis DESC")
    fun observeAllAlbumMedia(): Flow<List<AlbumMediaEntity>>

    @Query("SELECT * FROM album_media ORDER BY addedAtMillis DESC")
    suspend fun getAllAlbumMedia(): List<AlbumMediaEntity>

    @Query("SELECT mediaId FROM album_media WHERE albumId = :albumId ORDER BY addedAtMillis DESC")
    fun observeMediaIdsInAlbum(albumId: Long): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlbumMedia(entries: List<AlbumMediaEntity>)

    @Query("DELETE FROM album_media WHERE albumId = :albumId AND mediaId IN (:mediaIds)")
    suspend fun removeMediaFromAlbum(albumId: Long, mediaIds: List<Long>)
}

// Offline cache mapping MediaStore IDs to resolved city names (never logged).
@Entity(tableName = "media_places")
data class MediaPlaceEntity(
    @PrimaryKey val mediaId: Long,
    val cityName: String,
    val updatedAtMillis: Long
)

@Dao
interface MediaPlaceDao {
    @Query("SELECT * FROM media_places")
    fun observeAllPlaces(): Flow<List<MediaPlaceEntity>>

    @Query("SELECT mediaId FROM media_places")
    suspend fun getCachedMediaIds(): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaces(entries: List<MediaPlaceEntity>)
}

// Recovery journal for items moved to Memory's 60-day Trash.
// States:
// - COPYING: safe copy started (not verified yet).
// - VERIFIED: safe copy written, flushed, and SHA-256 verified before asking Android to delete original.
// - DELETED: user approved removal of original; item rests safely in Trash for 60 days.
// - RESTORING: being written back to MediaStore and verified before removing the Trash copy.
@Entity(tableName = "trash_items")
data class TrashItemEntity(
    @PrimaryKey val id: String,
    val originalMediaId: Long,
    val originalUri: String,
    val privateFilePath: String,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val dateMillis: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMillis: Long,
    val relativePath: String,
    val sha256: String,
    val state: String,
    val trashedAtMillis: Long,
    val expiresAtMillis: Long
) {
    companion object {
        const val STATE_COPYING = "COPYING"
        const val STATE_VERIFIED = "VERIFIED"
        const val STATE_DELETED = "DELETED"
        const val STATE_RESTORING = "RESTORING"
    }
}

@Dao
interface TrashDao {
    @Query("SELECT * FROM trash_items WHERE state = 'DELETED' ORDER BY trashedAtMillis DESC")
    fun observeActiveTrash(): Flow<List<TrashItemEntity>>

    @Query("SELECT * FROM trash_items WHERE state = 'DELETED' ORDER BY trashedAtMillis DESC")
    suspend fun getActiveTrash(): List<TrashItemEntity>

    @Query("SELECT * FROM trash_items")
    suspend fun getAllJournalEntries(): List<TrashItemEntity>

    @Query("SELECT * FROM trash_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TrashItemEntity?

    @Query("SELECT * FROM trash_items WHERE state = 'DELETED' AND expiresAtMillis <= :nowMillis")
    suspend fun getExpired(nowMillis: Long): List<TrashItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TrashItemEntity)

    @Query("UPDATE trash_items SET state = :state WHERE id = :id")
    suspend fun updateState(id: String, state: String)

    @Query("UPDATE trash_items SET state = 'DELETED', trashedAtMillis = :trashedAt, expiresAtMillis = :expiresAt WHERE id = :id")
    suspend fun markDeleted(id: String, trashedAt: Long, expiresAt: Long)

    @Query("DELETE FROM trash_items WHERE id = :id")
    suspend fun deleteById(id: String)
}

// Locked albums inside the private Vault (Phase 4).
@Entity(tableName = "vault_albums")
data class VaultAlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMillis: Long
)

// Recovery journal and index for encrypted files stored inside the Vault.
// States:
// - COPYING: encryption started (not verified yet).
// - VERIFIED: encrypted copy written, flushed, and SHA-256 verified before removing original.
// - LOCKED: original removed after user approval; file lives safely encrypted in Vault.
// - RESTORING: decrypting back to Photos and verifying before removing Vault copy.
@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey val id: String,
    val vaultAlbumId: Long? = null,
    val originalMediaId: Long,
    val originalUri: String,
    val encryptedFilePath: String,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val dateMillis: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMillis: Long,
    val relativePath: String,
    val plainSha256: String,
    val state: String,
    val addedAtMillis: Long
) {
    companion object {
        const val STATE_COPYING = "COPYING"
        const val STATE_VERIFIED = "VERIFIED"
        const val STATE_LOCKED = "LOCKED"
        const val STATE_RESTORING = "RESTORING"
    }
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_albums ORDER BY createdAtMillis ASC")
    fun observeVaultAlbums(): Flow<List<VaultAlbumEntity>>

    @Query("SELECT * FROM vault_albums ORDER BY createdAtMillis ASC")
    suspend fun getVaultAlbums(): List<VaultAlbumEntity>

    @Insert
    suspend fun insertVaultAlbum(album: VaultAlbumEntity): Long

    @Query("DELETE FROM vault_albums WHERE id = :albumId")
    suspend fun deleteVaultAlbum(albumId: Long)

    @Query("UPDATE vault_items SET vaultAlbumId = NULL WHERE vaultAlbumId = :albumId")
    suspend fun clearAlbumFromItems(albumId: Long)

    @Query("SELECT * FROM vault_items WHERE state = 'LOCKED' ORDER BY addedAtMillis DESC")
    fun observeLockedItems(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items WHERE state = 'LOCKED' ORDER BY addedAtMillis DESC")
    suspend fun getLockedItems(): List<VaultItemEntity>

    @Query("SELECT * FROM vault_items")
    suspend fun getAllJournalEntries(): List<VaultItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: VaultItemEntity)

    @Query("UPDATE vault_items SET state = :state WHERE id = :id")
    suspend fun updateState(id: String, state: String)

    @Query("UPDATE vault_items SET vaultAlbumId = :albumId WHERE id = :id")
    suspend fun assignToAlbum(id: String, albumId: Long?)

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteById(id: String)
}

