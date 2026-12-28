package com.symbiux.memory

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.BuildConfig
import com.example.R
import com.symbiux.memory.data.LicenceLoader
import com.symbiux.memory.data.MemoryRepository
import com.symbiux.memory.data.db.MemoryDatabase
import com.symbiux.memory.ui.theme.AccentOption
import com.symbiux.memory.ui.theme.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MemoryPhase0RobolectricTest {

    @Test
    fun `app identity and backup disabled flag are configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Memory", context.getString(R.string.app_name))
        assertEquals("com.symbiux.memory", BuildConfig.APPLICATION_ID)
        val allowBackup = (context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) != 0
        assertEquals("allowBackup must be false", false, allowBackup)
    }

    @Test
    fun `offline licences asset loads and lists Memory under Apache 2_0`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val result = LicenceLoader.load(context)
        assertTrue("Expected licences.json to load: ${result.exceptionOrNull()}", result.isSuccess)
        val entries = result.getOrThrow()
        assertTrue(entries.isNotEmpty())
        val memory = entries.firstOrNull { it.name == "Memory" }
        assertEquals("Apache License 2.0", memory?.licence)
    }

    @Test
    fun `room repository persists theme, accent, and check note`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MemoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MemoryRepository(db.coreDao(), db.favouriteDao())
            assertEquals(ThemeMode.SYSTEM, repo.getThemeMode())
            assertEquals(AccentOption.COBALT, repo.getAccentOption())

            repo.setThemeMode(ThemeMode.DARK)
            repo.setAccentOption(AccentOption.GREEN)
            repo.saveTestNote("hello memory")
            repo.setOnboardingStep(1)
            repo.setFavourite(42L, "content://media/external/images/media/42", true)

            assertEquals(ThemeMode.DARK, repo.themeMode.first())
            assertEquals(AccentOption.GREEN, repo.accentOption.first())
            assertEquals("hello memory", repo.testNote.first())
            assertEquals(1, repo.checkEntryCount.first())
            assertEquals(1, repo.onboardingStep.first())
            assertEquals(false, repo.onboardingCompleted.first())
            assertEquals(setOf(42L), repo.favouriteIds.first())

            repo.completeOnboarding()
            assertEquals(true, repo.onboardingCompleted.first())
        } finally {
            db.close()
        }
    }
}
