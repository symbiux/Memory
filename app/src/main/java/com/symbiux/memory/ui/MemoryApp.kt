package com.symbiux.memory.ui

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.symbiux.memory.data.StorageState
import com.symbiux.memory.data.albums.AutoAlbumType
import com.symbiux.memory.data.db.TrashItemEntity
import com.symbiux.memory.data.media.MediaItem
import com.symbiux.memory.data.media.MediaPermissionHelper
import com.symbiux.memory.data.security.BiometricAuthHelper
import com.symbiux.memory.data.security.BiometricAvailability
import com.symbiux.memory.data.share.ShareAppHelper
import com.symbiux.memory.data.trash.PrepareTrashResult
import com.symbiux.memory.data.db.VaultItemEntity
import com.symbiux.memory.data.vault.PrepareVaultResult
import com.symbiux.memory.debug.DebugToolsProvider
import com.symbiux.memory.ui.components.FloatingBottomBar
import com.symbiux.memory.ui.components.MemoryMessageBanner
import com.symbiux.memory.ui.components.MemoryTab
import com.symbiux.memory.ui.components.rememberMemoryMessageState
import com.symbiux.memory.ui.screens.AboutScreen
import com.symbiux.memory.ui.screens.AlbumDetailScreen
import com.symbiux.memory.ui.screens.AlbumPickerSheet
import com.symbiux.memory.ui.screens.AlbumsScreen
import com.symbiux.memory.ui.screens.AppIconScreen
import com.symbiux.memory.ui.screens.AppLockScreen
import com.symbiux.memory.ui.screens.AppLockScreenMode
import com.symbiux.memory.ui.screens.AppPermissionsScreen
import com.symbiux.memory.ui.screens.AppSettingsScreen
import com.symbiux.memory.ui.screens.CleanUpScreen
import com.symbiux.memory.ui.screens.CustomizeScreen
import com.symbiux.memory.ui.screens.DatabaseErrorScreen
import com.symbiux.memory.ui.screens.EncryptedBackupScreen
import com.symbiux.memory.ui.screens.EncryptionSettingsScreen
import com.symbiux.memory.ui.screens.FingerprintSettingsScreen
import com.symbiux.memory.ui.screens.FirstTimeGuideScreen
import com.symbiux.memory.ui.screens.GalleryScreen
import com.symbiux.memory.ui.screens.LicencesScreen
import com.symbiux.memory.ui.screens.MediaViewerScreen
import com.symbiux.memory.ui.screens.NewPhotosScreen
import com.symbiux.memory.ui.screens.OpenAlbum
import com.symbiux.memory.ui.screens.PhotoEditorScreen
import com.symbiux.memory.ui.screens.QrScannerScreen
import com.symbiux.memory.ui.screens.ReceiveScreen
import com.symbiux.memory.ui.screens.SecuritySettingsScreen
import com.symbiux.memory.ui.screens.SettingsAndAboutScreen
import com.symbiux.memory.ui.screens.ShareAppScreen
import com.symbiux.memory.ui.screens.ShareTabScreen
import com.symbiux.memory.ui.screens.TransferProgressScreen
import com.symbiux.memory.ui.screens.TrashScreen
import com.symbiux.memory.ui.screens.VaultScreen
import com.symbiux.memory.ui.screens.VaultSettingsScreen
import com.symbiux.memory.ui.screens.VaultUnlockScreen
import com.symbiux.memory.ui.screens.VideoEditorScreen
import com.symbiux.memory.ui.theme.CustomizeSettings
import com.symbiux.memory.ui.theme.MemoryTheme
import kotlinx.coroutines.launch

// Screen states for Phase 5.
enum class AppRoute {
    HOME,
    ALBUM_DETAIL,
    CLEAN_UP,
    NEW_PHOTOS,
    RECEIVE,
    QR_SCAN,
    TRANSFER,
    SHARE_APP,
    VAULT_UNLOCK,
    VAULT_HOME,
    VAULT_SETTINGS,
    ENCRYPTION,
    BACKUP,
    PERMISSIONS,
    SETTINGS,
    APP_SETTINGS,
    SECURITY,
    APP_LOCK_FINGERPRINT,
    APP_LOCK_SETUP,
    CUSTOMIZE,
    APP_ICON,
    TRASH,
    ABOUT,
    LICENCES,
    DEBUG_NEARBY
}

