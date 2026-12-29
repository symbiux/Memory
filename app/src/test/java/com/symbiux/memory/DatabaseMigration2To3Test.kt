package com.symbiux.memory

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.symbiux.memory.data.db.AlbumEntity
import com.symbiux.memory.data.db.AlbumMediaEntity
import com.symbiux.memory.data.db.MediaPlaceEntity
import com.symbiux.memory.data.db.MemoryDatabase
import com.symbiux.memory.data.db.TrashItemEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Verifies that upgrading MemoryDatabase from version 2 to version 3
// keeps all preferences, notes, and favourites intact while adding Phase 2 tables.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseMigration2To3Test {

    @Test
    fun `migration 2 to 3 preserves existing data and enables albums, places, and trash`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_2_to_3_test.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        // Create a real v2 SQLite database with sample user data.
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { v2Db ->
            v2Db.execSQL(
                "CREATE TABLE `app_preferences` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, `updatedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`key`))"
            )
            v2Db.execSQL(
                "CREATE TABLE `db_check_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `label` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)"
            )
            v2Db.execSQL(
                "CREATE TABLE `favourites` (`mediaId` INTEGER NOT NULL, `contentUri` TEXT NOT NULL, `addedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`mediaId`))"
            )
            v2Db.execSQL("INSERT INTO `app_preferences` VALUES ('accent_option', 'green', 1000)")
            v2Db.execSQL("INSERT INTO `db_check_entries` VALUES (1, 'keep_me', 1000)")
            v2Db.execSQL("INSERT INTO `favourites` VALUES (77, 'content://media/external/images/media/77', 1000)")
            v2Db.version = 2
        }

        // Open through Room v4 using the full non-destructive migration chain.
        val migrated = Room.databaseBuilder(context, MemoryDatabase::class.java, dbName)
            .addMigrations(
                MemoryDatabase.MIGRATION_1_2,
                MemoryDatabase.MIGRATION_2_3,
                MemoryDatabase.MIGRATION_3_4
            )
            .allowMainThreadQueries()
            .build()

        try {
            assertEquals("green", migrated.coreDao().getPreference("accent_option"))
            assertEquals(1, migrated.coreDao().observeCheckCount().first())
            assertEquals(listOf(77L), migrated.favouriteDao().observeFavouriteIds().first())

            // Insert into all 4 new Phase 2 tables.
            val albumId = migrated.albumDao().insertAlbum(
                AlbumEntity(name = "Trips", sortOrder = 0, createdAtMillis = 2000)
            )
            migrated.albumDao().insertAlbumMedia(
                listOf(AlbumMediaEntity(albumId = albumId, mediaId = 77L, contentUri = "content://media/77", addedAtMillis = 2000))
            )
            migrated.mediaPlaceDao().upsertPlaces(
                listOf(MediaPlaceEntity(mediaId = 77L, cityName = "Pune", updatedAtMillis = 2000))
            )
            migrated.trashDao().upsert(
                TrashItemEntity(
                    id = "t1",
                    originalMediaId = 88L,
                    originalUri = "content://media/88",
                    privateFilePath = "/tmp/t1.bin",
                    displayName = "sample.jpg",
                    mimeType = "image/jpeg",
                    isVideo = false,
                    dateMillis = 1500L,
                    sizeBytes = 1024L,
                    width = 100,
                    height = 100,
                    durationMillis = 0L,
                    relativePath = "DCIM/Camera",
                    sha256 = "abc",
                    state = TrashItemEntity.STATE_DELETED,
                    trashedAtMillis = 2000L,
                    expiresAtMillis = 9000L
                )
            )

            assertEquals("Trips", migrated.albumDao().getAlbums().first().name)
            assertEquals(listOf(77L), migrated.albumDao().observeMediaIdsInAlbum(albumId).first())
            assertEquals("Pune", migrated.mediaPlaceDao().observeAllPlaces().first().first().cityName)
            assertTrue(migrated.trashDao().getActiveTrash().any { it.id == "t1" })
        } finally {
            migrated.close()
            dbFile.delete()
        }
    }
}
