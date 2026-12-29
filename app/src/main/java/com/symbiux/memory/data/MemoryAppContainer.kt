package com.symbiux.memory.data

import android.content.Context
import com.symbiux.memory.data.db.MemoryDatabase
import com.symbiux.memory.data.security.AppLockKeyManager
import com.symbiux.memory.data.security.DatabaseKeyManager
import com.symbiux.memory.data.security.KeyLoadResult
import com.symbiux.memory.data.share.NearbyShareManager
import com.symbiux.memory.data.trash.TrashManager
import com.symbiux.memory.data.vault.VaultKeyManager
import com.symbiux.memory.data.vault.VaultManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

// Current state of the encrypted database.
sealed interface StorageState {
    data object Loading : StorageState
    data class Ready(
        val database: MemoryDatabase,
        val repository: MemoryRepository,
        val trashManager: TrashManager,
        val vaultKeyManager: VaultKeyManager,
        val vaultManager: VaultManager,
        val appLockKeyManager: AppLockKeyManager
    ) : StorageState
    data class Error(val reason: String) : StorageState
}

// Holds app-wide dependencies without needing extra DI libraries.
class MemoryAppContainer(private val appContext: Context) {
    private val _storageState = MutableStateFlow<StorageState>(StorageState.Loading)
    val storageState: StateFlow<StorageState> = _storageState.asStateFlow()

    val nearbyShareManager: NearbyShareManager by lazy { NearbyShareManager(appContext) }

    @Volatile
    private var openAttempted = false

    suspend fun openStorage(forceRetry: Boolean = false) {
        if (openAttempted && !forceRetry && _storageState.value is StorageState.Ready) return
        openAttempted = true
        _storageState.value = StorageState.Loading

        val result = withContext(Dispatchers.IO) {
            try {
                // Store wrapped key in noBackupFilesDir so Android never backs it up.
                val keyFile = File(appContext.noBackupFilesDir, DatabaseKeyManager.KEY_FILE_NAME)
                val dbFile = MemoryDatabase.databaseFile(appContext)
                val keyManager = DatabaseKeyManager(keyFile = keyFile, databaseFile = dbFile)

                when (val keyResult = keyManager.loadOrCreateKey()) {
                    is KeyLoadResult.Error -> StorageState.Error(keyResult.reason)
                    is KeyLoadResult.Ready -> {
                        val db = try {
                            MemoryDatabase.buildEncrypted(appContext, keyResult.keyBytes)
                        } finally {
                            // Clear our temporary copy of the raw key bytes from memory.
                            keyResult.keyBytes.fill(0)
                        }
                        // Touch the DB once so bad keys fail right away instead of later.
                        db.openHelper.writableDatabase
                        val repo = MemoryRepository(
                            dao = db.coreDao(),
                            favouriteDao = db.favouriteDao(),
                            albumDao = db.albumDao(),
                            mediaPlaceDao = db.mediaPlaceDao(),
                            trashDao = db.trashDao(),
                            vaultDao = db.vaultDao()
                        )
                        val trashManager = TrashManager(
                            context = appContext,
                            trashDao = db.trashDao()
                        )
                        val vaultKeyManager = VaultKeyManager(coreDao = db.coreDao())
                        val appLockKeyManager = AppLockKeyManager(coreDao = db.coreDao())
                        val vaultManager = VaultManager(
                            context = appContext,
                            vaultDao = db.vaultDao()
                        )
                        // Reconcile any interrupted Trash or Vault copy/restore left by a sudden crash.
                        runCatching { trashManager.reconcileOnStartup() }
                        runCatching { vaultManager.reconcileOnStartup() }
                        StorageState.Ready(db, repo, trashManager, vaultKeyManager, vaultManager, appLockKeyManager)
                    }
                }
            } catch (e: Exception) {
                // Do not log paths or secrets; keep the message plain and helpful.
                StorageState.Error(
                    e.message?.takeIf { it.isNotBlank() }
                        ?: "Could not unlock the encrypted database."
                )
            }
        }
        _storageState.value = result
    }
}
