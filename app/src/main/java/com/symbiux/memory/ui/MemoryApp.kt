package com.symbiux.memory.ui

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.symbiux.memory.data.trash.PrepareTrashResult
import com.symbiux.memory.debug.DebugToolsProvider
import com.symbiux.memory.ui.components.FloatingBottomBar
import com.symbiux.memory.ui.components.MemoryMessageBanner
import com.symbiux.memory.ui.components.MemoryTab
import com.symbiux.memory.ui.components.rememberMemoryMessageState
import com.symbiux.memory.ui.screens.AboutScreen
import com.symbiux.memory.ui.screens.AlbumDetailScreen
import com.symbiux.memory.ui.screens.AlbumPickerSheet
import com.symbiux.memory.ui.screens.AlbumsScreen
import com.symbiux.memory.ui.screens.CustomizeScreen
import com.symbiux.memory.ui.screens.DatabaseErrorScreen
import com.symbiux.memory.ui.screens.FirstTimeGuideScreen
import com.symbiux.memory.ui.screens.GalleryScreen
import com.symbiux.memory.ui.screens.LicencesScreen
import com.symbiux.memory.ui.screens.MediaViewerScreen
import com.symbiux.memory.ui.screens.OpenAlbum
import com.symbiux.memory.ui.screens.PlaceholderTabScreen
import com.symbiux.memory.ui.screens.SettingsAndAboutScreen
import com.symbiux.memory.ui.screens.TrashScreen
import com.symbiux.memory.ui.theme.CustomizeSettings
import com.symbiux.memory.ui.theme.MemoryTheme
import kotlinx.coroutines.launch

