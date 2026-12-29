package com.symbiux.memory.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File

// Memory's encrypted Room database (SQLCipher AES-256).
// Schema is exported to app/schemas/ so every version needs a tested migration.
// Never add fallbackToDestructiveMigration().
@Database(
    entities = [
        AppPreferenceEntity::class,
        DbCheckEntryEntity::class,
        FavouriteEntity::class,
        AlbumEntity::class,
        AlbumMediaEntity::class,
        MediaPlaceEntity::class,
        TrashItemEntity::class,
        VaultAlbumEntity::class,
        VaultItemEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class MemoryDatabase : RoomDatabase() {
    abstract fun coreDao(): MemoryCoreDao
    abstract fun favouriteDao(): FavouriteDao
    abstract fun albumDao(): AlbumDao
    abstract fun mediaPlaceDao(): MediaPlaceDao
    abstract fun trashDao(): TrashDao
    abstract fun vaultDao(): VaultDao

    companion object {
        const val DATABASE_NAME = "memory_encrypted.db"

        // Migration 1 -> 2: add the favourites table without touching existing preferences or notes.
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `favourites` (
                        `mediaId` INTEGER NOT NULL,
                        `contentUri` TEXT NOT NULL,
                        `addedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaId`)
                    )
                    """.trimIndent()
                )
            }
        }

        // Migration 2 -> 3: add custom albums, album links, offline places cache, and 60-day Trash journal.
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_albums` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `album_media` (
                        `albumId` INTEGER NOT NULL,
                        `mediaId` INTEGER NOT NULL,
                        `contentUri` TEXT NOT NULL,
                        `addedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`albumId`, `mediaId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_album_media_albumId` ON `album_media` (`albumId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_album_media_mediaId` ON `album_media` (`mediaId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_places` (
                        `mediaId` INTEGER NOT NULL,
                        `cityName` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trash_items` (
                        `id` TEXT NOT NULL,
                        `originalMediaId` INTEGER NOT NULL,
                        `originalUri` TEXT NOT NULL,
                        `privateFilePath` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `isVideo` INTEGER NOT NULL,
                        `dateMillis` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `durationMillis` INTEGER NOT NULL,
                        `relativePath` TEXT NOT NULL,
                        `sha256` TEXT NOT NULL,
                        `state` TEXT NOT NULL,
                        `trashedAtMillis` INTEGER NOT NULL,
                        `expiresAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        // Migration 3 -> 4: add encrypted Vault albums and items journal tables.
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vault_albums` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vault_items` (
                        `id` TEXT NOT NULL,
                        `vaultAlbumId` INTEGER,
                        `originalMediaId` INTEGER NOT NULL,
                        `originalUri` TEXT NOT NULL,
                        `encryptedFilePath` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `isVideo` INTEGER NOT NULL,
                        `dateMillis` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `durationMillis` INTEGER NOT NULL,
                        `relativePath` TEXT NOT NULL,
                        `plainSha256` TEXT NOT NULL,
                        `state` TEXT NOT NULL,
                        `addedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var nativeLoaded = false

        // Load SQLCipher native library once before opening any encrypted database.
        fun ensureSqlCipherLoaded() {
            if (!nativeLoaded) {
                synchronized(this) {
                    if (!nativeLoaded) {
                        System.loadLibrary("sqlcipher")
                        nativeLoaded = true
                    }
                }
            }
        }

        fun databaseFile(context: Context): File = context.getDatabasePath(DATABASE_NAME)

        fun buildEncrypted(context: Context, keyBytes: ByteArray): MemoryDatabase {
            ensureSqlCipherLoaded()
            // Pass a private copy so caller can wipe its own array immediately if desired.
            val factory = SupportOpenHelperFactory(keyBytes.copyOf())
            return Room.databaseBuilder(
                context.applicationContext,
                MemoryDatabase::class.java,
                DATABASE_NAME
            )
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
        }
    }
}
