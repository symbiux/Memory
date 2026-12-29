package com.symbiux.memory

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.symbiux.memory.data.MemoryRepository
import com.symbiux.memory.data.db.MemoryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Verifies that upgrading from Phase 0 schema v1 to Phase 1 schema v2 preserves all data
// and cleanly adds the favourites table without destructive migration.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseMigration1To2Test {

    @Test
    fun `migration 1 to 2 keeps existing preferences and adds favourites table`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v1_v2.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        // Create a real version-1 database matching app/schemas/.../1.json.
        val rawV1 = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawV1.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `app_preferences` (
                `key` TEXT NOT NULL,
                `value` TEXT NOT NULL,
                `updatedAtMillis` INTEGER NOT NULL,
                PRIMARY KEY(`key`)
            )
            """.trimIndent()
        )
        rawV1.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `db_check_entries` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `label` TEXT NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawV1.execSQL(
            "INSERT INTO `app_preferences` (`key`, `value`, `updatedAtMillis`) VALUES ('theme_mode', 'dark', 1234)"
        )
        rawV1.execSQL(
            "INSERT INTO `app_preferences` (`key`, `value`, `updatedAtMillis`) VALUES ('phase0_test_note', 'keep me', 1234)"
        )
        rawV1.execSQL(
            "INSERT INTO `db_check_entries` (`label`, `createdAtMillis`) VALUES ('note_saved', 1234)"
        )
        rawV1.version = 1
        rawV1.close()

        // Open with Room v4 using the full non-destructive migration chain.
        val migrated = Room.databaseBuilder(context, MemoryDatabase::class.java, dbName)
            .addMigrations(
                MemoryDatabase.MIGRATION_1_2,
                MemoryDatabase.MIGRATION_2_3,
                MemoryDatabase.MIGRATION_3_4
            )
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MemoryRepository(migrated.coreDao(), migrated.favouriteDao())
            assertEquals("dark", migrated.coreDao().getPreference(MemoryRepository.KEY_THEME_MODE))
            assertEquals("keep me", repo.testNote.first())
            assertEquals(1, repo.checkEntryCount.first())
            assertTrue(repo.favouriteIds.first().isEmpty())

            repo.setFavourite(77L, "content://media/external/images/media/77", true)
            assertEquals(setOf(77L), repo.favouriteIds.first())
        } finally {
            migrated.close()
            dbFile.delete()
        }
    }
}
