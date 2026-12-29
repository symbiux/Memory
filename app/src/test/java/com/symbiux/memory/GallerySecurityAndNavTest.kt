package com.symbiux.memory

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.symbiux.memory.data.MemoryRepository
import com.symbiux.memory.data.db.MemoryDatabase
import com.symbiux.memory.data.media.GalleryRow
import com.symbiux.memory.data.media.MediaDateGrouper
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.security.AppLockKeyManager
import com.symbiux.memory.data.security.BiometricAvailability
import com.symbiux.memory.data.vault.VaultKeyManager
import com.symbiux.memory.data.vault.VaultManager
import com.symbiux.memory.ui.components.buildDateScrollMarkers
import com.symbiux.memory.ui.screens.AppSettingsScreen
import com.symbiux.memory.ui.screens.FingerprintSettingsScreen
import com.symbiux.memory.ui.screens.MediaViewerScreen
import com.symbiux.memory.ui.screens.SecuritySettingsScreen
import com.symbiux.memory.ui.screens.VaultSettingsScreen
import com.symbiux.memory.ui.theme.MemoryTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GallerySecurityAndNavTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun mediaItem(id: Long, name: String, dateMillis: Long) = MediaItem(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = name,
        mimeType = "image/jpeg",
        isVideo = false,
        dateMillis = dateMillis,
        sizeBytes = 2048L,
        width = 1080,
        height = 1920,
        durationMillis = 0L,
        relativePath = "DCIM/Camera",
        folderName = "Camera"
    )

    @Test
    fun `canonical sorting matches gallery grouping and tie breaks by descending id`() {
        val dec3 = LocalDate.of(2026, 12, 3).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val jan4 = LocalDate.of(2026, 1, 4).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        // Intentionally out-of-order input (simulating DATE_ADDED != DATE_TAKEN).
        val raw = listOf(
            mediaItem(10, "old.jpg", jan4),
            mediaItem(20, "new_low_id.jpg", dec3),
            mediaItem(30, "new_high_id.jpg", dec3)
        )

        val sorted = MediaDateGrouper.sortCanonical(raw)
        assertEquals(listOf(30L, 20L, 10L), sorted.map { it.id })

        val rows = MediaDateGrouper.groupByDayMonthYear(raw, zoneId = ZoneOffset.UTC)
        val itemRows = rows.filterIsInstance<GalleryRow.Item>()
        assertEquals(sorted.map { it.id }, itemRows.map { it.media.id })
        assertEquals(listOf(0, 1, 2), itemRows.map { it.globalIndex })
    }

    @Test
    fun `date scrollbar formats dates like 3-Dec-26 and 4-Jan-26 and builds markers`() {
        val dec3 = LocalDate.of(2026, 12, 3)
        val jan4 = LocalDate.of(2026, 1, 4)
        assertEquals("3-Dec-26", MediaDateGrouper.formatScrollbarDate(dec3))
        assertEquals("4-Jan-26", MediaDateGrouper.formatScrollbarDate(jan4))
        assertEquals("Unknown", MediaDateGrouper.formatScrollbarDate(null))

        val raw = listOf(
            mediaItem(1, "a.jpg", dec3.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()),
            mediaItem(2, "b.jpg", jan4.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        )
        val rows = MediaDateGrouper.groupByDayMonthYear(raw, zoneId = ZoneOffset.UTC)
        val markers = buildDateScrollMarkers(rows)
        assertEquals(2, markers.size)
        assertEquals("3-Dec-26", markers[0].label)
        assertEquals("4-Jan-26", markers[1].label)
        assertEquals(0, markers[0].rowIndex)
        assertEquals(2, markers[1].rowIndex)
    }

    @Test
    fun `media viewer opens exact item by initialMediaId and has no bottom thumbnail strip`() {
        val base = LocalDate.of(2026, 6, 10).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val items = listOf(
            mediaItem(101, "first.jpg", base + 3000),
            mediaItem(202, "second.jpg", base + 2000),
            mediaItem(303, "third.jpg", base + 1000)
        )
        var favItem: MediaItem? = null

        composeRule.setContent {
            MemoryTheme {
                MediaViewerScreen(
                    items = items,
                    initialIndex = 0, // Intentionally wrong index
                    initialMediaId = 303L, // Exact tapped item ID must win
                    sourceBounds = null,
                    favouriteIds = emptySet(),
                    onSetFavourite = { item, _ -> favItem = item },
                    onDeleteItem = {},
                    onShowMessage = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("viewer_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("viewer_thumbnail_strip").assertDoesNotExist()
        composeRule.onNodeWithTag("viewer_favourite_button").performClick()
        assertEquals(303L, favItem?.id)
    }

    @Test
    fun `vault and app lock remain completely independent across setup, changePin, and disable`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MemoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val vaultKm = VaultKeyManager(db.coreDao(), memoryKb = 4096, iterations = 1)
            val appLockKm = AppLockKeyManager(db.coreDao(), memoryKb = 4096, iterations = 1)

            // Setup both with different PINs.
            val vaultSetup = vaultKm.setupVault("111111")
            appLockKm.setupPin("222222")
            assertTrue(vaultKm.isConfigured())
            assertTrue(appLockKm.isEnabled())

            // Change Vault PIN: wrong current rejected, valid updates and preserves exact VMK.
            val badVaultChange = vaultKm.changePin("999999", "333333")
            assertTrue(badVaultChange is VaultKeyManager.ChangePinResult.WrongCurrentPin)
            val badVaultFormat = vaultKm.changePin("111111", "12a")
            assertTrue(badVaultFormat is VaultKeyManager.ChangePinResult.InvalidNewPin)
            val goodVaultChange = vaultKm.changePin("111111", "333333")
            assertTrue(goodVaultChange is VaultKeyManager.ChangePinResult.Success)
            assertArrayEquals(
                vaultSetup.masterKeyBytes,
                (goodVaultChange as VaultKeyManager.ChangePinResult.Success).masterKeyBytes
            )
            // Old Vault PIN no longer works, new Vault PIN works.
            assertTrue(vaultKm.unlockWithPin("111111") is VaultKeyManager.UnlockResult.WrongCredential)
            assertTrue(vaultKm.unlockWithPin("333333") is VaultKeyManager.UnlockResult.Success)

            // App Lock MUST be completely unaffected by Vault PIN change.
            assertTrue(appLockKm.verifyPin("222222").first is AppLockKeyManager.UnlockResult.Success)
            assertTrue(appLockKm.verifyPin("333333").first is AppLockKeyManager.UnlockResult.WrongCredential)

            // Change App Lock PIN and toggle auto-lock.
            val badAppChange = appLockKm.changePin("000000", "444444")
            assertTrue(badAppChange is AppLockKeyManager.ChangePinResult.WrongCurrentPin)
            assertTrue(appLockKm.changePin("222222", "444444") is AppLockKeyManager.ChangePinResult.Success)
            appLockKm.setAutoLockOnBackground(false)
            assertFalse(appLockKm.isAutoLockOnBackground())
            assertTrue(vaultKm.isAutoLockOnBackground()) // Vault flag untouched!

            // Disable App Lock with wrong PIN rejected, right PIN disables ONLY App Lock.
            assertTrue(appLockKm.disableWithPin("222222") is AppLockKeyManager.UnlockResult.WrongCredential)
            assertTrue(appLockKm.isEnabled())
            assertTrue(appLockKm.disableWithPin("444444") is AppLockKeyManager.UnlockResult.Success)
            assertFalse(appLockKm.isEnabled())

            // Vault MUST remain configured and unlockable with its own PIN.
            assertTrue(vaultKm.isConfigured())
            assertTrue(vaultKm.unlockWithPin("333333") is VaultKeyManager.UnlockResult.Success)
        } finally {
            db.close()
        }
    }

    @Test
    fun `backup safe pref keys exclude all app lock and vault security keys`() {
        val safe = MemoryRepository.BACKUP_SAFE_PREF_KEYS
        assertTrue(safe.none { it.startsWith("app_lock_") })
        assertTrue(safe.none { it.startsWith("vault_") })
    }

    @Test
    fun `vault clearPreviewCache wipes preview files and stray restore temps`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MemoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val vaultDir = File(context.cacheDir, "vault_sec_test").apply {
            deleteRecursively()
            mkdirs()
        }
        try {
            val previewDir = File(context.cacheDir, "vault_view").apply { mkdirs() }
            val leakedPreview = File(previewDir, "123.jpg").apply { writeBytes(ByteArray(8192) { 0x42 }) }
            val strayRestore = File(context.cacheDir, "vault_restore_999.tmp").apply { writeText("secret") }
            assertTrue(leakedPreview.exists())
            assertTrue(strayRestore.exists())

            val manager = VaultManager(context, db.vaultDao(), vaultDir)
            manager.clearPreviewCache()

            assertFalse(leakedPreview.exists())
            assertFalse(strayRestore.exists())
        } finally {
            vaultDir.deleteRecursively()
            db.close()
        }
    }

    @Test
    fun `nested settings and vault settings invoke back callbacks cleanly`() {
        var backCount = 0
        var securityOpened = false
        var fingerprintOpened = false

        composeRule.setContent {
            MemoryTheme {
                AppSettingsScreen(
                    appLockEnabled = true,
                    onOpenSecurity = { securityOpened = true },
                    onOpenEncryption = {},
                    onOpenBackup = {},
                    onOpenPermissions = {},
                    onBack = { backCount++ }
                )
            }
        }
        composeRule.onNodeWithTag("screen_app_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("app_settings_security_row").performClick()
        assertTrue(securityOpened)
        composeRule.onNodeWithTag("app_settings_back").performClick()
        assertEquals(1, backCount)
    }

    @Test
    fun `security and fingerprint settings expose independent controls and back`() {
        var fpOpened = false
        var secBack = false

        composeRule.setContent {
            MemoryTheme {
                SecuritySettingsScreen(
                    appLockEnabled = true,
                    appLockFingerprintEnabled = false,
                    autoLockOnBackground = true,
                    onEnableAppLock = {},
                    onDisableAppLock = { _, _ -> },
                    onChangeAppLockPin = { _, _, _ -> },
                    onToggleAutoLock = {},
                    onLockAppNow = {},
                    onOpenFingerprintSettings = { fpOpened = true },
                    onBack = { secBack = true }
                )
            }
        }
        composeRule.onNodeWithTag("screen_security_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("security_fingerprint_row").performClick()
        assertTrue(fpOpened)
        composeRule.onNodeWithTag("security_settings_back").performClick()
        assertTrue(secBack)
    }

    @Test
    fun `fingerprint settings screen renders control and invokes back`() {
        var fpBack = false

        composeRule.setContent {
            MemoryTheme {
                FingerprintSettingsScreen(
                    appLockEnabled = true,
                    fingerprintEnabled = false,
                    availability = BiometricAvailability.AVAILABLE,
                    isBusy = false,
                    onToggleFingerprint = {},
                    onBack = { fpBack = true }
                )
            }
        }
        composeRule.onNodeWithTag("screen_fingerprint_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("app_lock_fp_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("fingerprint_settings_back").performClick()
        assertTrue(fpBack)
    }

    @Test
    fun `vault settings screen renders all required security controls`() {
        var lockedImmediately = false
        var vaultSettingsBack = false

        composeRule.setContent {
            MemoryTheme {
                VaultSettingsScreen(
                    fingerprintEnabled = false,
                    autoLockOnBackground = true,
                    isBusy = false,
                    onToggleFingerprint = {},
                    onToggleAutoLock = {},
                    onChangePin = { _, _, _ -> },
                    onLockImmediately = { lockedImmediately = true },
                    onBack = { vaultSettingsBack = true }
                )
            }
        }
        composeRule.onNodeWithTag("screen_vault_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_change_pin_row").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_fingerprint_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_auto_lock_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_lock_immediately_button").performClick()
        assertTrue(lockedImmediately)
        composeRule.onNodeWithTag("vault_settings_back").performClick()
        assertTrue(vaultSettingsBack)
    }
}