// Screen states for Phase 2.
enum class AppRoute {
    HOME,
    ALBUM_DETAIL,
    SETTINGS,
    CUSTOMIZE,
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

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshMediaAccess()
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
    val activeFilter by viewModel.activeFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
    val isLoadingMedia by viewModel.isLoadingMedia.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val hasMorePages by viewModel.hasMorePages.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(MemoryTab.PHOTOS) }
    var currentRoute by rememberSaveable { mutableStateOf(AppRoute.HOME) }
    var openAlbum by remember { mutableStateOf<OpenAlbum?>(null) }
    var showAlbumPicker by remember { mutableStateOf(false) }

    var viewerOpen by remember { mutableStateOf(false) }
    var viewerItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var viewerStartIndex by remember { mutableIntStateOf(0) }
    var viewerSourceBounds by remember { mutableStateOf<Rect?>(null) }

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
                            onOpenSettings = { currentRoute = AppRoute.SETTINGS },
                            onOpenItem = { index, bounds ->
                                viewerItems = visibleItems
                                viewerStartIndex = index
                                viewerSourceBounds = bounds
                                viewerOpen = true
                            },
                            onSelectionChange = viewModel::setSelectedIds,
                            onSelectionAddToAlbum = { showAlbumPicker = true },
                            onSelectionFavourite = {
                                val count = selectedIds.size
                                viewModel.favouriteSelectedItems()
                                messageState.show(context.getString(R.string.selection_fav_added_msg, count))
                            },
                            onSelectionDelete = {
                                val targets = allItems.filter { it.id in selectedIds }
                                startSafeTrashFlow(targets)
                            }
                        )
                        MemoryTab.ALBUMS -> AlbumsScreen(
                            autoAlbums = autoAlbums,
                            customAlbums = customAlbums,
                            albumItemsMap = albumItemsMap,
                            onOpenSettings = { currentRoute = AppRoute.SETTINGS },
                            onOpenAlbum = { target ->
                                openAlbum = target
                                currentRoute = AppRoute.ALBUM_DETAIL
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
                            PlaceholderTabScreen(
                                title = stringResource(R.string.empty_share_title),
                                body = stringResource(R.string.empty_share_body),
                                icon = Icons.Outlined.Share,
                                showBrandLogo = false,
                                testTag = "screen_share"
                            )
                            SecondaryTabTopBar(
                                title = stringResource(R.string.nav_share),
                                onOpenSettings = { currentRoute = AppRoute.SETTINGS }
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
                    currentRoute = AppRoute.HOME
                } else {
                    val isPlacesRoot = target is OpenAlbum.Auto && target.type == AutoAlbumType.PLACES
                    val detailItems = when (target) {
                        is OpenAlbum.Auto -> autoAlbums.firstOrNull { it.type == target.type }?.items.orEmpty()
                        is OpenAlbum.Custom -> albumItemsMap[target.albumId].orEmpty()
                        is OpenAlbum.City -> citiesMap.firstOrNull { it.first == target.cityName }?.second.orEmpty()
                    }
                    AlbumDetailScreen(
                        title = target.title,
                        items = detailItems,
                        cities = citiesMap,
                        showCityList = isPlacesRoot,
                        columns = customize.photosPerRow,
                        cornerStyle = customize.cornerStyle,
                        onOpenCity = { cityName ->
                            openAlbum = OpenAlbum.City(cityName)
                        },
                        onOpenItem = { idx ->
                            viewerItems = detailItems
                            viewerStartIndex = idx
                            viewerSourceBounds = null
                            viewerOpen = true
                        },
                        onRemoveFromAlbum = if (target is OpenAlbum.Custom) {
                            { mediaId ->
                                viewModel.removeItemFromAlbum(target.albumId, mediaId)
                                messageState.show(context.getString(R.string.album_removed_msg))
                            }
                        } else null,
                        onBack = {
                            if (target is OpenAlbum.City) {
                                openAlbum = OpenAlbum.Auto(
                                    AutoAlbumType.PLACES,
                                    context.getString(R.string.albums_places)
                                )
                            } else {
                                openAlbum = null
                                currentRoute = AppRoute.HOME
                            }
                        }
                    )
                }
            }

            AppRoute.SETTINGS -> SettingsAndAboutScreen(
                trashCount = activeTrashItems.size,
                savedTestNote = testNote,
                checkEntryCount = checkEntryCount,
                onSaveTestNote = viewModel::saveTestNote,
                onOpenCustomize = { currentRoute = AppRoute.CUSTOMIZE },
                onOpenTrash = { currentRoute = AppRoute.TRASH },
                onOpenAbout = { currentRoute = AppRoute.ABOUT },
                onOpenDebugNearby = { currentRoute = AppRoute.DEBUG_NEARBY },
                onBack = { currentRoute = AppRoute.HOME },
                onShowMessage = { text, actionLabel, onAction ->
                    messageState.show(text, actionLabel, onAction)
                }
            )

            AppRoute.CUSTOMIZE -> CustomizeScreen(
                settings = customize,
                onSelectAccent = viewModel::setAccentOption,
                onSelectTheme = viewModel::setThemeMode,
                onSelectPhotosPerRow = viewModel::setPhotosPerRow,
                onSelectCornerStyle = viewModel::setCornerStyle,
                onToggleShowPlaceNames = viewModel::setShowPlaceNames,
                onToggleShowVideoLength = viewModel::setShowVideoLength,
                onReset = viewModel::resetCustomize,
                onBack = { currentRoute = AppRoute.SETTINGS },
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
                onBack = { currentRoute = AppRoute.SETTINGS }
            )

            AppRoute.ABOUT -> AboutScreen(
                onOpenLicences = { currentRoute = AppRoute.LICENCES },
                onBack = { currentRoute = AppRoute.SETTINGS },
                onShowMessage = { text, actionLabel, onAction ->
                    messageState.show(text, actionLabel, onAction)
                }
            )

            AppRoute.LICENCES -> LicencesScreen(onBack = { currentRoute = AppRoute.ABOUT })

            AppRoute.DEBUG_NEARBY -> {
                if (DebugToolsProvider.isAvailable) {
                    DebugToolsProvider.NearbyTestScreen(
                        onBack = { currentRoute = AppRoute.SETTINGS },
                        onMessage = { msg -> messageState.show(msg) }
                    )
                } else {
                    currentRoute = AppRoute.SETTINGS
                }
            }
        }

        // Full-screen viewer overlays either gallery or album detail cleanly.
        if (viewerOpen) {
            MediaViewerScreen(
                items = viewerItems,
                initialIndex = viewerStartIndex,
                sourceBounds = viewerSourceBounds,
                favouriteIds = favouriteIds,
                placeNames = placeNames,
                onSetFavourite = viewModel::setFavourite,
                onDeleteItem = { item -> startSafeTrashFlow(listOf(item)) },
                onShowMessage = { text, actionLabel, onAction ->
                    messageState.show(text, actionLabel, onAction)
                },
                onDismiss = { viewerOpen = false }
            )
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
