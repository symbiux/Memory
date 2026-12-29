package com.symbiux.memory

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.symbiux.memory.data.db.MemoryDatabase
import com.symbiux.memory.data.db.VaultAlbumEntity
import com.symbiux.memory.data.db.VaultItemEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Verifies that upgrading MemoryDatabase from version 3 to version 4
// preserves all existing tables and adds vault_albums + vault_items safely.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseMigration3To4Test {

    @Test
    fun `migration 3 to 4 preserves existing data and enables vault tables`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_3_to_4_test.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { v3Db ->
            v3Db.execSQL(
                "CREATE TABLE `app_preferences` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, `updatedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`key`))"
            )
            v3Db.execSQL(
                "CREATE TABLE `db_check_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `label` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)"
            )
            v3Db.execSQL(
                "CREATE TABLE `favourites` (`mediaId` INTEGER NOT NULL, `contentUri` TEXT NOT NULL, `addedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`mediaId`))"
            )
            v3Db.execSQL(
                "CREATE TABLE `custom_albums` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL)"
            )
            v3Db.execSQL(
                "CREATE TABLE `album_media` (`albumId` INTEGER NOT NULL, `mediaId` INTEGER NOT NULL, `contentUri` TEXT NOT NULL, `addedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`albumId`, `mediaId`))"
            )
            v3Db.execSQL("CREATE INDEX `index_album_media_albumId` ON `album_media` (`albumId`)")
            v3Db.execSQL("CREATE INDEX `index_album_media_mediaId` ON `album_media` (`mediaId`)")
            v3Db.execSQL(
                "CREATE TABLE `media_places` (`mediaId` INTEGER NOT NULL, `cityName` TEXT NOT NULL, `updatedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`mediaId`))"
            )
            v3Db.execSQL(
                "CREATE TABLE `trash_items` (`id` TEXT NOT NULL, `originalMediaId` INTEGER NOT NULL, `originalUri` TEXT NOT NULL, `privateFilePath` TEXT NOT NULL, `displayName` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `isVideo` INTEGER NOT NULL, `dateMillis` INTEGER NOT NULL, `sizeBytes` INTEGER NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, `durationMillis` INTEGER NOT NULL, `relativePath` TEXT NOT NULL, `sha256` TEXT NOT NULL, `state` TEXT NOT NULL, `trashedAtMillis` INTEGER NOT NULL, `expiresAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            v3Db.execSQL("INSERT INTO `app_preferences` VALUES ('theme_mode', 'dark', 1000)")
            v3Db.execSQL("INSERT INTO `custom_albums` VALUES (1, 'Family', 0, 1000)")
            v3Db.execSQL("INSERT INTO `media_places` VALUES (42, 'Jaipur', 1000)")
            v3Db.version = 3
        }

        val migrated = Room.databaseBuilder(context, MemoryDatabase::class.java, dbName)
            .addMigrations(
                MemoryDatabase.MIGRATION_1_2,
                MemoryDatabase.MIGRATION_2_3,
                MemoryDatabase.MIGRATION_3_4
            )
            .allowMainThreadQueries()
            .build()

        try {
            assertEquals("dark", migrated.coreDao().getPreference("theme_mode"))
            assertEquals("Family", migrated.albumDao().getAlbums().first().name)
            assertEquals("Jaipur", migrated.mediaPlaceDao().observeAllPlaces().first().first().cityName)

            val vaultAlbumId = migrated.vaultDao().insertVaultAlbum(
                VaultAlbumEntity(name = "Private trips", createdAtMillis = 2000L)
            )
            migrated.vaultDao().upsertItem(
                VaultItemEntity(
                    id = "v1",
                    vaultAlbumId = vaultAlbumId,
                    originalMediaId = 99L,
                    originalUri = "content://media/99",
                    encryptedFilePath = "/tmp/v1.menc",
                    displayName = "secret.jpg",
                    mimeType = "image/jpeg",
                    isVideo = false,
                    dateMillis = 1500L,
                    sizeBytes = 512L,
                    width = 100,
                    height = 100,
                    durationMillis = 0L,
                    relativePath = "DCIM/Camera",
                    plainSha256 = "deadbeef",
                    state = VaultItemEntity.STATE_LOCKED,
                    addedAtMillis = 2000L
                )
            )

            assertEquals("Private trips", migrated.vaultDao().observeVaultAlbums().first().first().name)
            assertTrue(migrated.vaultDao().getLockedItems().any { it.id == "v1" && it.vaultAlbumId == vaultAlbumId })
        } finally {
            migrated.close()
            dbFile.delete()
        }
    }
}
