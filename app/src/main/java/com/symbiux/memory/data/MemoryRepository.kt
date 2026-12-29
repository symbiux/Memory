package com.symbiux.memory.data

import com.symbiux.memory.data.db.AlbumDao
import com.symbiux.memory.data.db.AlbumEntity
import com.symbiux.memory.data.db.AlbumMediaEntity
import com.symbiux.memory.data.db.AppPreferenceEntity
import com.symbiux.memory.data.db.DbCheckEntryEntity
import com.symbiux.memory.data.db.FavouriteDao
import com.symbiux.memory.data.db.FavouriteEntity
import com.symbiux.memory.data.db.MediaPlaceDao
import com.symbiux.memory.data.db.MediaPlaceEntity
import com.symbiux.memory.data.db.MemoryCoreDao
import com.symbiux.memory.data.db.TrashDao
import com.symbiux.memory.data.db.TrashItemEntity
import com.symbiux.memory.data.db.VaultAlbumEntity
import com.symbiux.memory.data.db.VaultDao
import com.symbiux.memory.data.db.VaultItemEntity
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.settings.AppIconOption
import com.symbiux.memory.data.share.ShareReceiveFolder
import com.symbiux.memory.ui.theme.AccentOption
import com.symbiux.memory.ui.theme.CustomizeSettings
import com.symbiux.memory.ui.theme.GridDensity
import com.symbiux.memory.ui.theme.MediaSortOrder
import com.symbiux.memory.ui.theme.ThemeMode
import com.symbiux.memory.ui.theme.TileAspect
import com.symbiux.memory.ui.theme.TileCornerStyle
import com.symbiux.memory.ui.theme.TileSpacing
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

// Encryption preferences: only items explicitly moved into the Vault are encrypted.
// Regular gallery folders (Camera, WhatsApp, Downloads, etc.) are never encrypted.
data class EncryptionSettings(
    val autoEncryptNewItems: Boolean = false,
    val encryptCamera: Boolean = false,
    val encryptWhatsApp: Boolean = false,
    val encryptDownloads: Boolean = false,
    val removeOriginalsAfterBackup: Boolean = false
)

