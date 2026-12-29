package com.symbiux.memory.ui

import android.app.Application
import android.app.PendingIntent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.symbiux.memory.data.MemoryAppContainer
import com.symbiux.memory.data.EncryptionSettings
import com.symbiux.memory.data.MemoryRepository
import com.symbiux.memory.data.StorageState
import com.symbiux.memory.data.albums.AlbumClassifier
import com.symbiux.memory.data.albums.AutoAlbumSummary
import com.symbiux.memory.data.albums.EventStoriesGenerator
import com.symbiux.memory.data.albums.EventStory
import com.symbiux.memory.data.albums.FolderSummary
import com.symbiux.memory.data.backup.BackupResult
import com.symbiux.memory.data.backup.EncryptedBackupManager
import com.symbiux.memory.data.backup.RestoreResult
import com.symbiux.memory.data.cleanup.CleanupScanResult
import com.symbiux.memory.data.cleanup.CleanupScanner
import com.symbiux.memory.data.cleanup.EventSuggestion
import com.symbiux.memory.data.cleanup.NewPhotosOrganizer
import com.symbiux.memory.data.settings.AppIconOption
import com.symbiux.memory.data.db.AlbumEntity
import com.symbiux.memory.data.db.AlbumMediaEntity
import com.symbiux.memory.data.db.MediaPlaceEntity
import com.symbiux.memory.data.db.TrashItemEntity
import com.symbiux.memory.data.db.VaultAlbumEntity
import com.symbiux.memory.data.db.VaultItemEntity
import com.symbiux.memory.data.media.MediaAccessState
import com.symbiux.memory.data.media.MediaCounts
import com.symbiux.memory.data.media.MediaDateGrouper
import com.symbiux.memory.data.media.MediaFilter
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.media.MediaPermissionHelper
import com.symbiux.memory.data.media.MediaStoreReader
import com.symbiux.memory.data.places.CityCoordinate
import com.symbiux.memory.data.places.PlacesLookup
import com.symbiux.memory.data.security.AppLockKeyManager
import com.symbiux.memory.data.share.NearbyPhone
import com.symbiux.memory.data.share.NearbyShareManager
import com.symbiux.memory.data.share.SharePairingSession
import com.symbiux.memory.data.share.ShareReceiveFolder
import com.symbiux.memory.data.share.TransferState
import com.symbiux.memory.data.trash.PrepareTrashResult
import com.symbiux.memory.data.trash.TrashManager
import com.symbiux.memory.data.vault.PrepareVaultResult
import com.symbiux.memory.data.vault.VaultEncryptProgress
import com.symbiux.memory.data.vault.VaultKeyManager
import com.symbiux.memory.data.vault.VaultManager
import java.io.File
import com.symbiux.memory.ui.theme.AccentOption
import com.symbiux.memory.ui.theme.CustomizeSettings
import com.symbiux.memory.ui.theme.GridDensity
import com.symbiux.memory.ui.theme.MediaSortOrder
import com.symbiux.memory.ui.theme.ThemeMode
import com.symbiux.memory.ui.theme.TileAspect
import com.symbiux.memory.ui.theme.TileCornerStyle
import com.symbiux.memory.ui.theme.TileSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Manages encrypted storage, first-time guide, permissions, paged MediaStore gallery,
// favourites, Customize settings, automatic & custom albums, offline Places, selection, and 60-day Trash.
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MemoryViewModel(
    application: Application,
    private val container: MemoryAppContainer
) : AndroidViewModel(application) {

    private val mediaReader = MediaStoreReader(application)
    private var observerJob: Job? = null
    private var loadJob: Job? = null
    private var placesJob: Job? = null
    private var bundledCities: List<CityCoordinate>? = null

    val storageState: StateFlow<StorageState> = container.storageState

    private val activeRepository: StateFlow<MemoryRepository?> = storageState
        .flatMapLatest { state -> flowOf((state as? StorageState.Ready)?.repository) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val activeTrashManager: StateFlow<TrashManager?> = storageState
        .flatMapLatest { state -> flowOf((state as? StorageState.Ready)?.trashManager) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val activeVaultKeyManager: StateFlow<VaultKeyManager?> = storageState
        .flatMapLatest { state -> flowOf((state as? StorageState.Ready)?.vaultKeyManager) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val activeVaultManager: StateFlow<VaultManager?> = storageState
        .flatMapLatest { state -> flowOf((state as? StorageState.Ready)?.vaultManager) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val activeAppLockKeyManager: StateFlow<AppLockKeyManager?> = storageState
        .flatMapLatest { state -> flowOf((state as? StorageState.Ready)?.appLockKeyManager) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val customizeSettings: StateFlow<CustomizeSettings> = activeRepository
        .flatMapLatest { repo -> repo?.customizeSettings ?: flowOf(CustomizeSettings()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, CustomizeSettings())

    val testNote: StateFlow<String> = activeRepository
        .flatMapLatest { repo -> repo?.testNote ?: flowOf("") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val checkEntryCount: StateFlow<Int> = activeRepository
        .flatMapLatest { repo -> repo?.checkEntryCount ?: flowOf(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // Null until the encrypted DB has loaded so we never flash the guide to returning users.
    val onboardingCompleted: StateFlow<Boolean?> = activeRepository
        .flatMapLatest { repo -> repo?.onboardingCompleted ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val onboardingStep: StateFlow<Int> = activeRepository
        .flatMapLatest { repo -> repo?.onboardingStep ?: flowOf(0) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val favouriteIds: StateFlow<Set<Long>> = activeRepository
        .flatMapLatest { repo -> repo?.favouriteIds ?: flowOf(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val customAlbums: StateFlow<List<AlbumEntity>> = activeRepository
        .flatMapLatest { repo -> repo?.customAlbums ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val albumLinks: StateFlow<List<AlbumMediaEntity>> = activeRepository
        .flatMapLatest { repo -> repo?.albumMediaLinks ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val placeNames: StateFlow<Map<Long, String>> = activeRepository
        .flatMapLatest { repo -> repo?.placeNamesByMediaId ?: flowOf(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val activeTrashItems: StateFlow<List<TrashItemEntity>> = activeRepository
        .flatMapLatest { repo -> repo?.activeTrashItems ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Phase 4: Private Vault & Automatic Encryption flows.
    val vaultAlbums: StateFlow<List<VaultAlbumEntity>> = activeRepository
        .flatMapLatest { repo -> repo?.vaultAlbums ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val vaultLockedItems: StateFlow<List<VaultItemEntity>> = activeRepository
        .flatMapLatest { repo -> repo?.vaultLockedItems ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val encryptionSettings: StateFlow<EncryptionSettings> = activeRepository
        .flatMapLatest { repo -> repo?.encryptionSettings ?: flowOf(EncryptionSettings()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, EncryptionSettings())

    // Phase 5: Clean up & New photos flows.
    val autoCleanExactCopies: StateFlow<Boolean> = activeRepository
        .flatMapLatest { repo -> repo?.autoCleanExactCopies ?: flowOf(false) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val dismissedEventFingerprints: StateFlow<Set<String>> = activeRepository
        .flatMapLatest { repo -> repo?.dismissedEventFingerprints ?: flowOf(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    // Phase 7: App icon & Encrypted backup status.
    val appIconOption: StateFlow<AppIconOption> = activeRepository
        .flatMapLatest { repo -> repo?.appIconOption ?: flowOf(AppIconOption.PHOTO_STACK) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppIconOption.PHOTO_STACK)

    val lastBackupMillis: StateFlow<Long> = activeRepository
        .flatMapLatest { repo -> repo?.lastBackupMillis ?: flowOf(0L) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    val lastBackupCount: StateFlow<Int> = activeRepository
        .flatMapLatest { repo -> repo?.lastBackupCount ?: flowOf(0) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private var cleanupJob: Job? = null
    private val _cleanupResult = MutableStateFlow(CleanupScanResult())
    val cleanupResult: StateFlow<CleanupScanResult> = _cleanupResult.asStateFlow()
    private val _isScanningCleanup = MutableStateFlow(false)
    val isScanningCleanup: StateFlow<Boolean> = _isScanningCleanup.asStateFlow()
    private val _cleanupScanDone = MutableStateFlow(0)
    val cleanupScanDone: StateFlow<Int> = _cleanupScanDone.asStateFlow()
    private val _cleanupScanTotal = MutableStateFlow(0)
    val cleanupScanTotal: StateFlow<Int> = _cleanupScanTotal.asStateFlow()

    // Unlocked master key lives strictly in memory and is zeroed out on lock / background.
    private var vaultMasterKey: ByteArray? = null
    private val _vaultConfigured = MutableStateFlow(false)
    val vaultConfigured: StateFlow<Boolean> = _vaultConfigured.asStateFlow()
    private val _vaultUnlocked = MutableStateFlow(false)
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked.asStateFlow()
    private val _vaultBusy = MutableStateFlow(false)
    val vaultBusy: StateFlow<Boolean> = _vaultBusy.asStateFlow()
    private val _vaultError = MutableStateFlow<String?>(null)
    val vaultError: StateFlow<String?> = _vaultError.asStateFlow()
    private val _vaultLockoutSeconds = MutableStateFlow(0)
    val vaultLockoutSeconds: StateFlow<Int> = _vaultLockoutSeconds.asStateFlow()
    private val _vaultRecoveryCode = MutableStateFlow<String?>(null)
    val vaultRecoveryCode: StateFlow<String?> = _vaultRecoveryCode.asStateFlow()
    private val _vaultEncryptProgress = MutableStateFlow(VaultEncryptProgress())
    val vaultEncryptProgress: StateFlow<VaultEncryptProgress> = _vaultEncryptProgress.asStateFlow()
    private val _vaultFingerprintEnabled = MutableStateFlow(false)
    val vaultFingerprintEnabled: StateFlow<Boolean> = _vaultFingerprintEnabled.asStateFlow()
    private val _vaultAutoLockBg = MutableStateFlow(true)
    val vaultAutoLockBg: StateFlow<Boolean> = _vaultAutoLockBg.asStateFlow()

    // Independent App Lock state (never shared with Vault keys or flags).
    private var appLockSessionToken: ByteArray? = null
    private val _appLockReady = MutableStateFlow(false)
    val appLockReady: StateFlow<Boolean> = _appLockReady.asStateFlow()
    private val _appLockEnabled = MutableStateFlow(false)
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()
    private val _appLockUnlocked = MutableStateFlow(true)
    val appLockUnlocked: StateFlow<Boolean> = _appLockUnlocked.asStateFlow()
    private val _appLockBusy = MutableStateFlow(false)
    val appLockBusy: StateFlow<Boolean> = _appLockBusy.asStateFlow()
    private val _appLockError = MutableStateFlow<String?>(null)
    val appLockError: StateFlow<String?> = _appLockError.asStateFlow()
    private val _appLockLockoutSeconds = MutableStateFlow(0)
    val appLockLockoutSeconds: StateFlow<Int> = _appLockLockoutSeconds.asStateFlow()
    private val _appLockFingerprintEnabled = MutableStateFlow(false)
    val appLockFingerprintEnabled: StateFlow<Boolean> = _appLockFingerprintEnabled.asStateFlow()
    private val _appLockAutoLockBg = MutableStateFlow(true)
    val appLockAutoLockBg: StateFlow<Boolean> = _appLockAutoLockBg.asStateFlow()

    private val _accessState = MutableStateFlow(MediaPermissionHelper.currentAccessState(application))
    val accessState: StateFlow<MediaAccessState> = _accessState.asStateFlow()

    private val _allLoadedItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val allLoadedItems: StateFlow<List<MediaItem>> = _allLoadedItems.asStateFlow()

    private val _mediaCounts = MutableStateFlow(MediaCounts())
    val mediaCounts: StateFlow<MediaCounts> = _mediaCounts.asStateFlow()

    private val _activeFilter = MutableStateFlow(MediaFilter.ALL)
    val activeFilter: StateFlow<MediaFilter> = _activeFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    private val _selectedAlbumIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedAlbumIds: StateFlow<Set<Long>> = _selectedAlbumIds.asStateFlow()

    // Phase 3 offline Share queue and Nearby Connections flows.
    val shareManager: NearbyShareManager = container.nearbyShareManager
    private val _shareQueue = MutableStateFlow<List<MediaItem>>(emptyList())
    val shareQueue: StateFlow<List<MediaItem>> = _shareQueue.asStateFlow()
    val nearbyPhones: StateFlow<List<NearbyPhone>> = shareManager.nearbyPhones
    val isDiscoveringPhones: StateFlow<Boolean> = shareManager.isDiscovering
    val activeReceiveSession: StateFlow<SharePairingSession?> = shareManager.activeReceiveSession
    val transferState: StateFlow<TransferState> = shareManager.transferState
    val shareSaveFolder: StateFlow<String> = activeRepository
        .flatMapLatest { repo -> repo?.shareSaveFolder ?: flowOf(ShareReceiveFolder.DEFAULT_KEY) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ShareReceiveFolder.DEFAULT_KEY)

    private val _isLoadingMedia = MutableStateFlow(false)
    val isLoadingMedia: StateFlow<Boolean> = _isLoadingMedia.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _hasMorePages = MutableStateFlow(false)
    val hasMorePages: StateFlow<Boolean> = _hasMorePages.asStateFlow()

    // Exact SQLite cursor row offset so skipped/deduped rows never halt pagination early.
    private var rawLoadedOffset: Int = 0

    // Incremented whenever a file is rotated in place so Coil invalidates/reloads fresh orientation.
    private val _mediaRevision = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val mediaRevision: StateFlow<Map<Long, Int>> = _mediaRevision.asStateFlow()

    // Live filtered list matching active chip (All/Photos/Videos/Favourites), search query, and sort order.
    val visibleItems: StateFlow<List<MediaItem>> = combine(
        _allLoadedItems,
        favouriteIds,
        _activeFilter,
        _searchQuery,
        customizeSettings
    ) { items, favs, filter, query, settings ->
        val trimmed = query.trim()
        MediaDateGrouper.sortItems(
            items.filter { item ->
                val matchesFilter = when (filter) {
                    MediaFilter.ALL -> true
                    MediaFilter.PHOTOS -> !item.isVideo
                    MediaFilter.VIDEOS -> item.isVideo
                    MediaFilter.FAVOURITES -> item.id in favs
                }
                val matchesSearch = trimmed.isEmpty() || item.displayName.contains(trimmed, ignoreCase = true)
                matchesFilter && matchesSearch
            },
            settings.sortOrder
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Automatic albums sorted from MediaStore paths, file sizes, and offline place names.
    val autoAlbums: StateFlow<List<AutoAlbumSummary>> = combine(
        _allLoadedItems,
        placeNames
    ) { items, places ->
        AlbumClassifier.classifyAutoAlbums(MediaDateGrouper.sortCanonical(items), places)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Every device folder on internal storage and SD card with exact per-folder counts.
    val deviceFolders: StateFlow<List<FolderSummary>> = combine(
        _allLoadedItems,
        _mediaCounts
    ) { items, _ ->
        AlbumClassifier.buildDeviceFolders(items)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Map of custom album ID -> resolved MediaItem objects sorted canonically.
    val albumItemsMap: StateFlow<Map<Long, List<MediaItem>>> = combine(
        _allLoadedItems,
        albumLinks
    ) { items, links ->
        val byId = items.associateBy { it.id }
        links.groupBy { it.albumId }
            .mapValues { (_, list) ->
                MediaDateGrouper.sortCanonical(list.mapNotNull { byId[it.mediaId] })
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Cities grouped for the Places browser inside Albums.
    val citiesMap: StateFlow<List<Pair<String, List<MediaItem>>>> = combine(
        _allLoadedItems,
        placeNames
    ) { items, places ->
        items.mapNotNull { item ->
            val city = places[item.id]
            if (!city.isNullOrBlank() && city != "No location") city to item else null
        }.groupBy({ it.first }, { it.second })
            .entries
            .sortedByDescending { it.value.size }
            .map { it.key to MediaDateGrouper.sortCanonical(it.value) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Offline suggested event Stories built purely from local dates, cities, and video highlights.
    val stories: StateFlow<List<EventStory>> = combine(
        _allLoadedItems,
        placeNames
    ) { items, places ->
        EventStoriesGenerator.generateStories(items, places)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Offline unorganized event suggestions for the "New photos" screen (22-Organize-new-photos).
    val eventSuggestions: StateFlow<List<EventSuggestion>> = combine(
        _allLoadedItems,
        placeNames,
        albumLinks,
        dismissedEventFingerprints
    ) { items, places, links, dismissed ->
        val organizedIds = links.mapTo(HashSet()) { it.mediaId }
        NewPhotosOrganizer.buildSuggestions(
            items = items,
            placeNames = places,
            alreadyOrganizedIds = organizedIds,
            dismissedFingerprints = dismissed
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch { container.openStorage() }
        viewModelScope.launch {
            activeVaultKeyManager.collect { km ->
                if (km != null) {
                    _vaultConfigured.value = km.isConfigured()
                    _vaultLockoutSeconds.value = km.remainingLockoutSeconds()
                    _vaultFingerprintEnabled.value = km.isFingerprintEnabled()
                    _vaultAutoLockBg.value = km.isAutoLockOnBackground()
                }
            }
        }
        viewModelScope.launch {
            activeAppLockKeyManager.collect { alm ->
                if (alm != null) {
                    val enabled = alm.isEnabled()
                    _appLockEnabled.value = enabled
                    _appLockFingerprintEnabled.value = alm.isFingerprintEnabled()
                    _appLockAutoLockBg.value = alm.isAutoLockOnBackground()
                    _appLockLockoutSeconds.value = alm.remainingLockoutSeconds()
                    _appLockUnlocked.value = !enabled
                    _appLockReady.value = true
                }
            }
        }
        viewModelScope.launch {
            shareSaveFolder.collect { folder ->
                shareManager.setReceiveFolder(folder)
            }
        }
        refreshMediaAccess()
    }

    fun retryStorageOpen() {
        viewModelScope.launch { container.openStorage(forceRetry = true) }
    }

    fun refreshMediaAccess() {
        val current = MediaPermissionHelper.currentAccessState(getApplication())
        val previous = _accessState.value
        _accessState.value = current
        if (current == MediaAccessState.DENIED) {
            stopMediaObserver()
            _allLoadedItems.value = emptyList()
            _mediaCounts.value = MediaCounts()
            _hasMorePages.value = false
            _selectedIds.value = emptySet()
        } else {
            startMediaObserver()
            if (previous != current || _allLoadedItems.value.isEmpty() || current == MediaAccessState.PARTIAL) {
                reloadMedia()
            }
        }
    }

    fun reloadMedia() {
        if (_accessState.value == MediaAccessState.DENIED) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _isLoadingMedia.value = true
            rawLoadedOffset = 0
            // Page 0 performs one fresh multi-volume Images + Video scan and populates exact counts.
            val pageResult = mediaReader.loadPageResult(offset = 0, limit = MediaStoreReader.PAGE_SIZE)
            val counts = mediaReader.countMedia()
            _mediaCounts.value = counts
            rawLoadedOffset = pageResult.rawRowCount
            val loaded = MediaDateGrouper.sortCanonical(pageResult.items)
            _allLoadedItems.value = loaded
            var more = pageResult.rawRowCount >= MediaStoreReader.PAGE_SIZE && rawLoadedOffset < counts.all
            _hasMorePages.value = more
            _isLoadingMedia.value = false
            resolveMissingPlacesInBackground(loaded)

            // Drain remaining pages from the freshly scanned snapshot so every device folder and
            // common album appears immediately on the Albums tab without scrolling first.
            val seenUris = loaded.mapTo(HashSet()) { it.uri.toString() }
            val merged = loaded.toMutableList()
            while (more) {
                val nextResult = mediaReader.loadPageResult(offset = rawLoadedOffset, limit = MediaStoreReader.PAGE_SIZE)
                if (nextResult.rawRowCount <= 0) {
                    more = false
                    break
                }
                rawLoadedOffset += nextResult.rawRowCount
                val additions = nextResult.items.filter { seenUris.add(it.uri.toString()) }
                if (additions.isNotEmpty()) {
                    merged.addAll(additions)
                    val sorted = MediaDateGrouper.sortCanonical(merged)
                    _allLoadedItems.value = sorted
                    resolveMissingPlacesInBackground(additions)
                }
                more = nextResult.rawRowCount >= MediaStoreReader.PAGE_SIZE && rawLoadedOffset < counts.all
                _hasMorePages.value = more
            }
            _hasMorePages.value = false
        }
    }

    fun loadNextPage() {
        if (_isLoadingMedia.value || _isLoadingMore.value || !_hasMorePages.value) return
        if (_accessState.value == MediaAccessState.DENIED) return
        val currentOffset = rawLoadedOffset
        viewModelScope.launch {
            _isLoadingMore.value = true
            val pageResult = mediaReader.loadPageResult(offset = currentOffset, limit = MediaStoreReader.PAGE_SIZE)
            if (pageResult.rawRowCount <= 0) {
                _hasMorePages.value = false
            } else {
                rawLoadedOffset = currentOffset + pageResult.rawRowCount
                val existingUris = _allLoadedItems.value.mapTo(HashSet()) { it.uri.toString() }
                val newItems = pageResult.items.filter { it.uri.toString() !in existingUris }
                if (newItems.isNotEmpty()) {
                    _allLoadedItems.value = MediaDateGrouper.sortCanonical(_allLoadedItems.value + newItems)
                    resolveMissingPlacesInBackground(newItems)
                }
                _hasMorePages.value = pageResult.rawRowCount >= MediaStoreReader.PAGE_SIZE &&
                    rawLoadedOffset < _mediaCounts.value.all
            }
            _isLoadingMore.value = false
        }
    }

    fun bumpMediaRevision(mediaId: Long) {
        val next = _mediaRevision.value.toMutableMap()
        next[mediaId] = (next[mediaId] ?: 0) + 1
        _mediaRevision.value = next
    }

    // Resolves EXIF city names offline in small batches without blocking the gallery or logging locations.
    private fun resolveMissingPlacesInBackground(items: List<MediaItem>) {
        val repo = activeRepository.value ?: return
        val imageItems = items.filter { !it.isVideo }
        if (imageItems.isEmpty()) return
        placesJob?.cancel()
        placesJob = viewModelScope.launch(Dispatchers.IO) {
            val cities = bundledCities ?: PlacesLookup.loadBundledCities(getApplication()).also { bundledCities = it }
            if (cities.isEmpty()) return@launch
            val cachedIds = repo.getCachedPlaceMediaIds()
            val pending = imageItems.filter { it.id !in cachedIds }.take(120)
            if (pending.isEmpty()) return@launch

            val batch = mutableListOf<MediaPlaceEntity>()
            val now = System.currentTimeMillis()
            for (item in pending) {
                val city = PlacesLookup.resolveCityForUri(getApplication(), item.uri, item.isVideo, cities)
                batch.add(MediaPlaceEntity(mediaId = item.id, cityName = city, updatedAtMillis = now))
                if (batch.size >= 20) {
                    repo.savePlaces(batch.toList())
                    batch.clear()
                }
            }
            if (batch.isNotEmpty()) repo.savePlaces(batch)
        }
    }

    private fun startMediaObserver() {
        if (observerJob != null) return
        observerJob = viewModelScope.launch {
            mediaReader.observeChanges()
                .debounce(450L)
                .collect { reloadMedia() }
        }
    }

    private fun stopMediaObserver() {
        observerJob?.cancel()
        observerJob = null
    }

    fun setFilter(filter: MediaFilter) { _activeFilter.value = filter }
    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun setSelectedIds(ids: Set<Long>) { _selectedIds.value = ids }
    fun clearSelection() { _selectedIds.value = emptySet() }

    fun setFavourite(item: MediaItem, favourite: Boolean) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setFavourite(item.id, item.uri.toString(), favourite) }
    }

    fun favouriteSelectedItems() {
        val repo = activeRepository.value ?: return
        val ids = _selectedIds.value
        val targets = _allLoadedItems.value.filter { it.id in ids }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            repo.setFavouritesBulk(targets, true)
            _selectedIds.value = emptySet()
        }
    }

    // --- Customize ---

    fun setThemeMode(mode: ThemeMode) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setThemeMode(mode) }
    }

    fun setAccentOption(accent: AccentOption) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setAccentOption(accent) }
    }

    fun setPhotosPerRow(columns: Int) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setPhotosPerRow(columns) }
    }

    fun setGridDensity(density: GridDensity) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setGridDensity(density) }
    }

    fun setCornerStyle(style: TileCornerStyle) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setCornerStyle(style) }
    }

    fun setShowPlaceNames(show: Boolean) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setShowPlaceNames(show) }
    }

    fun setShowVideoLength(show: Boolean) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setShowVideoLength(show) }
    }

    fun setAmoledBlack(enabled: Boolean) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setAmoledBlack(enabled) }
    }

    fun setTileSpacing(spacing: TileSpacing) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setTileSpacing(spacing) }
    }

    fun setTileAspect(aspect: TileAspect) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setTileAspect(aspect) }
    }

    fun setSortOrder(order: MediaSortOrder) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setSortOrder(order) }
    }

    fun setShowFilenames(show: Boolean) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setShowFilenames(show) }
    }

    fun setShowFavouriteBadge(show: Boolean) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setShowFavouriteBadge(show) }
    }

    fun setShowItemCounts(show: Boolean) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setShowItemCounts(show) }
    }

    fun setSlideshowIntervalSec(seconds: Int) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setSlideshowIntervalSec(seconds) }
    }

    fun setSlideshowLoop(loop: Boolean) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setSlideshowLoop(loop) }
    }

    fun resetCustomize() {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.resetCustomizeSettings() }
    }

    // --- Custom albums ---

    fun setSelectedAlbumIds(ids: Set<Long>) { _selectedAlbumIds.value = ids }
    fun clearAlbumSelection() { _selectedAlbumIds.value = emptySet() }

    fun deleteSelectedAlbums(onDone: (Int) -> Unit = {}) {
        val repo = activeRepository.value ?: return
        val ids = _selectedAlbumIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { repo.deleteAlbum(it) }
            _selectedAlbumIds.value = emptySet()
            withContext(Dispatchers.Main) { onDone(ids.size) }
        }
    }

    fun createAlbum(name: String, onCreated: ((Long) -> Unit)? = null) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch {
            val id = repo.createAlbum(name)
            if (id != null) onCreated?.invoke(id)
        }
    }

    fun renameAlbum(albumId: Long, newName: String) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.renameAlbum(albumId, newName) }
    }

    fun moveAlbum(albumId: Long, moveUp: Boolean) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.moveAlbum(albumId, moveUp) }
    }

    fun deleteAlbum(albumId: Long) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.deleteAlbum(albumId) }
    }

    fun addItemsToAlbum(albumId: Long, items: List<MediaItem>) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch {
            repo.addItemsToAlbum(albumId, items)
            _selectedIds.value = emptySet()
        }
    }

    fun removeItemFromAlbum(albumId: Long, mediaId: Long) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.removeItemsFromAlbum(albumId, listOf(mediaId)) }
    }

    // --- Safe 60-day Trash ---

    suspend fun prepareTrashMove(items: List<MediaItem>): PrepareTrashResult {
        val manager = activeTrashManager.value ?: return PrepareTrashResult.CopyOrVerifyFailed
        return manager.prepareSafeCopies(items)
    }

    fun buildDeleteRequest(uris: List<Uri>): PendingIntent? {
        return activeTrashManager.value?.buildDeleteRequest(uris)
    }

    fun confirmTrashMove(entries: List<TrashItemEntity>, onDone: () -> Unit) {
        val manager = activeTrashManager.value ?: return
        viewModelScope.launch {
            manager.markDeleteApproved(entries)
            _selectedIds.value = emptySet()
            reloadMedia()
            onDone()
        }
    }

    fun cancelTrashMove(entries: List<TrashItemEntity>) {
        val manager = activeTrashManager.value ?: return
        viewModelScope.launch { manager.discardPendingCopies(entries) }
    }

    fun restoreTrashItems(entries: List<TrashItemEntity>, onDone: (Int) -> Unit = {}) {
        val manager = activeTrashManager.value ?: return
        viewModelScope.launch {
            val count = manager.restoreItems(entries)
            if (count > 0) reloadMedia()
            withContext(Dispatchers.Main) { onDone(count) }
        }
    }

    fun deleteTrashPermanently(entries: List<TrashItemEntity>, onDone: (Int) -> Unit = {}) {
        val manager = activeTrashManager.value ?: return
        viewModelScope.launch {
            val count = manager.deletePermanently(entries)
            withContext(Dispatchers.Main) { onDone(count) }
        }
    }

    fun saveTestNote(note: String) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.saveTestNote(note) }
    }

    fun setOnboardingStep(step: Int) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setOnboardingStep(step) }
    }

    fun completeOnboarding() {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.completeOnboarding() }
    }

    // --- Phase 3 Share ---

    fun setShareQueue(items: List<MediaItem>) {
        _shareQueue.value = items
    }

    fun startNearbyDiscovery() {
        shareManager.startDiscovery()
    }

    fun stopNearbyDiscovery() {
        shareManager.stopDiscovery()
    }

    fun startReceiveSession(): SharePairingSession = shareManager.startReceiveSession()

    fun sendToSession(session: SharePairingSession): Boolean =
        shareManager.connectAndSend(session, _shareQueue.value)

    fun cancelShareTransfer() {
        shareManager.cancelTransfer()
    }

    fun setShareSaveFolder(folderKey: String) {
        val normalized = ShareReceiveFolder.normalize(folderKey)
        shareManager.setReceiveFolder(normalized)
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.setShareSaveFolder(normalized) }
    }

    fun finishShareSession() {
        shareManager.stopAll()
        reloadMedia()
    }

    // --- Phase 4: Private Vault & Encryption ---

    fun clearVaultError() {
        _vaultError.value = null
    }

    fun refreshVaultStatus() {
        val km = activeVaultKeyManager.value ?: return
        viewModelScope.launch {
            _vaultConfigured.value = km.isConfigured()
            _vaultLockoutSeconds.value = km.remainingLockoutSeconds()
            _vaultFingerprintEnabled.value = km.isFingerprintEnabled()
            _vaultAutoLockBg.value = km.isAutoLockOnBackground()
        }
    }

    fun onAppBackgrounded() {
        if (_vaultAutoLockBg.value) {
            lockVault()
        }
        if (_appLockEnabled.value && _appLockAutoLockBg.value) {
            lockApp()
        }
    }

    fun changeVaultPin(
        currentPin: String,
        newPin: String,
        wrongCurrentMsg: String,
        invalidMsg: String,
        onResult: (errorMsg: String?) -> Unit
    ) {
        val km = activeVaultKeyManager.value ?: run {
            onResult(wrongCurrentMsg)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _vaultBusy.value = true
            val res = km.changePin(currentPin, newPin)
            _vaultBusy.value = false
            val err = when (res) {
                is VaultKeyManager.ChangePinResult.Success -> {
                    vaultMasterKey?.fill(0)
                    vaultMasterKey = res.masterKeyBytes
                    _vaultLockoutSeconds.value = 0
                    null
                }
                is VaultKeyManager.ChangePinResult.WrongCurrentPin -> wrongCurrentMsg
                is VaultKeyManager.ChangePinResult.InvalidNewPin -> invalidMsg
                is VaultKeyManager.ChangePinResult.LockedOut -> {
                    _vaultLockoutSeconds.value = res.waitSeconds
                    "Too many tries. Wait ${res.waitSeconds}s"
                }
            }
            withContext(Dispatchers.Main) { onResult(err) }
        }
    }

    fun setVaultAutoLockBg(enabled: Boolean) {
        val km = activeVaultKeyManager.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            km.setAutoLockOnBackground(enabled)
            _vaultAutoLockBg.value = enabled
        }
    }

    fun getVaultMasterKeyCopyForBiometric(): ByteArray? = vaultMasterKey?.copyOf()

    suspend fun getVaultBiometricBlob(): ByteArray? =
        activeVaultKeyManager.value?.getBiometricWrappedMasterKey()

    fun saveVaultBiometricBlob(blob: ByteArray) {
        val km = activeVaultKeyManager.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            km.saveBiometricMasterKey(blob)
            _vaultFingerprintEnabled.value = true
        }
    }

    fun disableVaultFingerprint() {
        val km = activeVaultKeyManager.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            km.disableFingerprint()
            _vaultFingerprintEnabled.value = false
        }
    }

    fun unlockVaultWithBiometricKey(decryptedMasterKey: ByteArray) {
        if (decryptedMasterKey.size != 32) return
        vaultMasterKey?.fill(0)
        vaultMasterKey = decryptedMasterKey.copyOf()
        _vaultLockoutSeconds.value = 0
        _vaultError.value = null
        _vaultUnlocked.value = true
    }

    // --- Independent App Lock (never modifies Vault state or keys) ---

    fun clearAppLockError() {
        _appLockError.value = null
    }

    fun setupAppLockPin(pin: String, onDone: () -> Unit = {}) {
        val alm = activeAppLockKeyManager.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _appLockBusy.value = true
            _appLockError.value = null
            runCatching {
                val token = alm.setupPin(pin)
                appLockSessionToken?.fill(0)
                appLockSessionToken = token
                _appLockEnabled.value = true
                _appLockUnlocked.value = true
                _appLockAutoLockBg.value = alm.isAutoLockOnBackground()
                withContext(Dispatchers.Main) { onDone() }
            }.onFailure {
                _appLockError.value = "Could not set App Lock PIN."
            }
            _appLockBusy.value = false
        }
    }

    fun unlockAppWithPin(pin: String, wrongMsg: String) {
        val alm = activeAppLockKeyManager.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _appLockBusy.value = true
            _appLockError.value = null
            val (res, token) = alm.verifyPin(pin)
            when (res) {
                is AppLockKeyManager.UnlockResult.Success -> {
                    appLockSessionToken?.fill(0)
                    appLockSessionToken = token
                    _appLockLockoutSeconds.value = 0
                    _appLockUnlocked.value = true
                }
                is AppLockKeyManager.UnlockResult.WrongCredential -> {
                    _appLockError.value = wrongMsg
                }
                is AppLockKeyManager.UnlockResult.LockedOut -> {
                    _appLockLockoutSeconds.value = res.waitSeconds
                }
            }
            _appLockBusy.value = false
        }
    }

    fun changeAppLockPin(
        currentPin: String,
        newPin: String,
        wrongCurrentMsg: String,
        invalidMsg: String,
        onResult: (errorMsg: String?) -> Unit
    ) {
        val alm = activeAppLockKeyManager.value ?: run {
            onResult(wrongCurrentMsg)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _appLockBusy.value = true
            val res = alm.changePin(currentPin, newPin)
            _appLockBusy.value = false
            val err = when (res) {
                is AppLockKeyManager.ChangePinResult.Success -> {
                    _appLockLockoutSeconds.value = 0
                    null
                }
                is AppLockKeyManager.ChangePinResult.WrongCurrentPin -> wrongCurrentMsg
                is AppLockKeyManager.ChangePinResult.InvalidNewPin -> invalidMsg
                is AppLockKeyManager.ChangePinResult.LockedOut -> {
                    _appLockLockoutSeconds.value = res.waitSeconds
                    "Too many tries. Wait ${res.waitSeconds}s"
                }
            }
            withContext(Dispatchers.Main) { onResult(err) }
        }
    }

    fun disableAppLock(
        currentPin: String,
        wrongCurrentMsg: String,
        onResult: (errorMsg: String?) -> Unit
    ) {
        val alm = activeAppLockKeyManager.value ?: run {
            onResult(wrongCurrentMsg)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _appLockBusy.value = true
            val res = alm.disableWithPin(currentPin)
            _appLockBusy.value = false
            val err = when (res) {
                is AppLockKeyManager.UnlockResult.Success -> {
                    appLockSessionToken?.fill(0)
                    appLockSessionToken = null
                    _appLockEnabled.value = false
                    _appLockFingerprintEnabled.value = false
                    _appLockUnlocked.value = true
                    _appLockLockoutSeconds.value = 0
                    null
                }
                is AppLockKeyManager.UnlockResult.WrongCredential -> wrongCurrentMsg
                is AppLockKeyManager.UnlockResult.LockedOut -> {
                    _appLockLockoutSeconds.value = res.waitSeconds
                    "Too many tries. Wait ${res.waitSeconds}s"
                }
            }
            withContext(Dispatchers.Main) { onResult(err) }
        }
    }

    fun lockApp() {
        if (!_appLockEnabled.value) return
        appLockSessionToken?.fill(0)
        appLockSessionToken = null
        _appLockError.value = null
        _appLockUnlocked.value = false
    }

    fun setAppLockAutoLockBg(enabled: Boolean) {
        val alm = activeAppLockKeyManager.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            alm.setAutoLockOnBackground(enabled)
            _appLockAutoLockBg.value = enabled
        }
    }

    fun getAppLockTokenCopyForBiometric(): ByteArray? = appLockSessionToken?.copyOf()

    suspend fun getAppLockBiometricBlob(): ByteArray? =
        activeAppLockKeyManager.value?.getBiometricWrappedToken()

    fun saveAppLockBiometricBlob(blob: ByteArray) {
        val alm = activeAppLockKeyManager.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            alm.saveBiometricToken(blob)
            _appLockFingerprintEnabled.value = true
        }
    }

    fun disableAppLockFingerprint() {
        val alm = activeAppLockKeyManager.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            alm.disableFingerprint()
            _appLockFingerprintEnabled.value = false
        }
    }

    fun unlockAppWithBiometricToken(decryptedToken: ByteArray, onInvalid: () -> Unit = {}) {
        val alm = activeAppLockKeyManager.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            if (alm.verifyBiometricToken(decryptedToken)) {
                appLockSessionToken?.fill(0)
                appLockSessionToken = decryptedToken.copyOf()
                _appLockLockoutSeconds.value = 0
                _appLockError.value = null
                _appLockUnlocked.value = true
            } else {
                alm.disableFingerprint()
                _appLockFingerprintEnabled.value = false
                withContext(Dispatchers.Main) { onInvalid() }
            }
        }
    }

    fun setupVaultPin(pin: String) {
        val km = activeVaultKeyManager.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _vaultBusy.value = true
            _vaultError.value = null
            try {
                val res = km.setupVault(pin)
                vaultMasterKey?.fill(0)
                vaultMasterKey = res.masterKeyBytes
                _vaultConfigured.value = true
                _vaultRecoveryCode.value = res.recoveryCode
            } catch (_: Exception) {
                _vaultError.value = "Could not create Vault PIN."
            } finally {
                _vaultBusy.value = false
            }
        }
    }

    fun confirmRecoverySaved() {
        _vaultRecoveryCode.value = null
        if (vaultMasterKey != null) {
            _vaultUnlocked.value = true
        }
    }

    fun unlockVaultWithPin(pin: String, wrongMsg: String) {
        val km = activeVaultKeyManager.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _vaultBusy.value = true
            _vaultError.value = null
            when (val res = km.unlockWithPin(pin)) {
                is VaultKeyManager.UnlockResult.Success -> {
                    vaultMasterKey?.fill(0)
                    vaultMasterKey = res.masterKeyBytes
                    _vaultLockoutSeconds.value = 0
                    _vaultUnlocked.value = true
                }
                is VaultKeyManager.UnlockResult.WrongCredential -> {
                    _vaultError.value = wrongMsg
                }
                is VaultKeyManager.UnlockResult.LockedOut -> {
                    _vaultLockoutSeconds.value = res.waitSeconds
                }
            }
            _vaultBusy.value = false
        }
    }

    fun unlockVaultWithRecovery(code: String, wrongMsg: String) {
        val km = activeVaultKeyManager.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _vaultBusy.value = true
            _vaultError.value = null
            when (val res = km.unlockWithRecoveryCode(code)) {
                is VaultKeyManager.UnlockResult.Success -> {
                    vaultMasterKey?.fill(0)
                    vaultMasterKey = res.masterKeyBytes
                    _vaultLockoutSeconds.value = 0
                    _vaultUnlocked.value = true
                }
                is VaultKeyManager.UnlockResult.WrongCredential -> {
                    _vaultError.value = wrongMsg
                }
                is VaultKeyManager.UnlockResult.LockedOut -> {
                    _vaultLockoutSeconds.value = res.waitSeconds
                }
            }
            _vaultBusy.value = false
        }
    }

    fun lockVault() {
        vaultMasterKey?.fill(0)
        vaultMasterKey = null
        _vaultUnlocked.value = false
        _vaultRecoveryCode.value = null
        _vaultError.value = null
        activeVaultManager.value?.clearPreviewCache()
    }

    suspend fun decryptVaultPreview(entry: VaultItemEntity): File? {
        val key = vaultMasterKey ?: return null
        val manager = activeVaultManager.value ?: return null
        return manager.decryptToTempFile(entry, key)
    }

    fun createVaultAlbum(name: String) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch { repo.createVaultAlbum(name) }
    }

    suspend fun prepareHideToVault(items: List<MediaItem>): PrepareVaultResult {
        val manager = activeVaultManager.value ?: return PrepareVaultResult.Failed
        val key = vaultMasterKey ?: return PrepareVaultResult.VaultLocked
        return manager.prepareEncryptedCopies(
            items = items,
            masterKeyBytes = key,
            onProgress = { _vaultEncryptProgress.value = it }
        )
    }

    fun buildVaultDeleteRequest(uris: List<Uri>): PendingIntent? =
        activeVaultManager.value?.buildDeleteRequest(uris)

    fun confirmHideToVault(entries: List<VaultItemEntity>, onDone: () -> Unit) {
        val manager = activeVaultManager.value ?: return
        viewModelScope.launch {
            manager.markLockedAfterDeleteApproved(entries)
            _selectedIds.value = emptySet()
            reloadMedia()
            onDone()
        }
    }

    fun cancelHideToVault(entries: List<VaultItemEntity>) {
        val manager = activeVaultManager.value ?: return
        viewModelScope.launch { manager.discardPendingCopies(entries) }
    }

    fun moveOutFromVault(entry: VaultItemEntity, onDone: (Int) -> Unit) {
        val manager = activeVaultManager.value ?: return
        val key = vaultMasterKey ?: return
        viewModelScope.launch {
            val count = manager.moveOutToPhotos(listOf(entry), key)
            if (count > 0) reloadMedia()
            withContext(Dispatchers.Main) { onDone(count) }
        }
    }

    fun setAutoEncryptNewItems(enabled: Boolean) {
        viewModelScope.launch { activeRepository.value?.setAutoEncryptNewItems(enabled) }
    }

    fun setEncryptCamera(enabled: Boolean) {
        viewModelScope.launch { activeRepository.value?.setEncryptCamera(enabled) }
    }

    fun setEncryptWhatsApp(enabled: Boolean) {
        viewModelScope.launch { activeRepository.value?.setEncryptWhatsApp(enabled) }
    }

    fun setEncryptDownloads(enabled: Boolean) {
        viewModelScope.launch { activeRepository.value?.setEncryptDownloads(enabled) }
    }

    fun setRemoveOriginalsAfterBackup(afterBackup: Boolean) {
        viewModelScope.launch { activeRepository.value?.setRemoveOriginalsAfterBackup(afterBackup) }
    }

    // --- Phase 5: Clean up & New photos ---

    fun runCleanupScan() {
        val snapshot = _allLoadedItems.value
        cleanupJob?.cancel()
        cleanupJob = viewModelScope.launch {
            _isScanningCleanup.value = true
            _cleanupScanDone.value = 0
            _cleanupScanTotal.value = snapshot.size
            val result = CleanupScanner.scanMedia(
                context = getApplication(),
                items = snapshot,
                onProgress = { done, total ->
                    _cleanupScanDone.value = done
                    _cleanupScanTotal.value = total
                }
            )
            _cleanupResult.value = result
            _isScanningCleanup.value = false
        }
    }

    fun setAutoCleanExactCopies(enabled: Boolean) {
        viewModelScope.launch { activeRepository.value?.setAutoCleanExactCopies(enabled) }
    }

    fun dismissEventSuggestion(fingerprint: String) {
        viewModelScope.launch { activeRepository.value?.dismissEventSuggestion(fingerprint) }
    }

    fun createAlbumFromSuggestion(name: String, items: List<MediaItem>, onCreated: (Int) -> Unit = {}) {
        val repo = activeRepository.value ?: return
        viewModelScope.launch {
            val newId = repo.createAlbum(name) ?: return@launch
            repo.addItemsToAlbum(newId, items)
            withContext(Dispatchers.Main) { onCreated(items.size) }
        }
    }

    // --- Phase 7: App icon & Encrypted Backup ---

    fun setAppIconOption(option: AppIconOption) {
        viewModelScope.launch { activeRepository.value?.setAppIconOption(option) }
    }

    suspend fun createEncryptedBackup(
        targetUri: Uri,
        passphrase: String,
        fileNameHint: String
    ): BackupResult {
        val repo = activeRepository.value
            ?: return BackupResult.Failed("Encrypted storage is not ready yet.")
        val manager = EncryptedBackupManager(getApplication(), repo)
        return manager.createBackup(
            targetUri = targetUri,
            passphrase = passphrase,
            vaultMasterKey = vaultMasterKey,
            fileNameHint = fileNameHint
        )
    }

    suspend fun restoreEncryptedBackup(
        sourceUri: Uri,
        passphrase: String
    ): RestoreResult {
        val repo = activeRepository.value
            ?: return RestoreResult.Failed("Encrypted storage is not ready yet.")
        val manager = EncryptedBackupManager(getApplication(), repo)
        val result = manager.restoreBackup(
            sourceUri = sourceUri,
            passphrase = passphrase,
            vaultMasterKey = vaultMasterKey
        )
        if (result is RestoreResult.Success) {
            reloadMedia()
        }
        return result
    }

    override fun onCleared() {
        super.onCleared()
        stopMediaObserver()
        cleanupJob?.cancel()
        shareManager.stopAll()
        appLockSessionToken?.fill(0)
        appLockSessionToken = null
        lockVault()
    }

    class Factory(
        private val application: Application,
        private val container: MemoryAppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MemoryViewModel(application, container) as T
        }
    }
}