@Composable
fun MemoryApp(viewModel: MemoryViewModel) {
    val storageState by viewModel.storageState.collectAsStateWithLifecycle()
    val customize by viewModel.customizeSettings.collectAsStateWithLifecycle()
    val onboardingCompleted by viewModel.onboardingCompleted.collectAsStateWithLifecycle()
    val onboardingStep by viewModel.onboardingStep.collectAsStateWithLifecycle()

    val appLockReady by viewModel.appLockReady.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.refreshMediaAccess()
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    MemoryTheme(themeMode = customize.themeMode, accent = customize.accentOption) {
        when (val state = storageState) {
            is StorageState.Loading -> LoadingScreen()
            is StorageState.Error -> DatabaseErrorScreen(
                reason = state.reason,
                onRetry = viewModel::retryStorageOpen
            )
            is StorageState.Ready -> {
                if (!appLockReady) {
                    LoadingScreen()
                } else {
                    when (onboardingCompleted) {
                        null -> LoadingScreen()
                        false -> FirstTimeGuideScreen(
                            currentStep = onboardingStep,
                            onStepChange = viewModel::setOnboardingStep,
                            onComplete = {
                                viewModel.completeOnboarding()
                                viewModel.refreshMediaAccess()
                            },
                            onPermissionResult = viewModel::refreshMediaAccess
                        )
                        true -> MemoryMainContent(viewModel = viewModel, customize = customize)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemoryMainContent(
    viewModel: MemoryViewModel,
    customize: CustomizeSettings
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val testNote by viewModel.testNote.collectAsStateWithLifecycle()
    val checkEntryCount by viewModel.checkEntryCount.collectAsStateWithLifecycle()
    val accessState by viewModel.accessState.collectAsStateWithLifecycle()
    val allItems by viewModel.allLoadedItems.collectAsStateWithLifecycle()
    val visibleItems by viewModel.visibleItems.collectAsStateWithLifecycle()
    val mediaCounts by viewModel.mediaCounts.collectAsStateWithLifecycle()
    val favouriteIds by viewModel.favouriteIds.collectAsStateWithLifecycle()
    val placeNames by viewModel.placeNames.collectAsStateWithLifecycle()
    val autoAlbums by viewModel.autoAlbums.collectAsStateWithLifecycle()
    val customAlbums by viewModel.customAlbums.collectAsStateWithLifecycle()
    val albumItemsMap by viewModel.albumItemsMap.collectAsStateWithLifecycle()
    val citiesMap by viewModel.citiesMap.collectAsStateWithLifecycle()
    val activeTrashItems by viewModel.activeTrashItems.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val vaultConfigured by viewModel.vaultConfigured.collectAsStateWithLifecycle()
    val vaultUnlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()
    val vaultBusy by viewModel.vaultBusy.collectAsStateWithLifecycle()
    val vaultError by viewModel.vaultError.collectAsStateWithLifecycle()
    val vaultLockoutSeconds by viewModel.vaultLockoutSeconds.collectAsStateWithLifecycle()
    val vaultRecoveryCode by viewModel.vaultRecoveryCode.collectAsStateWithLifecycle()
    val vaultAlbums by viewModel.vaultAlbums.collectAsStateWithLifecycle()
    val vaultLockedItems by viewModel.vaultLockedItems.collectAsStateWithLifecycle()
    val vaultEncryptProgress by viewModel.vaultEncryptProgress.collectAsStateWithLifecycle()
    val vaultFingerprintEnabled by viewModel.vaultFingerprintEnabled.collectAsStateWithLifecycle()
    val vaultAutoLockBg by viewModel.vaultAutoLockBg.collectAsStateWithLifecycle()
    val appLockEnabled by viewModel.appLockEnabled.collectAsStateWithLifecycle()
    val appLockUnlocked by viewModel.appLockUnlocked.collectAsStateWithLifecycle()
    val appLockBusy by viewModel.appLockBusy.collectAsStateWithLifecycle()
    val appLockError by viewModel.appLockError.collectAsStateWithLifecycle()
    val appLockLockoutSeconds by viewModel.appLockLockoutSeconds.collectAsStateWithLifecycle()
    val appLockFingerprintEnabled by viewModel.appLockFingerprintEnabled.collectAsStateWithLifecycle()
    val appLockAutoLockBg by viewModel.appLockAutoLockBg.collectAsStateWithLifecycle()
    val encryptionSettings by viewModel.encryptionSettings.collectAsStateWithLifecycle()
    val cleanupResult by viewModel.cleanupResult.collectAsStateWithLifecycle()
    val isScanningCleanup by viewModel.isScanningCleanup.collectAsStateWithLifecycle()
    val cleanupScanDone by viewModel.cleanupScanDone.collectAsStateWithLifecycle()
    val cleanupScanTotal by viewModel.cleanupScanTotal.collectAsStateWithLifecycle()
    val autoCleanExactCopies by viewModel.autoCleanExactCopies.collectAsStateWithLifecycle()
    val eventSuggestions by viewModel.eventSuggestions.collectAsStateWithLifecycle()
    val appIconOption by viewModel.appIconOption.collectAsStateWithLifecycle()
    val lastBackupMillis by viewModel.lastBackupMillis.collectAsStateWithLifecycle()
    val lastBackupCount by viewModel.lastBackupCount.collectAsStateWithLifecycle()
    val activeFilter by viewModel.activeFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
    val isLoadingMedia by viewModel.isLoadingMedia.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val hasMorePages by viewModel.hasMorePages.collectAsStateWithLifecycle()
    val shareQueue by viewModel.shareQueue.collectAsStateWithLifecycle()
    val nearbyPhones by viewModel.nearbyPhones.collectAsStateWithLifecycle()
    val isDiscoveringPhones by viewModel.isDiscoveringPhones.collectAsStateWithLifecycle()
    val activeReceiveSession by viewModel.activeReceiveSession.collectAsStateWithLifecycle()
    val transferState by viewModel.transferState.collectAsStateWithLifecycle()

    val fragmentActivity = context as? FragmentActivity
    val biometricAvailability = remember(context) { BiometricAuthHelper.availability(context) }

    var hasNearbyPermissions by remember { mutableStateOf(viewModel.shareManager.hasPermissions()) }
    val nearbyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasNearbyPermissions = grants.values.all { it }
        if (hasNearbyPermissions) {
            viewModel.startNearbyDiscovery()
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(MemoryTab.PHOTOS) }
    val backStack = remember { mutableStateListOf(AppRoute.HOME) }
    val openAlbumStack = remember { mutableStateListOf<OpenAlbum>() }
    val currentRoute = backStack.lastOrNull() ?: AppRoute.HOME
    val openAlbum = openAlbumStack.lastOrNull()
    var showAlbumPicker by remember { mutableStateOf(false) }

    fun navigateTo(route: AppRoute) {
        if (backStack.lastOrNull() != route) {
            backStack.add(route)
        }
    }

    fun navigateBack() {
        if (currentRoute == AppRoute.ALBUM_DETAIL && openAlbumStack.size > 1) {
            openAlbumStack.removeAt(openAlbumStack.lastIndex)
            return
        }
        if (currentRoute == AppRoute.ALBUM_DETAIL && openAlbumStack.isNotEmpty()) {
            openAlbumStack.removeAt(openAlbumStack.lastIndex)
        }
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun popVaultScreens() {
        backStack.removeAll {
            it == AppRoute.VAULT_UNLOCK || it == AppRoute.VAULT_HOME || it == AppRoute.VAULT_SETTINGS
        }
        if (backStack.isEmpty()) backStack.add(AppRoute.HOME)
    }

    var viewerOpen by remember { mutableStateOf(false) }
    var viewerItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var viewerStartIndex by remember { mutableIntStateOf(0) }
    var viewerStartMediaId by remember { mutableStateOf<Long?>(null) }
    var viewerSourceBounds by remember { mutableStateOf<Rect?>(null) }
    var editingItem by remember { mutableStateOf<MediaItem?>(null) }

    val messageState = rememberMemoryMessageState()
    val undoLabel = stringResource(R.string.action_undo)

    // Pending Trash entries waiting for the user's answer on Android's system delete prompt.
    var pendingTrashEntries by remember { mutableStateOf<List<TrashItemEntity>>(emptyList()) }

    val deleteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val entries = pendingTrashEntries
        pendingTrashEntries = emptyList()
        if (entries.isEmpty()) return@rememberLauncherForActivityResult

        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.confirmTrashMove(entries) {
                viewerOpen = false
                messageState.show(
                    text = context.getString(R.string.trash_moved_msg, entries.size),
                    actionLabel = undoLabel,
                    onAction = {
                        viewModel.restoreTrashItems(entries) { restored ->
                            if (restored > 0) {
                                messageState.show(context.getString(R.string.trash_restored_msg, restored))
                            }
                        }
                    }
                )
            }
        } else {
            // User refused or cancelled -> delete temporary copies and keep originals safe!
            viewModel.cancelTrashMove(entries)
            messageState.show(context.getString(R.string.trash_cancelled_msg))
        }
    }

    // Pending Vault entries waiting for user approval on Android's system delete prompt.
    var pendingVaultEntries by remember { mutableStateOf<List<VaultItemEntity>>(emptyList()) }
    val hideRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val entries = pendingVaultEntries
        pendingVaultEntries = emptyList()
        if (entries.isEmpty()) return@rememberLauncherForActivityResult
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.confirmHideToVault(entries) {
                messageState.show(context.getString(R.string.vault_moved_in_msg, entries.size))
            }
        } else {
            viewModel.cancelHideToVault(entries)
            messageState.show(context.getString(R.string.trash_cancelled_msg))
        }
    }

    var pendingHideAfterUnlock by remember { mutableStateOf<List<MediaItem>>(emptyList()) }

    fun openVaultFlow() {
        viewModel.refreshVaultStatus()
        navigateTo(if (vaultUnlocked) AppRoute.VAULT_HOME else AppRoute.VAULT_UNLOCK)
    }

    fun triggerVaultBiometricUnlock() {
        val activity = fragmentActivity ?: run {
            messageState.show(context.getString(R.string.app_lock_fp_unavailable))
            return
        }
        scope.launch {
            val blob = viewModel.getVaultBiometricBlob()
            if (blob == null) {
                viewModel.disableVaultFingerprint()
                messageState.show(context.getString(R.string.app_lock_fp_invalidated))
                return@launch
            }
            BiometricAuthHelper.authenticateAndDecrypt(
                activity = activity,
                alias = BiometricAuthHelper.ALIAS_VAULT_BIO,
                title = context.getString(R.string.vault_unlock_title),
                subtitle = context.getString(R.string.vault_use_fingerprint),
                negativeLabel = context.getString(R.string.action_cancel),
                blob = blob,
                onSuccess = { key -> viewModel.unlockVaultWithBiometricKey(key) },
                onKeyInvalidated = {
                    viewModel.disableVaultFingerprint()
                    messageState.show(context.getString(R.string.app_lock_fp_invalidated))
                },
                onError = { msg -> messageState.show(msg) }
            )
        }
    }

    fun triggerAppLockBiometricUnlock() {
        val activity = fragmentActivity ?: run {
            messageState.show(context.getString(R.string.app_lock_fp_unavailable))
            return
        }
        scope.launch {
            val blob = viewModel.getAppLockBiometricBlob()
            if (blob == null) {
                viewModel.disableAppLockFingerprint()
                messageState.show(context.getString(R.string.app_lock_fp_invalidated))
                return@launch
            }
            BiometricAuthHelper.authenticateAndDecrypt(
                activity = activity,
                alias = BiometricAuthHelper.ALIAS_APP_LOCK_BIO,
                title = context.getString(R.string.app_lock_unlock_title),
                subtitle = context.getString(R.string.app_lock_use_fingerprint),
                negativeLabel = context.getString(R.string.action_cancel),
                blob = blob,
                onSuccess = { token ->
                    viewModel.unlockAppWithBiometricToken(token) {
                        messageState.show(context.getString(R.string.app_lock_fp_invalidated))
                    }
                },
                onKeyInvalidated = {
                    viewModel.disableAppLockFingerprint()
                    messageState.show(context.getString(R.string.app_lock_fp_invalidated))
                },
                onError = { msg -> messageState.show(msg) }
            )
        }
    }

    fun startHideToVaultFlow(targets: List<MediaItem>) {
        if (targets.isEmpty()) return
        if (!vaultUnlocked) {
            pendingHideAfterUnlock = targets
            viewModel.refreshVaultStatus()
            navigateTo(AppRoute.VAULT_UNLOCK)
            return
        }
        scope.launch {
            when (val prep = viewModel.prepareHideToVault(targets)) {
                is PrepareVaultResult.VaultLocked -> {
                    pendingHideAfterUnlock = targets
                    navigateTo(AppRoute.VAULT_UNLOCK)
                }
                is PrepareVaultResult.NotEnoughSpace -> {
                    messageState.show(context.getString(R.string.trash_not_enough_space))
                }
                is PrepareVaultResult.Failed -> {
                    messageState.show(context.getString(R.string.vault_encrypt_failed))
                }
                is PrepareVaultResult.Ready -> {
                    val intent = runCatching { viewModel.buildVaultDeleteRequest(targets.map { it.uri }) }.getOrNull()
                    if (intent == null) {
                        viewModel.cancelHideToVault(prep.entries)
                        messageState.show(context.getString(R.string.vault_encrypt_failed))
                    } else {
                        pendingVaultEntries = prep.entries
                        runCatching {
                            hideRequestLauncher.launch(IntentSenderRequest.Builder(intent.intentSender).build())
                        }.onFailure {
                            pendingVaultEntries = emptyList()
                            viewModel.cancelHideToVault(prep.entries)
                            messageState.show(context.getString(R.string.trash_cancelled_msg))
                        }
                    }
                }
            }
        }
    }

    // Automatically open Vault home once unlocked (and trigger queued Hide if any).
    LaunchedEffect(vaultUnlocked) {
        if (vaultUnlocked && currentRoute == AppRoute.VAULT_UNLOCK) {
            val queued = pendingHideAfterUnlock
            pendingHideAfterUnlock = emptyList()
            backStack.remove(AppRoute.VAULT_UNLOCK)
            if (queued.isNotEmpty()) {
                startHideToVaultFlow(queued)
            } else {
                navigateTo(AppRoute.VAULT_HOME)
            }
        }
        if (!vaultUnlocked && (currentRoute == AppRoute.VAULT_HOME || currentRoute == AppRoute.VAULT_SETTINGS)) {
            popVaultScreens()
        }
    }

    fun startSafeTrashFlow(targets: List<MediaItem>) {
        if (targets.isEmpty()) return
        scope.launch {
            when (val prep = viewModel.prepareTrashMove(targets)) {
                is PrepareTrashResult.NotEnoughSpace -> {
                    messageState.show(context.getString(R.string.trash_not_enough_space))
                }
                is PrepareTrashResult.CopyOrVerifyFailed -> {
                    messageState.show(context.getString(R.string.trash_copy_failed))
                }
                is PrepareTrashResult.Ready -> {
                    val uris = targets.map { it.uri }
                    val intent = runCatching { viewModel.buildDeleteRequest(uris) }.getOrNull()
                    if (intent == null) {
                        viewModel.cancelTrashMove(prep.entries)
                        messageState.show(context.getString(R.string.trash_copy_failed))
                    } else {
                        pendingTrashEntries = prep.entries
                        runCatching {
                            deleteRequestLauncher.launch(IntentSenderRequest.Builder(intent.intentSender).build())
                        }.onFailure {
                            pendingTrashEntries = emptyList()
                            viewModel.cancelTrashMove(prep.entries)
                            messageState.show(context.getString(R.string.trash_cancelled_msg))
                        }
                    }
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshMediaAccess()
    }

    val isSelectionActive = selectedIds.isNotEmpty() && currentRoute == AppRoute.HOME && selectedTab == MemoryTab.PHOTOS

    Box(modifier = Modifier.fillMaxSize()) {
        when (currentRoute) {
            AppRoute.HOME -> {
                BackHandler(enabled = !isSelectionActive && selectedTab != MemoryTab.PHOTOS) {
                    selectedTab = MemoryTab.PHOTOS
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    when (selectedTab) {
                        MemoryTab.PHOTOS -> GalleryScreen(
                            accessState = accessState,
                            items = visibleItems,
                            counts = mediaCounts,
                            favouriteIds = favouriteIds,
                            placeNames = placeNames,
                            activeFilter = activeFilter,
                            searchQuery = searchQuery,
                            customize = customize,
                            selectedIds = selectedIds,
                            isLoading = isLoadingMedia,
                            isLoadingMore = isLoadingMore,
                            hasMorePages = hasMorePages,
                            onRequestAccess = {
                                permissionLauncher.launch(MediaPermissionHelper.permissionsToRequest())
                            },
                            onFilterChange = viewModel::setFilter,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onLoadMore = viewModel::loadNextPage,
                            onOpenSettings = { navigateTo(AppRoute.SETTINGS) },
                            onOpenItem = { index, bounds ->
                                viewerItems = visibleItems
                                viewerStartIndex = index
                                viewerStartMediaId = visibleItems.getOrNull(index)?.id
                                viewerSourceBounds = bounds
                                viewerOpen = true
                            },
                            onOpenMediaItem = { item, orderedItems, bounds ->
                                val resolvedIndex = orderedItems.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                viewerItems = orderedItems
                                viewerStartIndex = resolvedIndex
                                viewerStartMediaId = item.id
                                viewerSourceBounds = bounds
                                viewerOpen = true
                            },
                            onSelectionChange = viewModel::setSelectedIds,
                            onSelectionShareAnotherPhone = {
                                val targets = allItems.filter { it.id in selectedIds }
                                viewModel.setShareQueue(targets)
                                viewModel.clearSelection()
                                selectedTab = MemoryTab.SHARE
                                if (hasNearbyPermissions) viewModel.startNearbyDiscovery()
                            },
                            onSelectionShareOtherApps = {
                                val targets = allItems.filter { it.id in selectedIds }
                                ShareAppHelper.launchShareMedia(
                                    context,
                                    targets,
                                    context.getString(R.string.share_other_apps_button)
                                )
                            },
                            onSelectionAddToAlbum = { showAlbumPicker = true },
                            onSelectionHide = {
                                val targets = allItems.filter { it.id in selectedIds }
                                startHideToVaultFlow(targets)
                            },
                            onSelectionFavourite = {
                                val count = selectedIds.size
                                viewModel.favouriteSelectedItems()
                                messageState.show(context.getString(R.string.selection_fav_added_msg, count))
                            },
                            onSelectionDelete = {
                                val targets = allItems.filter { it.id in selectedIds }
                                startSafeTrashFlow(targets)
                            },
                            onPullOpenVault = { openVaultFlow() }
                        )
                        MemoryTab.ALBUMS -> AlbumsScreen(
                            autoAlbums = autoAlbums,
                            customAlbums = customAlbums,
                            albumItemsMap = albumItemsMap,
                            stories = stories,
                            trashCount = activeTrashItems.size,
                            cleanupIssueCount = cleanupResult.totalIssueCount,
                            newEventCount = eventSuggestions.size,
                            onOpenSettings = { navigateTo(AppRoute.SETTINGS) },
                            onOpenTrash = { navigateTo(AppRoute.TRASH) },
                            onOpenCleanUp = {
                                navigateTo(AppRoute.CLEAN_UP)
                                viewModel.runCleanupScan()
                            },
                            onOpenNewPhotos = { navigateTo(AppRoute.NEW_PHOTOS) },
                            onOpenAlbum = { target ->
                                openAlbumStack.clear()
                                openAlbumStack.add(target)
                                navigateTo(AppRoute.ALBUM_DETAIL)
                            },
                            onCreateAlbum = { name ->
                                viewModel.createAlbum(name)
                                messageState.show(context.getString(R.string.album_created_msg, name))
                            },
                            onRenameAlbum = { id, newName ->
                                viewModel.renameAlbum(id, newName)
                                messageState.show(context.getString(R.string.album_renamed_msg))
                            },
                            onMoveAlbum = viewModel::moveAlbum,
                            onDeleteAlbum = { id ->
                                viewModel.deleteAlbum(id)
                                messageState.show(context.getString(R.string.album_deleted_msg))
                            }
                        )
                        MemoryTab.SHARE -> {
                            DisposableEffect(hasNearbyPermissions) {
                                if (hasNearbyPermissions) viewModel.startNearbyDiscovery()
                                onDispose { viewModel.stopNearbyDiscovery() }
                            }
                            ShareTabScreen(
                                shareQueue = shareQueue,
                                nearbyPhones = nearbyPhones,
                                isDiscovering = isDiscoveringPhones,
                                hasNearbyPermissions = hasNearbyPermissions,
                                onRequestNearbyPermissions = {
                                    nearbyPermissionLauncher.launch(viewModel.shareManager.requiredPermissions())
                                },
                                onChangeSelection = {
                                    selectedTab = MemoryTab.PHOTOS
                                },
                                onSelectPhone = {
                                    if (shareQueue.isNotEmpty()) {
                                        navigateTo(AppRoute.QR_SCAN)
                                    } else {
                                        messageState.show(context.getString(R.string.share_none_selected_body))
                                    }
                                },
                                onScanQr = { navigateTo(AppRoute.QR_SCAN) },
                                onReceiveOnThisPhone = {
                                    viewModel.startReceiveSession()
                                    navigateTo(AppRoute.RECEIVE)
                                },
                                onShareOtherApps = {
                                    ShareAppHelper.launchShareMedia(
                                        context,
                                        shareQueue,
                                        context.getString(R.string.share_other_apps_button)
                                    )
                                },
                                onOpenShareApp = { navigateTo(AppRoute.SHARE_APP) },
                                onOpenSettings = { navigateTo(AppRoute.SETTINGS) }
                            )
                        }
                    }

                    // Hide the main tab pill while hold-to-select action bar is shown.
                    if (!isSelectionActive) {
                        FloatingBottomBar(
                            selectedTab = selectedTab,
                            onTabSelected = { selectedTab = it },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }

            AppRoute.ALBUM_DETAIL -> {
                val target = openAlbum
                if (target == null) {
                    LaunchedEffect(Unit) { navigateBack() }
                } else {
                    val isPlacesRoot = target is OpenAlbum.Auto && target.type == AutoAlbumType.PLACES
                    val detailItems = when (target) {
                        is OpenAlbum.Auto -> autoAlbums.firstOrNull { it.type == target.type }?.items.orEmpty()
                        is OpenAlbum.Custom -> albumItemsMap[target.albumId].orEmpty()
                        is OpenAlbum.City -> citiesMap.firstOrNull { it.first == target.cityName }?.second.orEmpty()
                        is OpenAlbum.Story -> stories.firstOrNull { it.id == target.storyId }?.items.orEmpty()
                    }
                    AlbumDetailScreen(
                        title = target.title,
                        items = detailItems,
                        cities = citiesMap,
                        showCityList = isPlacesRoot,
                        columns = customize.photosPerRow,
                        cornerStyle = customize.cornerStyle,
                        onOpenCity = { cityName ->
                            openAlbumStack.add(OpenAlbum.City(cityName))
                        },
                        onOpenItem = { idx ->
                            viewerItems = detailItems
                            viewerStartIndex = idx
                            viewerStartMediaId = detailItems.getOrNull(idx)?.id
                            viewerSourceBounds = null
                            viewerOpen = true
                        },
                        onOpenMediaItem = { item, orderedItems ->
                            val resolvedIndex = orderedItems.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                            viewerItems = orderedItems
                            viewerStartIndex = resolvedIndex
                            viewerStartMediaId = item.id
                            viewerSourceBounds = null
                            viewerOpen = true
                        },
                        onRemoveFromAlbum = if (target is OpenAlbum.Custom) {
                            { mediaId ->
                                viewModel.removeItemFromAlbum(target.albumId, mediaId)
                                messageState.show(context.getString(R.string.album_removed_msg))
                            }
                        } else null,
                        onBack = { navigateBack() }
                    )
                }
            }

            AppRoute.CLEAN_UP -> CleanUpScreen(
                scanResult = cleanupResult,
                isScanning = isScanningCleanup,
                scanDone = cleanupScanDone,
                scanTotal = cleanupScanTotal,
                autoCleanExactCopies = autoCleanExactCopies,
                onToggleAutoClean = { enabled ->
                    viewModel.setAutoCleanExactCopies(enabled)
                    messageState.show(
                        context.getString(
                            if (enabled) R.string.cleanup_auto_clean_on_msg else R.string.cleanup_auto_clean_off_msg
                        )
                    )
                },
                onRescan = viewModel::runCleanupScan,
                onMoveToTrash = { targets -> startSafeTrashFlow(targets) },
                onBack = { navigateBack() }
            )

            AppRoute.NEW_PHOTOS -> NewPhotosScreen(
                suggestions = eventSuggestions,
                onCreateAlbum = { name, items ->
                    viewModel.createAlbumFromSuggestion(name, items) { count ->
                        messageState.show(context.getString(R.string.new_photos_created_msg, name, count))
                    }
                },
                onDismissSuggestion = { suggestion ->
                    viewModel.dismissEventSuggestion(suggestion.fingerprint)
                    messageState.show(context.getString(R.string.new_photos_dismissed_msg))
                },
                onBack = { navigateBack() }
            )

            AppRoute.RECEIVE -> ReceiveScreen(
                session = activeReceiveSession,
                hasNearbyPermissions = hasNearbyPermissions,
                onRequestNearbyPermissions = {
                    nearbyPermissionLauncher.launch(viewModel.shareManager.requiredPermissions())
                },
                onRefreshSession = { viewModel.startReceiveSession() },
                onSeeTransfer = { navigateTo(AppRoute.TRANSFER) },
                onBack = {
                    viewModel.finishShareSession()
                    navigateBack()
                }
            )

            AppRoute.QR_SCAN -> QrScannerScreen(
                onSessionScanned = { session ->
                    if (viewModel.sendToSession(session)) {
                        navigateTo(AppRoute.TRANSFER)
                    } else {
                        messageState.show(context.getString(R.string.qr_scan_invalid))
                        navigateBack()
                    }
                },
                onInvalidCode = {
                    messageState.show(context.getString(R.string.qr_scan_invalid))
                },
                onBack = { navigateBack() }
            )

            AppRoute.TRANSFER -> TransferProgressScreen(
                state = transferState,
                previewItems = shareQueue,
                onCancel = {
                    viewModel.cancelShareTransfer()
                    backStack.removeAll { it == AppRoute.TRANSFER || it == AppRoute.QR_SCAN || it == AppRoute.RECEIVE }
                    if (backStack.isEmpty()) backStack.add(AppRoute.HOME)
                },
                onDone = {
                    viewModel.finishShareSession()
                    backStack.removeAll { it == AppRoute.TRANSFER || it == AppRoute.QR_SCAN || it == AppRoute.RECEIVE }
                    if (backStack.isEmpty()) backStack.add(AppRoute.HOME)
                }
            )

            AppRoute.SHARE_APP -> ShareAppScreen(
                onOpenNearbyUpdate = {
                    viewModel.startReceiveSession()
                    navigateTo(AppRoute.RECEIVE)
                },
                onShowMessage = { msg -> messageState.show(msg) },
                onBack = { navigateBack() }
            )

            AppRoute.VAULT_UNLOCK -> VaultUnlockScreen(
                isConfigured = vaultConfigured,
                isBusy = vaultBusy,
                errorMessage = vaultError,
                lockoutSeconds = vaultLockoutSeconds,
                generatedRecoveryCode = vaultRecoveryCode,
                fingerprintEnabled = vaultFingerprintEnabled && biometricAvailability == BiometricAvailability.AVAILABLE,
                onBiometricUnlock = { triggerVaultBiometricUnlock() },
                onSetupPin = viewModel::setupVaultPin,
                onConfirmRecoverySaved = viewModel::confirmRecoverySaved,
                onUnlockPin = { pin ->
                    viewModel.unlockVaultWithPin(pin, context.getString(R.string.vault_unlock_wrong))
                },
                onUnlockRecovery = { code ->
                    viewModel.unlockVaultWithRecovery(code, context.getString(R.string.vault_recovery_wrong))
                },
                onClearError = viewModel::clearVaultError,
                onClose = {
                    pendingHideAfterUnlock = emptyList()
                    navigateBack()
                }
            )

            AppRoute.VAULT_HOME -> VaultScreen(
                albums = vaultAlbums,
                lockedItems = vaultLockedItems,
                encryptProgress = vaultEncryptProgress,
                onDecryptPreview = viewModel::decryptVaultPreview,
                onCreateLockedAlbum = viewModel::createVaultAlbum,
                onMoveOutItem = { entry ->
                    viewModel.moveOutFromVault(entry) { restored ->
                        if (restored > 0) {
                            messageState.show(context.getString(R.string.vault_moved_out_msg, restored))
                        }
                    }
                },
                onAddPhotosAndVideos = {
                    selectedTab = MemoryTab.PHOTOS
                    backStack.clear()
                    backStack.add(AppRoute.HOME)
                },
                onOpenVaultSettings = { navigateTo(AppRoute.VAULT_SETTINGS) },
                onLockAndExit = {
                    viewModel.lockVault()
                    popVaultScreens()
                    messageState.show(context.getString(R.string.vault_locked_msg))
                }
            )

            AppRoute.VAULT_SETTINGS -> VaultSettingsScreen(
                fingerprintEnabled = vaultFingerprintEnabled,
                autoLockOnBackground = vaultAutoLockBg,
                isBusy = vaultBusy,
                onToggleFingerprint = { enable ->
                    if (!enable) {
                        viewModel.disableVaultFingerprint()
                    } else {
                        val activity = fragmentActivity
                        val masterKey = viewModel.getVaultMasterKeyCopyForBiometric()
                        when {
                            biometricAvailability != BiometricAvailability.AVAILABLE -> {
                                messageState.show(
                                    context.getString(
                                        if (biometricAvailability == BiometricAvailability.NONE_ENROLLED) {
                                            R.string.app_lock_fp_none_enrolled
                                        } else {
                                            R.string.app_lock_fp_unavailable
                                        }
                                    )
                                )
                            }
                            activity == null || masterKey == null -> {
                                messageState.show(context.getString(R.string.app_lock_fp_unavailable))
                            }
                            else -> {
                                BiometricAuthHelper.authenticateAndEncrypt(
                                    activity = activity,
                                    alias = BiometricAuthHelper.ALIAS_VAULT_BIO,
                                    title = context.getString(R.string.vault_fp_title),
                                    subtitle = context.getString(R.string.vault_fp_sub),
                                    negativeLabel = context.getString(R.string.action_cancel),
                                    plainBytes = masterKey,
                                    onSuccess = { blob ->
                                        masterKey.fill(0)
                                        viewModel.saveVaultBiometricBlob(blob)
                                    },
                                    onError = { msg ->
                                        masterKey.fill(0)
                                        messageState.show(msg)
                                    }
                                )
                            }
                        }
                    }
                },
                onToggleAutoLock = viewModel::setVaultAutoLockBg,
                onChangePin = { currentPin, newPin, onResult ->
                    viewModel.changeVaultPin(
                        currentPin = currentPin,
                        newPin = newPin,
                        wrongCurrentMsg = context.getString(R.string.pin_wrong_current_msg),
                        invalidMsg = context.getString(R.string.pin_invalid_msg)
                    ) { err ->
                        if (err == null) {
                            messageState.show(context.getString(R.string.pin_changed_msg))
                        }
                        onResult(err)
                    }
                },
                onLockImmediately = {
                    viewModel.lockVault()
                    popVaultScreens()
                    messageState.show(context.getString(R.string.vault_locked_msg))
                },
                onBack = { navigateBack() }
            )

            AppRoute.ENCRYPTION -> {
                val cameraCount = autoAlbums.firstOrNull { it.type == AutoAlbumType.CAMERA }?.items?.size ?: 0
                val whatsappCount = autoAlbums.firstOrNull { it.type == AutoAlbumType.WHATSAPP }?.items?.size ?: 0
                val downloadsCount = autoAlbums.firstOrNull { it.type == AutoAlbumType.DOWNLOADS }?.items?.size ?: 0
                EncryptionSettingsScreen(
                    settings = encryptionSettings,
                    encryptedCount = vaultLockedItems.size,
                    totalCount = mediaCounts.all + vaultLockedItems.size,
                    cameraCount = cameraCount,
                    whatsappCount = whatsappCount,
                    downloadsCount = downloadsCount,
                    onToggleAutoEncrypt = viewModel::setAutoEncryptNewItems,
                    onToggleCamera = viewModel::setEncryptCamera,
                    onToggleWhatsApp = viewModel::setEncryptWhatsApp,
                    onToggleDownloads = viewModel::setEncryptDownloads,
                    onSetRemoveAfterBackup = viewModel::setRemoveOriginalsAfterBackup,
                    onBack = { navigateBack() }
                )
            }

            AppRoute.BACKUP -> EncryptedBackupScreen(
                lastBackupMillis = lastBackupMillis,
                lastBackupCount = lastBackupCount,
                vaultUnlocked = vaultUnlocked,
                lockedVaultCount = vaultLockedItems.size,
                onCreateBackup = viewModel::createEncryptedBackup,
                onRestoreBackup = viewModel::restoreEncryptedBackup,
                onShowMessage = { msg -> messageState.show(msg) },
                onBack = { navigateBack() }
            )

            AppRoute.PERMISSIONS -> AppPermissionsScreen(
                onBack = { navigateBack() }
            )

            AppRoute.APP_ICON -> AppIconScreen(
                selectedIcon = appIconOption,
                onSelectIcon = { option ->
                    viewModel.setAppIconOption(option)
                    messageState.show(context.getString(R.string.app_icon_saved_msg, option.title))
                },
                onBack = { navigateBack() }
            )

            AppRoute.SETTINGS -> SettingsAndAboutScreen(
                trashCount = activeTrashItems.size,
                savedTestNote = testNote,
                checkEntryCount = checkEntryCount,
                lastBackupMillis = lastBackupMillis,
                lastBackupCount = lastBackupCount,
                onSaveTestNote = viewModel::saveTestNote,
                onOpenCustomize = { navigateTo(AppRoute.CUSTOMIZE) },
                onOpenCleanUp = {
                    navigateTo(AppRoute.CLEAN_UP)
                    viewModel.runCleanupScan()
                },
                onOpenNewPhotos = { navigateTo(AppRoute.NEW_PHOTOS) },
                onOpenTrash = { navigateTo(AppRoute.TRASH) },
                onOpenAppSettings = { navigateTo(AppRoute.APP_SETTINGS) },
                onOpenEncryption = { navigateTo(AppRoute.ENCRYPTION) },
                onOpenBackup = { navigateTo(AppRoute.BACKUP) },
                onOpenPermissions = { navigateTo(AppRoute.PERMISSIONS) },
                onOpenShareApp = { navigateTo(AppRoute.SHARE_APP) },
                onOpenAbout = { navigateTo(AppRoute.ABOUT) },
                onOpenDebugNearby = { navigateTo(AppRoute.DEBUG_NEARBY) },
                onBack = { navigateBack() },
                onShowMessage = { text, actionLabel, onAction ->
                    messageState.show(text, actionLabel, onAction)
                }
            )

            AppRoute.APP_SETTINGS -> AppSettingsScreen(
                appLockEnabled = appLockEnabled,
                onOpenSecurity = { navigateTo(AppRoute.SECURITY) },
                onOpenEncryption = { navigateTo(AppRoute.ENCRYPTION) },
                onOpenBackup = { navigateTo(AppRoute.BACKUP) },
                onOpenPermissions = { navigateTo(AppRoute.PERMISSIONS) },
                onBack = { navigateBack() }
            )

            AppRoute.SECURITY -> SecuritySettingsScreen(
                appLockEnabled = appLockEnabled,
                appLockFingerprintEnabled = appLockFingerprintEnabled,
                autoLockOnBackground = appLockAutoLockBg,
                onEnableAppLock = { navigateTo(AppRoute.APP_LOCK_SETUP) },
                onDisableAppLock = { currentPin, onResult ->
                    viewModel.disableAppLock(
                        currentPin = currentPin,
                        wrongCurrentMsg = context.getString(R.string.pin_wrong_current_msg)
                    ) { err ->
                        if (err == null) {
                            messageState.show(context.getString(R.string.security_app_lock_off))
                        }
                        onResult(err)
                    }
                },
                onChangeAppLockPin = { currentPin, newPin, onResult ->
                    viewModel.changeAppLockPin(
                        currentPin = currentPin,
                        newPin = newPin,
                        wrongCurrentMsg = context.getString(R.string.pin_wrong_current_msg),
                        invalidMsg = context.getString(R.string.pin_invalid_msg)
                    ) { err ->
                        if (err == null) {
                            messageState.show(context.getString(R.string.pin_changed_msg))
                        }
                        onResult(err)
                    }
                },
                onToggleAutoLock = viewModel::setAppLockAutoLockBg,
                onLockAppNow = { viewModel.lockApp() },
                onOpenFingerprintSettings = { navigateTo(AppRoute.APP_LOCK_FINGERPRINT) },
                onBack = { navigateBack() }
            )

            AppRoute.APP_LOCK_FINGERPRINT -> FingerprintSettingsScreen(
                appLockEnabled = appLockEnabled,
                fingerprintEnabled = appLockFingerprintEnabled,
                availability = biometricAvailability,
                isBusy = appLockBusy,
                onToggleFingerprint = { enable ->
                    if (!enable) {
                        viewModel.disableAppLockFingerprint()
                    } else {
                        val activity = fragmentActivity
                        val token = viewModel.getAppLockTokenCopyForBiometric()
                        when {
                            biometricAvailability != BiometricAvailability.AVAILABLE -> {
                                messageState.show(
                                    context.getString(
                                        if (biometricAvailability == BiometricAvailability.NONE_ENROLLED) {
                                            R.string.app_lock_fp_none_enrolled
                                        } else {
                                            R.string.app_lock_fp_unavailable
                                        }
                                    )
                                )
                            }
                            activity == null || token == null -> {
                                messageState.show(context.getString(R.string.app_lock_fp_unavailable))
                            }
                            else -> {
                                BiometricAuthHelper.authenticateAndEncrypt(
                                    activity = activity,
                                    alias = BiometricAuthHelper.ALIAS_APP_LOCK_BIO,
                                    title = context.getString(R.string.security_fingerprint_title),
                                    subtitle = context.getString(R.string.app_lock_use_fingerprint),
                                    negativeLabel = context.getString(R.string.action_cancel),
                                    plainBytes = token,
                                    onSuccess = { blob ->
                                        token.fill(0)
                                        viewModel.saveAppLockBiometricBlob(blob)
                                    },
                                    onError = { msg ->
                                        token.fill(0)
                                        messageState.show(msg)
                                    }
                                )
                            }
                        }
                    }
                },
                onBack = { navigateBack() }
            )

            AppRoute.APP_LOCK_SETUP -> AppLockScreen(
                mode = AppLockScreenMode.SETUP,
                isBusy = appLockBusy,
                errorMessage = appLockError,
                lockoutSeconds = 0,
                onSetupPin = { pin ->
                    viewModel.setupAppLockPin(pin) {
                        messageState.show(context.getString(R.string.security_app_lock_on))
                        navigateBack()
                    }
                },
                onClearError = viewModel::clearAppLockError,
                onClose = { navigateBack() }
            )

            AppRoute.CUSTOMIZE -> CustomizeScreen(
                settings = customize,
                selectedIcon = appIconOption,
                onOpenAppIcon = { navigateTo(AppRoute.APP_ICON) },
                onSelectAccent = viewModel::setAccentOption,
                onSelectTheme = viewModel::setThemeMode,
                onSelectPhotosPerRow = viewModel::setPhotosPerRow,
                onSelectCornerStyle = viewModel::setCornerStyle,
                onToggleShowPlaceNames = viewModel::setShowPlaceNames,
                onToggleShowVideoLength = viewModel::setShowVideoLength,
                onReset = viewModel::resetCustomize,
                onBack = { navigateBack() },
                onShowMessage = { msg -> messageState.show(msg) }
            )

            AppRoute.TRASH -> TrashScreen(
                items = activeTrashItems,
                onRestore = { entry ->
                    viewModel.restoreTrashItems(listOf(entry)) { count ->
                        if (count > 0) {
                            messageState.show(context.getString(R.string.trash_restored_msg, count))
                        } else {
                            messageState.show(context.getString(R.string.trash_restore_failed))
                        }
                    }
                },
                onDeletePermanently = { entry ->
                    viewModel.deleteTrashPermanently(listOf(entry)) {
                        messageState.show(context.getString(R.string.trash_deleted_forever_msg))
                    }
                },
                onEmptyAll = {
                    viewModel.deleteTrashPermanently(activeTrashItems) {
                        messageState.show(context.getString(R.string.trash_deleted_forever_msg))
                    }
                },
                onBack = { navigateBack() }
            )

            AppRoute.ABOUT -> AboutScreen(
                selectedIcon = appIconOption,
                onOpenLicences = { navigateTo(AppRoute.LICENCES) },
                onBack = { navigateBack() },
                onShowMessage = { text, actionLabel, onAction ->
                    messageState.show(text, actionLabel, onAction)
                }
            )

            AppRoute.LICENCES -> LicencesScreen(onBack = { navigateBack() })

            AppRoute.DEBUG_NEARBY -> {
                if (DebugToolsProvider.isAvailable) {
                    DebugToolsProvider.NearbyTestScreen(
                        onBack = { navigateBack() },
                        onMessage = { msg -> messageState.show(msg) }
                    )
                } else {
                    LaunchedEffect(Unit) { navigateBack() }
                }
            }
        }

        // Full-screen viewer overlays either gallery or album detail cleanly.
        if (viewerOpen) {
            MediaViewerScreen(
                items = viewerItems,
                initialIndex = viewerStartIndex,
                initialMediaId = viewerStartMediaId,
                sourceBounds = viewerSourceBounds,
                favouriteIds = favouriteIds,
                placeNames = placeNames,
                onSetFavourite = viewModel::setFavourite,
                onDeleteItem = { item -> startSafeTrashFlow(listOf(item)) },
                onEditItem = { item -> editingItem = item },
                onShareAnotherPhone = { item ->
                    viewerOpen = false
                    viewModel.setShareQueue(listOf(item))
                    selectedTab = MemoryTab.SHARE
                    backStack.clear()
                    backStack.add(AppRoute.HOME)
                    if (hasNearbyPermissions) viewModel.startNearbyDiscovery()
                },
                onShareOtherApps = { item ->
                    ShareAppHelper.launchShareMedia(
                        context,
                        listOf(item),
                        context.getString(R.string.share_other_apps_button)
                    )
                },
                onShowMessage = { text, actionLabel, onAction ->
                    messageState.show(text, actionLabel, onAction)
                },
                onDismiss = { viewerOpen = false }
            )
        }

        // Photo or video editor overlays the viewer and always saves a new verified copy.
        val activeEditItem = editingItem
        if (activeEditItem != null) {
            if (activeEditItem.isVideo) {
                VideoEditorScreen(
                    item = activeEditItem,
                    onSavedCopy = { displayName, note ->
                        editingItem = null
                        viewerOpen = false
                        viewModel.refreshMediaAccess()
                        val msg = if (!note.isNullOrBlank()) {
                            "${context.getString(R.string.editor_saved_copy_msg, displayName)}. $note"
                        } else {
                            context.getString(R.string.editor_saved_copy_msg, displayName)
                        }
                        messageState.show(msg)
                    },
                    onShowMessage = { msg -> messageState.show(msg) },
                    onClose = { editingItem = null }
                )
            } else {
                PhotoEditorScreen(
                    item = activeEditItem,
                    onSavedCopy = { displayName ->
                        editingItem = null
                        viewerOpen = false
                        viewModel.refreshMediaAccess()
                        messageState.show(context.getString(R.string.editor_saved_copy_msg, displayName))
                    },
                    onShowMessage = { msg -> messageState.show(msg) },
                    onClose = { editingItem = null }
                )
            }
        }

        if (showAlbumPicker) {
            val targets = allItems.filter { it.id in selectedIds }
            AlbumPickerSheet(
                albums = customAlbums,
                onPickAlbum = { album ->
                    showAlbumPicker = false
                    viewModel.addItemsToAlbum(album.id, targets)
                    messageState.show(context.getString(R.string.album_added_msg, targets.size, album.name))
                },
                onCreateAndAdd = { newName ->
                    showAlbumPicker = false
                    viewModel.createAlbum(newName) { newId ->
                        viewModel.addItemsToAlbum(newId, targets)
                        messageState.show(context.getString(R.string.album_added_msg, targets.size, newName))
                    }
                },
                onDismiss = { showAlbumPicker = false }
            )
        }

        // Independent App Lock gate overlays ALL screens (including viewer & vault) when locked.
        if (appLockEnabled && !appLockUnlocked) {
            AppLockScreen(
                mode = AppLockScreenMode.UNLOCK,
                isBusy = appLockBusy,
                errorMessage = appLockError,
                lockoutSeconds = appLockLockoutSeconds,
                fingerprintEnabled = appLockFingerprintEnabled && biometricAvailability == BiometricAvailability.AVAILABLE,
                onUnlockPin = { pin ->
                    viewModel.unlockAppWithPin(pin, context.getString(R.string.app_lock_wrong_pin))
                },
                onBiometricUnlock = { triggerAppLockBiometricUnlock() },
                onClearError = viewModel::clearAppLockError,
                onClose = null
            )
        }

        MemoryMessageBanner(
            state = messageState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = if ((currentRoute == AppRoute.HOME && !viewerOpen) || isSelectionActive) 96.dp else 24.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SecondaryTabTopBar(title: String, onOpenSettings: () -> Unit) {
    TopAppBar(
        title = { Text(text = title, style = MaterialTheme.typography.headlineSmall) },
        actions = {
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("open_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.cd_open_settings)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent
        ),
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
    )
}