// Keeps all reads and writes behind a clean repository so screens never touch Room directly.
class MemoryRepository(
    private val dao: MemoryCoreDao,
    private val favouriteDao: FavouriteDao,
    private val albumDao: AlbumDao? = null,
    private val mediaPlaceDao: MediaPlaceDao? = null,
    val trashDao: TrashDao? = null,
    val vaultDao: VaultDao? = null
) {
    val themeMode: Flow<ThemeMode> = dao.observePreference(KEY_THEME_MODE).map { ThemeMode.fromKey(it) }
    val accentOption: Flow<AccentOption> = dao.observePreference(KEY_ACCENT).map { AccentOption.fromKey(it) }
    val photosPerRow: Flow<Int> = dao.observePreference(KEY_PHOTOS_PER_ROW)
        .map { it?.toIntOrNull()?.let { raw -> GridDensity.normalizeColumns(raw) } ?: 3 }
    val isMonthView: Flow<Boolean> = dao.observePreference(KEY_GRID_MONTH_VIEW)
        .map { it == "true" }
    val cornerStyle: Flow<TileCornerStyle> = dao.observePreference(KEY_CORNER_STYLE)
        .map { TileCornerStyle.fromKey(it) }
    val showPlaceNames: Flow<Boolean> = dao.observePreference(KEY_SHOW_PLACE_NAMES)
        .map { it != "false" }
    val showVideoLength: Flow<Boolean> = dao.observePreference(KEY_SHOW_VIDEO_LENGTH)
        .map { it != "false" }

    val amoledBlack: Flow<Boolean> = dao.observePreference(KEY_AMOLED_BLACK)
        .map { it == "true" }
    val tileSpacing: Flow<TileSpacing> = dao.observePreference(KEY_TILE_SPACING)
        .map { TileSpacing.fromKey(it) }
    val tileAspect: Flow<TileAspect> = dao.observePreference(KEY_TILE_ASPECT)
        .map { TileAspect.fromKey(it) }
    val sortOrder: Flow<MediaSortOrder> = dao.observePreference(KEY_SORT_ORDER)
        .map { MediaSortOrder.fromKey(it) }
    val showFilenames: Flow<Boolean> = dao.observePreference(KEY_SHOW_FILENAMES)
        .map { it == "true" }
    val showFavouriteBadge: Flow<Boolean> = dao.observePreference(KEY_SHOW_FAVOURITE_BADGE)
        .map { it != "false" }
    val showItemCounts: Flow<Boolean> = dao.observePreference(KEY_SHOW_ITEM_COUNTS)
        .map { it != "false" }
    val slideshowIntervalSec: Flow<Int> = dao.observePreference(KEY_SLIDESHOW_INTERVAL_SEC)
        .map { raw -> raw?.toIntOrNull()?.takeIf { it in SUPPORTED_SLIDESHOW_SECONDS } ?: 3 }
    val slideshowLoop: Flow<Boolean> = dao.observePreference(KEY_SLIDESHOW_LOOP)
        .map { it != "false" }
    val shareSaveFolder: Flow<String> = dao.observePreference(KEY_SHARE_SAVE_FOLDER)
        .map { ShareReceiveFolder.normalize(it) }

    val customizeSettings: Flow<CustomizeSettings> = combine(
        themeMode,
        accentOption,
        photosPerRow,
        cornerStyle,
        showPlaceNames
    ) { theme, accent, cols, corners, showPlaces ->
        CustomizeSettings(
            themeMode = theme,
            accentOption = accent,
            photosPerRow = cols,
            cornerStyle = corners,
            showPlaceNames = showPlaces
        )
    }.combine(showVideoLength) { partial, showLength ->
        partial.copy(showVideoLength = showLength)
    }.combine(isMonthView) { partial, monthView ->
        partial.copy(isMonthView = monthView)
    }.combine(amoledBlack) { partial, amoled ->
        partial.copy(amoledBlack = amoled)
    }.combine(tileSpacing) { partial, spacing ->
        partial.copy(tileSpacing = spacing)
    }.combine(tileAspect) { partial, aspect ->
        partial.copy(tileAspect = aspect)
    }.combine(sortOrder) { partial, order ->
        partial.copy(sortOrder = order)
    }.combine(showFilenames) { partial, names ->
        partial.copy(showFilenames = names)
    }.combine(showFavouriteBadge) { partial, favBadge ->
        partial.copy(showFavouriteBadge = favBadge)
    }.combine(showItemCounts) { partial, counts ->
        partial.copy(showItemCounts = counts)
    }.combine(slideshowIntervalSec) { partial, interval ->
        partial.copy(slideshowIntervalSec = interval)
    }.combine(slideshowLoop) { partial, loop ->
        partial.copy(slideshowLoop = loop)
    }

    val testNote: Flow<String> = dao.observePreference(KEY_TEST_NOTE).map { it.orEmpty() }
    val checkEntryCount: Flow<Int> = dao.observeCheckCount()

    // First-time guide persistence so closing midway resumes at the same step
    // and completing the current guide version keeps it hidden across restarts.
    val onboardingCompleted: Flow<Boolean> = combine(
        dao.observePreference(KEY_ONBOARDING_COMPLETED),
        dao.observePreference(KEY_ONBOARDING_VERSION)
    ) { completed, versionStr ->
        val version = versionStr?.toIntOrNull() ?: 0
        completed == "true" && version >= CURRENT_GUIDE_VERSION
    }
    val onboardingStep: Flow<Int> = combine(
        dao.observePreference(KEY_ONBOARDING_COMPLETED),
        dao.observePreference(KEY_ONBOARDING_VERSION),
        dao.observePreference(KEY_ONBOARDING_STEP)
    ) { completed, versionStr, stepStr ->
        val version = versionStr?.toIntOrNull() ?: 0
        val savedStep = stepStr?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        // Existing users upgrading from the old 2-step guide start directly at the new Vault steps.
        if (completed == "true" && version < CURRENT_GUIDE_VERSION && savedStep < 2) {
            2
        } else {
            savedStep
        }
    }

    // Set of MediaStore IDs marked as favourites in Memory's own encrypted database.
    val favouriteIds: Flow<Set<Long>> = favouriteDao.observeFavouriteIds().map { it.toSet() }

    // Custom albums and their item mappings.
    val customAlbums: Flow<List<AlbumEntity>> = albumDao?.observeAlbums() ?: kotlinx.coroutines.flow.flowOf(emptyList())
    val albumMediaLinks: Flow<List<AlbumMediaEntity>> = albumDao?.observeAllAlbumMedia() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    // Offline place names resolved from photo GPS EXIF tags.
    val placeNamesByMediaId: Flow<Map<Long, String>> = mediaPlaceDao?.observeAllPlaces()
        ?.map { list -> list.associate { it.mediaId to it.cityName } }
        ?: kotlinx.coroutines.flow.flowOf(emptyMap())

    // Items resting safely in Memory's 60-day Trash.
    val activeTrashItems: Flow<List<TrashItemEntity>> = trashDao?.observeActiveTrash()
        ?: kotlinx.coroutines.flow.flowOf(emptyList())

    // Private Vault albums and locked items.
    val vaultAlbums: Flow<List<VaultAlbumEntity>> = vaultDao?.observeVaultAlbums()
        ?: kotlinx.coroutines.flow.flowOf(emptyList())
    val vaultLockedItems: Flow<List<VaultItemEntity>> = vaultDao?.observeLockedItems()
        ?: kotlinx.coroutines.flow.flowOf(emptyList())

    // Vault-only encryption policy: regular gallery folders are never auto-encrypted.
    val autoEncryptNewItems: Flow<Boolean> = kotlinx.coroutines.flow.flowOf(false)
    val encryptCamera: Flow<Boolean> = kotlinx.coroutines.flow.flowOf(false)
    val encryptWhatsApp: Flow<Boolean> = kotlinx.coroutines.flow.flowOf(false)
    val encryptDownloads: Flow<Boolean> = kotlinx.coroutines.flow.flowOf(false)
    val removeOriginalsAfterBackup: Flow<Boolean> = dao.observePreference(KEY_REMOVE_ORIGINALS_AFTER_BACKUP)
        .map { it == "true" }

    val encryptionSettings: Flow<EncryptionSettings> = combine(
        autoEncryptNewItems,
        encryptCamera,
        encryptWhatsApp,
        encryptDownloads,
        removeOriginalsAfterBackup
    ) { autoNew, camera, whatsapp, downloads, removeAfter ->
        EncryptionSettings(
            autoEncryptNewItems = autoNew,
            encryptCamera = camera,
            encryptWhatsApp = whatsapp,
            encryptDownloads = downloads,
            removeOriginalsAfterBackup = removeAfter
        )
    }

    // Phase 5: Clean up & New photos preferences (stored in encrypted app_preferences, default safe OFF).
    val autoCleanExactCopies: Flow<Boolean> = dao.observePreference(KEY_AUTO_CLEAN_EXACT)
        .map { it == "true" }
    val dismissedEventFingerprints: Flow<Set<String>> = dao.observePreference(KEY_DISMISSED_EVENTS)
        .map { raw ->
            raw?.split("\n")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()
        }

    // Phase 7: App icon preference and last verified encrypted backup summary.
    val appIconOption: Flow<AppIconOption> = dao.observePreference(KEY_APP_ICON)
        .map { AppIconOption.fromKey(it) }
    val lastBackupMillis: Flow<Long> = dao.observePreference(KEY_LAST_BACKUP_AT)
        .map { it?.toLongOrNull() ?: 0L }
    val lastBackupCount: Flow<Int> = dao.observePreference(KEY_LAST_BACKUP_COUNT)
        .map { it?.toIntOrNull() ?: 0 }

    suspend fun getThemeMode(): ThemeMode = ThemeMode.fromKey(dao.getPreference(KEY_THEME_MODE))
    suspend fun getAccentOption(): AccentOption = AccentOption.fromKey(dao.getPreference(KEY_ACCENT))

    suspend fun setThemeMode(mode: ThemeMode) {
        dao.putPreference(AppPreferenceEntity(KEY_THEME_MODE, mode.storageKey, System.currentTimeMillis()))
    }

    suspend fun setAccentOption(accent: AccentOption) {
        dao.putPreference(AppPreferenceEntity(KEY_ACCENT, accent.storageKey, System.currentTimeMillis()))
    }

    suspend fun setPhotosPerRow(columns: Int) {
        val now = System.currentTimeMillis()
        dao.putPreference(AppPreferenceEntity(KEY_PHOTOS_PER_ROW, GridDensity.normalizeColumns(columns).toString(), now))
        dao.putPreference(AppPreferenceEntity(KEY_GRID_MONTH_VIEW, "false", now))
    }

    suspend fun setGridDensity(density: GridDensity) {
        val now = System.currentTimeMillis()
        if (density.isMonthView) {
            dao.putPreference(AppPreferenceEntity(KEY_GRID_MONTH_VIEW, "true", now))
        } else {
            dao.putPreference(AppPreferenceEntity(KEY_PHOTOS_PER_ROW, density.columns.toString(), now))
            dao.putPreference(AppPreferenceEntity(KEY_GRID_MONTH_VIEW, "false", now))
        }
    }

    suspend fun setCornerStyle(style: TileCornerStyle) {
        dao.putPreference(AppPreferenceEntity(KEY_CORNER_STYLE, style.storageKey, System.currentTimeMillis()))
    }

    suspend fun setShowPlaceNames(show: Boolean) {
        dao.putPreference(AppPreferenceEntity(KEY_SHOW_PLACE_NAMES, show.toString(), System.currentTimeMillis()))
    }

    suspend fun setShowVideoLength(show: Boolean) {
        dao.putPreference(AppPreferenceEntity(KEY_SHOW_VIDEO_LENGTH, show.toString(), System.currentTimeMillis()))
    }

    suspend fun setAmoledBlack(enabled: Boolean) {
        dao.putPreference(AppPreferenceEntity(KEY_AMOLED_BLACK, enabled.toString(), System.currentTimeMillis()))
    }

    suspend fun setTileSpacing(spacing: TileSpacing) {
        dao.putPreference(AppPreferenceEntity(KEY_TILE_SPACING, spacing.storageKey, System.currentTimeMillis()))
    }

    suspend fun setTileAspect(aspect: TileAspect) {
        dao.putPreference(AppPreferenceEntity(KEY_TILE_ASPECT, aspect.storageKey, System.currentTimeMillis()))
    }

    suspend fun setSortOrder(order: MediaSortOrder) {
        dao.putPreference(AppPreferenceEntity(KEY_SORT_ORDER, order.storageKey, System.currentTimeMillis()))
    }

    suspend fun setShowFilenames(show: Boolean) {
        dao.putPreference(AppPreferenceEntity(KEY_SHOW_FILENAMES, show.toString(), System.currentTimeMillis()))
    }

    suspend fun setShowFavouriteBadge(show: Boolean) {
        dao.putPreference(AppPreferenceEntity(KEY_SHOW_FAVOURITE_BADGE, show.toString(), System.currentTimeMillis()))
    }

    suspend fun setShowItemCounts(show: Boolean) {
        dao.putPreference(AppPreferenceEntity(KEY_SHOW_ITEM_COUNTS, show.toString(), System.currentTimeMillis()))
    }

    suspend fun setSlideshowIntervalSec(seconds: Int) {
        val safe = seconds.takeIf { it in SUPPORTED_SLIDESHOW_SECONDS } ?: 3
        dao.putPreference(AppPreferenceEntity(KEY_SLIDESHOW_INTERVAL_SEC, safe.toString(), System.currentTimeMillis()))
    }

    suspend fun setSlideshowLoop(loop: Boolean) {
        dao.putPreference(AppPreferenceEntity(KEY_SLIDESHOW_LOOP, loop.toString(), System.currentTimeMillis()))
    }

    suspend fun resetCustomizeSettings() {
        val now = System.currentTimeMillis()
        dao.putPreference(AppPreferenceEntity(KEY_THEME_MODE, ThemeMode.SYSTEM.storageKey, now))
        dao.putPreference(AppPreferenceEntity(KEY_AMOLED_BLACK, "false", now))
        dao.putPreference(AppPreferenceEntity(KEY_ACCENT, AccentOption.COBALT.storageKey, now))
        dao.putPreference(AppPreferenceEntity(KEY_PHOTOS_PER_ROW, "3", now))
        dao.putPreference(AppPreferenceEntity(KEY_GRID_MONTH_VIEW, "false", now))
        dao.putPreference(AppPreferenceEntity(KEY_CORNER_STYLE, TileCornerStyle.ROUND.storageKey, now))
        dao.putPreference(AppPreferenceEntity(KEY_TILE_SPACING, TileSpacing.NORMAL.storageKey, now))
        dao.putPreference(AppPreferenceEntity(KEY_TILE_ASPECT, TileAspect.SQUARE.storageKey, now))
        dao.putPreference(AppPreferenceEntity(KEY_SORT_ORDER, MediaSortOrder.NEWEST.storageKey, now))
        dao.putPreference(AppPreferenceEntity(KEY_SHOW_PLACE_NAMES, "true", now))
        dao.putPreference(AppPreferenceEntity(KEY_SHOW_VIDEO_LENGTH, "true", now))
        dao.putPreference(AppPreferenceEntity(KEY_SHOW_FILENAMES, "false", now))
        dao.putPreference(AppPreferenceEntity(KEY_SHOW_FAVOURITE_BADGE, "true", now))
        dao.putPreference(AppPreferenceEntity(KEY_SHOW_ITEM_COUNTS, "true", now))
        dao.putPreference(AppPreferenceEntity(KEY_SLIDESHOW_INTERVAL_SEC, "3", now))
        dao.putPreference(AppPreferenceEntity(KEY_SLIDESHOW_LOOP, "true", now))
    }

    suspend fun saveTestNote(note: String) {
        val cleaned = note.trim()
        if (cleaned.isEmpty()) {
            dao.deletePreference(KEY_TEST_NOTE)
        } else {
            dao.putPreference(AppPreferenceEntity(KEY_TEST_NOTE, cleaned, System.currentTimeMillis()))
            dao.insertCheckEntry(DbCheckEntryEntity(label = "note_saved", createdAtMillis = System.currentTimeMillis()))
        }
    }

    suspend fun setOnboardingStep(step: Int) {
        dao.putPreference(
            AppPreferenceEntity(
                KEY_ONBOARDING_STEP,
                step.coerceAtLeast(0).toString(),
                System.currentTimeMillis()
            )
        )
    }

    suspend fun completeOnboarding() {
        val now = System.currentTimeMillis()
        dao.putPreference(AppPreferenceEntity(KEY_ONBOARDING_COMPLETED, "true", now))
        dao.putPreference(AppPreferenceEntity(KEY_ONBOARDING_VERSION, CURRENT_GUIDE_VERSION.toString(), now))
    }

    suspend fun setFavourite(mediaId: Long, contentUri: String, favourite: Boolean) {
        if (favourite) {
            favouriteDao.insertFavourite(
                FavouriteEntity(
                    mediaId = mediaId,
                    contentUri = contentUri,
                    addedAtMillis = System.currentTimeMillis()
                )
            )
        } else {
            favouriteDao.deleteFavourite(mediaId)
        }
    }

    suspend fun setFavouritesBulk(items: List<MediaItem>, favourite: Boolean) {
        val now = System.currentTimeMillis()
        items.forEach { item ->
            if (favourite) {
                favouriteDao.insertFavourite(FavouriteEntity(item.id, item.uri.toString(), now))
            } else {
                favouriteDao.deleteFavourite(item.id)
            }
        }
    }

    // --- Custom albums ---

    suspend fun createAlbum(name: String): Long? {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return null
        val dao = albumDao ?: return null
        val nextOrder = dao.maxSortOrder() + 1
        return dao.insertAlbum(
            AlbumEntity(
                name = cleaned,
                sortOrder = nextOrder,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun renameAlbum(albumId: Long, newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return
        albumDao?.renameAlbum(albumId, cleaned)
    }

    // Deletes only the album entry and its links; never deletes any photo or video.
    suspend fun deleteAlbum(albumId: Long) {
        val dao = albumDao ?: return
        dao.clearAlbumMedia(albumId)
        dao.deleteAlbum(albumId)
    }

    suspend fun moveAlbum(albumId: Long, moveUp: Boolean) {
        val dao = albumDao ?: return
        val albums = dao.getAlbums().toMutableList()
        val index = albums.indexOfFirst { it.id == albumId }
        if (index < 0) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in albums.indices) return
        val moved = albums.removeAt(index)
        albums.add(targetIndex, moved)
        albums.forEachIndexed { idx, album ->
            dao.updateSortOrder(album.id, idx)
        }
    }

    suspend fun addItemsToAlbum(albumId: Long, items: List<MediaItem>) {
        if (items.isEmpty()) return
        val now = System.currentTimeMillis()
        albumDao?.insertAlbumMedia(
            items.map { item ->
                AlbumMediaEntity(
                    albumId = albumId,
                    mediaId = item.id,
                    contentUri = item.uri.toString(),
                    addedAtMillis = now
                )
            }
        )
    }

    suspend fun removeItemsFromAlbum(albumId: Long, mediaIds: List<Long>) {
        if (mediaIds.isEmpty()) return
        albumDao?.removeMediaFromAlbum(albumId, mediaIds)
    }

    // --- Offline Places cache ---

    suspend fun getCachedPlaceMediaIds(): Set<Long> =
        mediaPlaceDao?.getCachedMediaIds()?.toSet() ?: emptySet()

    suspend fun savePlaces(entries: List<MediaPlaceEntity>) {
        if (entries.isNotEmpty()) {
            mediaPlaceDao?.upsertPlaces(entries)
        }
    }

    // --- Private Vault albums ---

    suspend fun createVaultAlbum(name: String): Long? {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return null
        val dao = vaultDao ?: return null
        return dao.insertVaultAlbum(
            VaultAlbumEntity(name = cleaned, createdAtMillis = System.currentTimeMillis())
        )
    }

    suspend fun deleteVaultAlbum(albumId: Long) {
        val dao = vaultDao ?: return
        dao.clearAlbumFromItems(albumId)
        dao.deleteVaultAlbum(albumId)
    }

    suspend fun assignVaultItemToAlbum(itemId: String, albumId: Long?) {
        vaultDao?.assignToAlbum(itemId, albumId)
    }

    // --- Encryption prefs (strictly Vault-only for media files) ---

    suspend fun setAutoEncryptNewItems(enabled: Boolean) {
        dao.putPreference(AppPreferenceEntity(KEY_AUTO_ENCRYPT_NEW, "false", System.currentTimeMillis()))
    }

    suspend fun setEncryptCamera(enabled: Boolean) {
        dao.putPreference(AppPreferenceEntity(KEY_ENCRYPT_CAMERA, "false", System.currentTimeMillis()))
    }

    suspend fun setEncryptWhatsApp(enabled: Boolean) {
        dao.putPreference(AppPreferenceEntity(KEY_ENCRYPT_WHATSAPP, "false", System.currentTimeMillis()))
    }

    suspend fun setEncryptDownloads(enabled: Boolean) {
        dao.putPreference(AppPreferenceEntity(KEY_ENCRYPT_DOWNLOADS, "false", System.currentTimeMillis()))
    }

    suspend fun setRemoveOriginalsAfterBackup(afterBackup: Boolean) {
        dao.putPreference(
            AppPreferenceEntity(KEY_REMOVE_ORIGINALS_AFTER_BACKUP, afterBackup.toString(), System.currentTimeMillis())
        )
    }

    suspend fun setAutoCleanExactCopies(enabled: Boolean) {
        dao.putPreference(AppPreferenceEntity(KEY_AUTO_CLEAN_EXACT, enabled.toString(), System.currentTimeMillis()))
    }

    suspend fun dismissEventSuggestion(fingerprint: String) {
        val cleaned = fingerprint.trim()
        if (cleaned.isEmpty()) return
        val existing = dao.getPreference(KEY_DISMISSED_EVENTS)
            ?.split("\n")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toMutableSet()
            ?: mutableSetOf()
        existing.add(cleaned)
        // Keep the newest 120 dismissed keys so app_preferences stays tiny.
        val trimmed = existing.toList().takeLast(120).joinToString("\n")
        dao.putPreference(AppPreferenceEntity(KEY_DISMISSED_EVENTS, trimmed, System.currentTimeMillis()))
    }

    // --- Phase 7: App icon & Encrypted Backup ---

    suspend fun setAppIconOption(option: AppIconOption) {
        dao.putPreference(AppPreferenceEntity(KEY_APP_ICON, option.storageKey, System.currentTimeMillis()))
    }

    suspend fun setShareSaveFolder(folderKey: String) {
        val normalized = ShareReceiveFolder.normalize(folderKey)
        dao.putPreference(AppPreferenceEntity(KEY_SHARE_SAVE_FOLDER, normalized, System.currentTimeMillis()))
    }

    suspend fun recordBackupCompleted(timestampMillis: Long, itemCount: Int) {
        dao.putPreference(AppPreferenceEntity(KEY_LAST_BACKUP_AT, timestampMillis.toString(), timestampMillis))
        dao.putPreference(AppPreferenceEntity(KEY_LAST_BACKUP_COUNT, itemCount.toString(), timestampMillis))
    }

    suspend fun exportSafePreferences(): Map<String, String> =
        dao.getAllPreferences()
            .filter { it.key in BACKUP_SAFE_PREF_KEYS }
            .associate { it.key to it.value }

    suspend fun importSafePreferences(values: Map<String, String>): Int {
        val now = System.currentTimeMillis()
        var count = 0
        values.forEach { (key, value) ->
            if (key in BACKUP_SAFE_PREF_KEYS) {
                dao.putPreference(AppPreferenceEntity(key, value, now))
                count++
            }
        }
        return count
    }

    suspend fun getAllFavourites(): List<FavouriteEntity> = favouriteDao.getAllFavourites()
    suspend fun getAllAlbums(): List<AlbumEntity> = albumDao?.getAlbums().orEmpty()
    suspend fun getAllAlbumMedia(): List<AlbumMediaEntity> = albumDao?.getAllAlbumMedia().orEmpty()
    suspend fun insertAlbumLinksRaw(links: List<AlbumMediaEntity>) {
        if (links.isNotEmpty()) albumDao?.insertAlbumMedia(links)
    }
    suspend fun getAllVaultAlbums(): List<VaultAlbumEntity> = vaultDao?.getVaultAlbums().orEmpty()
    suspend fun getLockedVaultItems(): List<VaultItemEntity> = vaultDao?.getLockedItems().orEmpty()

    companion object {
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_AMOLED_BLACK = "amoled_black"
        const val KEY_ACCENT = "accent_option"
        const val KEY_PHOTOS_PER_ROW = "photos_per_row"
        const val KEY_GRID_MONTH_VIEW = "grid_month_view"
        const val KEY_CORNER_STYLE = "corner_style"
        const val KEY_TILE_SPACING = "tile_spacing"
        const val KEY_TILE_ASPECT = "tile_aspect"
        const val KEY_SORT_ORDER = "media_sort_order"
        const val KEY_SHOW_PLACE_NAMES = "show_place_names"
        const val KEY_SHOW_VIDEO_LENGTH = "show_video_length"
        const val KEY_SHOW_FILENAMES = "show_filenames"
        const val KEY_SHOW_FAVOURITE_BADGE = "show_favourite_badge"
        const val KEY_SHOW_ITEM_COUNTS = "show_item_counts"
        const val KEY_SLIDESHOW_INTERVAL_SEC = "slideshow_interval_sec"
        const val KEY_SLIDESHOW_LOOP = "slideshow_loop"
        val SUPPORTED_SLIDESHOW_SECONDS: Set<Int> = setOf(3, 5, 10)
        const val KEY_TEST_NOTE = "phase0_test_note"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        const val KEY_ONBOARDING_STEP = "onboarding_step"
        const val KEY_ONBOARDING_VERSION = "onboarding_version"
        const val KEY_AUTO_ENCRYPT_NEW = "auto_encrypt_new_items"
        const val KEY_ENCRYPT_CAMERA = "encrypt_folder_camera"
        const val KEY_ENCRYPT_WHATSAPP = "encrypt_folder_whatsapp"
        const val KEY_ENCRYPT_DOWNLOADS = "encrypt_folder_downloads"
        const val KEY_REMOVE_ORIGINALS_AFTER_BACKUP = "encrypt_remove_originals_after_backup"
        const val KEY_AUTO_CLEAN_EXACT = "cleanup_auto_clean_exact_copies"
        const val KEY_DISMISSED_EVENTS = "new_photos_dismissed_events"
        const val KEY_APP_ICON = "app_icon_option"
        const val KEY_LAST_BACKUP_AT = "backup_last_completed_at"
        const val KEY_LAST_BACKUP_COUNT = "backup_last_item_count"
        const val KEY_SHARE_SAVE_FOLDER = "share_save_folder"
        const val CURRENT_GUIDE_VERSION = 2

        // Explicit allow-list so Vault PIN hashes, salts, recovery codes, or raw keys are never exported.
        val BACKUP_SAFE_PREF_KEYS: Set<String> = setOf(
            KEY_THEME_MODE,
            KEY_AMOLED_BLACK,
            KEY_ACCENT,
            KEY_PHOTOS_PER_ROW,
            KEY_GRID_MONTH_VIEW,
            KEY_CORNER_STYLE,
            KEY_TILE_SPACING,
            KEY_TILE_ASPECT,
            KEY_SORT_ORDER,
            KEY_SHOW_PLACE_NAMES,
            KEY_SHOW_VIDEO_LENGTH,
            KEY_SHOW_FILENAMES,
            KEY_SHOW_FAVOURITE_BADGE,
            KEY_SHOW_ITEM_COUNTS,
            KEY_SLIDESHOW_INTERVAL_SEC,
            KEY_SLIDESHOW_LOOP,
            KEY_AUTO_ENCRYPT_NEW,
            KEY_ENCRYPT_CAMERA,
            KEY_ENCRYPT_WHATSAPP,
            KEY_ENCRYPT_DOWNLOADS,
            KEY_REMOVE_ORIGINALS_AFTER_BACKUP,
            KEY_AUTO_CLEAN_EXACT,
            KEY_DISMISSED_EVENTS,
            KEY_APP_ICON,
            KEY_SHARE_SAVE_FOLDER
        )
    }
}
