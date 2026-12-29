package com.symbiux.memory.data.share

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import com.symbiux.memory.data.media.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

// Represents a nearby Memory phone discovered via Bluetooth / local Wi-Fi Direct.
data class NearbyPhone(
    val endpointId: String,
    val displayName: String,
    val token: String?
)

enum class TransferDirection { SENDING, RECEIVING }

enum class TransferPhase {
    IDLE,
    CONNECTING,
    TRANSFERRING,
    DONE,
    CANCELLED,
    FAILED
}

data class TransferState(
    val direction: TransferDirection = TransferDirection.SENDING,
    val phase: TransferPhase = TransferPhase.IDLE,
    val peerName: String = "",
    val visualCode: String = "",
    val completedItems: Int = 0,
    val totalItems: Int = 0,
    val transferredBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val errorReason: String? = null,
    val rejectedCorruptCount: Int = 0
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (transferredBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        else if (totalItems > 0) (completedItems.toFloat() / totalItems.toFloat()).coerceIn(0f, 1f)
        else 0f
}

private data class IncomingManifestItem(
    val index: Int,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val sizeBytes: Long,
    val plainSha256: String
)

// Offline phone-to-phone sharing engine built on Google Nearby Connections + AES-256-GCM.
// Never logs file names, pairing keys, or photo details.
class NearbyShareManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client by lazy { Nearby.getConnectionsClient(context) }

    private val _nearbyPhones = MutableStateFlow<List<NearbyPhone>>(emptyList())
    val nearbyPhones: StateFlow<List<NearbyPhone>> = _nearbyPhones.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _activeReceiveSession = MutableStateFlow<SharePairingSession?>(null)
    val activeReceiveSession: StateFlow<SharePairingSession?> = _activeReceiveSession.asStateFlow()

    private val _transferState = MutableStateFlow(TransferState())
    val transferState: StateFlow<TransferState> = _transferState.asStateFlow()

    private var activeSession: SharePairingSession? = null
    private var pendingItemsToSend: List<MediaItem> = emptyList()
    private var connectedEndpointId: String? = null
    private var currentDirection: TransferDirection = TransferDirection.SENDING

    // Receiver state tracking incoming encrypted payloads mapped by index.
    private val expectedManifest = mutableListOf<IncomingManifestItem>()
    private val payloadIdToIndex = mutableMapOf<Long, Int>()
    private var pendingPayloadQueue = ArrayDeque<Payload>()
    private val tempDir = File(context.cacheDir, "share_tmp")

    @Volatile
    private var receiveFolderKey: String = ShareReceiveFolder.DEFAULT_KEY

    fun setReceiveFolder(folderKey: String) {
        receiveFolderKey = ShareReceiveFolder.normalize(folderKey)
    }

    fun getReceiveFolder(): String = receiveFolderKey

    fun requiredPermissions(): Array<String> = requiredNearbyPermissions()

    fun hasPermissions(): Boolean = requiredNearbyPermissions().all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    fun startDiscovery() {
        if (!hasPermissions() || _isDiscovering.value) return
        _nearbyPhones.value = emptyList()
        _isDiscovering.value = true
        val options = DiscoveryOptions.Builder().setStrategy(Strategy.P2P_POINT_TO_POINT).build()
        client.startDiscovery(SERVICE_ID, discoveryCallback, options)
            .addOnFailureListener { _isDiscovering.value = false }
    }

    fun stopDiscovery() {
        if (_isDiscovering.value) {
            runCatching { client.stopDiscovery() }
            _isDiscovering.value = false
        }
    }

    // Starts advertising on the receiving phone with a fresh 256-bit QR pairing session.
    fun startReceiveSession(): SharePairingSession {
        stopAll()
        val session = SharePairingSession.createNew()
        activeSession = session
        _activeReceiveSession.value = session
        currentDirection = TransferDirection.RECEIVING
        _transferState.value = TransferState(
            direction = TransferDirection.RECEIVING,
            phase = TransferPhase.IDLE,
            peerName = "",
            visualCode = session.visualCode
        )
        if (hasPermissions()) {
            val options = AdvertisingOptions.Builder().setStrategy(Strategy.P2P_POINT_TO_POINT).build()
            runCatching {
                client.startAdvertising(session.advertisingName(), SERVICE_ID, lifecycleCallback, options)
            }
        }
        return session
    }

    // Initiates an encrypted send after scanning the receiver's QR code or picking a discovered phone.
    fun connectAndSend(session: SharePairingSession, items: List<MediaItem>): Boolean {
        if (items.isEmpty() || session.isExpired()) return false
        if (!hasPermissions()) return false
        val targetPhone = _nearbyPhones.value.firstOrNull { it.token == session.token }

        activeSession = session
        pendingItemsToSend = items
        currentDirection = TransferDirection.SENDING
        val totalBytes = items.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        _transferState.value = TransferState(
            direction = TransferDirection.SENDING,
            phase = TransferPhase.CONNECTING,
            peerName = session.deviceName,
            visualCode = session.visualCode,
            totalItems = items.size,
            totalBytes = totalBytes
        )

        if (targetPhone != null) {
            requestConnectionTo(targetPhone.endpointId)
        } else {
            // Keep discovering until the matching token appears.
            startDiscovery()
        }
        return true
    }

    fun cancelTransfer() {
        _transferState.value = _transferState.value.copy(phase = TransferPhase.CANCELLED)
        stopAll()
    }

    fun stopAll() {
        runCatching { client.stopAdvertising() }
        runCatching { client.stopDiscovery() }
        runCatching { client.stopAllEndpoints() }
        _isDiscovering.value = false
        connectedEndpointId = null
        expectedManifest.clear()
        payloadIdToIndex.clear()
        pendingPayloadQueue.clear()
        activeSession?.wipeKey()
        activeSession = null
        _activeReceiveSession.value = null
        cleanupTempFiles()
    }

    private fun requestConnectionTo(endpointId: String) {
        val localName = "MEM|sender|${SharePairingSession.defaultDeviceName()}"
        runCatching {
            client.requestConnection(localName, endpointId, lifecycleCallback)
        }.onFailure {
            _transferState.value = _transferState.value.copy(
                phase = TransferPhase.FAILED,
                errorReason = "Could not connect to phone"
            )
        }
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            val token = SharePairingSession.extractTokenFromEndpointName(info.endpointName)
            val display = SharePairingSession.extractDisplayNameFromEndpointName(info.endpointName)
            val phone = NearbyPhone(endpointId, display, token)
            _nearbyPhones.value = (_nearbyPhones.value.filterNot { it.endpointId == endpointId } + phone)

            // If we already scanned a QR code waiting for this exact token, auto-connect!
            val waiting = activeSession
            if (currentDirection == TransferDirection.SENDING &&
                waiting != null &&
                !waiting.isExpired() &&
                token == waiting.token &&
                connectedEndpointId == null
            ) {
                requestConnectionTo(endpointId)
            }
        }

        override fun onEndpointLost(endpointId: String) {
            _nearbyPhones.value = _nearbyPhones.value.filterNot { it.endpointId == endpointId }
        }
    }

    private val lifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            val remoteDisplay = SharePairingSession.extractDisplayNameFromEndpointName(info.endpointName)
            _transferState.value = _transferState.value.copy(
                phase = TransferPhase.CONNECTING,
                peerName = remoteDisplay.ifBlank { _transferState.value.peerName }
            )
            // Paired via QR session key + 4-digit visual code shown on both screens.
            runCatching { client.acceptConnection(endpointId, payloadCallback) }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (!result.status.isSuccess) {
                _transferState.value = _transferState.value.copy(
                    phase = TransferPhase.FAILED,
                    errorReason = "Connection declined or lost"
                )
                return
            }
            connectedEndpointId = endpointId
            stopDiscovery()
            runCatching { client.stopAdvertising() }

            if (currentDirection == TransferDirection.SENDING) {
                beginEncryptedSend(endpointId)
            } else {
                _transferState.value = _transferState.value.copy(phase = TransferPhase.TRANSFERRING)
            }
        }

        override fun onDisconnected(endpointId: String) {
            connectedEndpointId = null
            if (_transferState.value.phase == TransferPhase.TRANSFERRING ||
                _transferState.value.phase == TransferPhase.CONNECTING
            ) {
                _transferState.value = _transferState.value.copy(phase = TransferPhase.FAILED)
            }
            cleanupTempFiles()
        }
    }

    private fun beginEncryptedSend(endpointId: String) {
        val session = activeSession ?: return
        val items = pendingItemsToSend
        if (items.isEmpty()) return

        _transferState.value = _transferState.value.copy(phase = TransferPhase.TRANSFERRING)

        scope.launch {
            tempDir.mkdirs()
            val prepared = mutableListOf<Triple<IncomingManifestItem, File, Long>>()
            try {
                var runningBytes = 0L
                val totalBytes = items.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                val manifestArray = JSONArray()

                for ((index, item) in items.withIndex()) {
                    if (_transferState.value.phase == TransferPhase.CANCELLED) return@launch
                    val encryptedFile = File(tempDir, "out_$index.enc")
                    val encResult = context.contentResolver.openInputStream(item.uri)?.use { input ->
                        FileOutputStream(encryptedFile).use { output ->
                            val r = ShareCrypto.encryptStream(input, output, session.keyBytes)
                            output.fd.sync()
                            r
                        }
                    } ?: continue

                    val meta = IncomingManifestItem(
                        index = index,
                        displayName = item.displayName,
                        mimeType = item.mimeType,
                        isVideo = item.isVideo,
                        sizeBytes = encResult.plainBytes,
                        plainSha256 = encResult.plainSha256
                    )
                    manifestArray.put(
                        JSONObject()
                            .put("i", meta.index)
                            .put("n", meta.displayName)
                            .put("m", meta.mimeType)
                            .put("v", meta.isVideo)
                            .put("s", meta.sizeBytes)
                            .put("h", meta.plainSha256)
                    )
                    prepared.add(Triple(meta, encryptedFile, encResult.plainBytes))
                }

                // Send encrypted manifest first so receiver verifies every file against its exact SHA-256.
                val manifestJson = JSONObject()
                    .put("type", "manifest")
                    .put("items", manifestArray)
                    .toString()
                val encryptedManifest = ShareCrypto.encryptUtf8(manifestJson, session.keyBytes)
                client.sendPayload(endpointId, Payload.fromBytes(encryptedManifest))

                for ((doneCount, entry) in prepared.withIndex()) {
                    if (_transferState.value.phase == TransferPhase.CANCELLED) return@launch
                    val (_, encFile, plainSize) = entry
                    client.sendPayload(endpointId, Payload.fromFile(encFile))
                    runningBytes += plainSize
                    _transferState.value = _transferState.value.copy(
                        completedItems = doneCount + 1,
                        totalItems = prepared.size,
                        transferredBytes = runningBytes,
                        totalBytes = totalBytes.coerceAtLeast(runningBytes)
                    )
                }

                _transferState.value = _transferState.value.copy(
                    phase = TransferPhase.DONE,
                    completedItems = prepared.size,
                    totalItems = prepared.size
                )
            } catch (_: Exception) {
                _transferState.value = _transferState.value.copy(phase = TransferPhase.FAILED)
                cleanupTempFiles()
            }
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val session = activeSession ?: return
            when (payload.type) {
                Payload.Type.BYTES -> {
                    val raw = payload.asBytes() ?: return
                    runCatching {
                        val json = ShareCrypto.decryptUtf8(raw, session.keyBytes)
                        val obj = JSONObject(json)
                        if (obj.optString("type") == "manifest") {
                            val arr = obj.getJSONArray("items")
                            expectedManifest.clear()
                            var totalBytes = 0L
                            for (i in 0 until arr.length()) {
                                val itObj = arr.getJSONObject(i)
                                val entry = IncomingManifestItem(
                                    index = itObj.getInt("i"),
                                    displayName = itObj.getString("n"),
                                    mimeType = itObj.getString("m"),
                                    isVideo = itObj.getBoolean("v"),
                                    sizeBytes = itObj.getLong("s"),
                                    plainSha256 = itObj.getString("h")
                                )
                                expectedManifest.add(entry)
                                totalBytes += entry.sizeBytes
                            }
                            _transferState.value = _transferState.value.copy(
                                phase = TransferPhase.TRANSFERRING,
                                totalItems = expectedManifest.size,
                                totalBytes = totalBytes
                            )
                        }
                    }.onFailure {
                        _transferState.value = _transferState.value.copy(
                            phase = TransferPhase.FAILED,
                            errorReason = "Could not unlock incoming session"
                        )
                    }
                }
                Payload.Type.FILE -> {
                    pendingPayloadQueue.addLast(payload)
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            if (currentDirection != TransferDirection.RECEIVING) return
            if (update.status == PayloadTransferUpdate.Status.SUCCESS && pendingPayloadQueue.isNotEmpty()) {
                val payload = pendingPayloadQueue.removeFirst()
                val nextIndex = _transferState.value.completedItems + _transferState.value.rejectedCorruptCount
                val meta = expectedManifest.firstOrNull { it.index == nextIndex } ?: return
                val session = activeSession ?: return
                scope.launch { handleReceivedEncryptedFile(payload, meta, session.keyBytes) }
            } else if (update.status == PayloadTransferUpdate.Status.FAILURE) {
                _transferState.value = _transferState.value.copy(phase = TransferPhase.FAILED)
            }
        }
    }

    private suspend fun handleReceivedEncryptedFile(
        payload: Payload,
        meta: IncomingManifestItem,
        keyBytes: ByteArray
    ) = withContext(Dispatchers.IO) {
        tempDir.mkdirs()
        val encTemp = File(tempDir, "in_${meta.index}.enc")
        val decTemp = File(tempDir, "in_${meta.index}.dec")
        try {
            val pfd = payload.asFile()?.asParcelFileDescriptor()
            if (pfd != null) {
                pfd.use { descriptor ->
                    FileInputStream(descriptor.fileDescriptor).use { input ->
                        FileOutputStream(encTemp).use { output ->
                            input.copyTo(output)
                            output.fd.sync()
                        }
                    }
                }
            } else {
                return@withContext
            }

            ShareCrypto.decryptFile(encTemp, decTemp, keyBytes, expectedSha256 = meta.plainSha256)
            val saved = saveDecryptedToMediaStore(decTemp, meta)
            if (saved) {
                val current = _transferState.value
                val nextDone = current.completedItems + 1
                val nextBytes = current.transferredBytes + meta.sizeBytes
                val allFinished = nextDone + current.rejectedCorruptCount >= current.totalItems && current.totalItems > 0
                _transferState.value = current.copy(
                    completedItems = nextDone,
                    transferredBytes = nextBytes,
                    phase = if (allFinished) TransferPhase.DONE else TransferPhase.TRANSFERRING
                )
            }
        } catch (_: SecurityException) {
            val current = _transferState.value
            val rejected = current.rejectedCorruptCount + 1
            val allFinished = current.completedItems + rejected >= current.totalItems && current.totalItems > 0
            _transferState.value = current.copy(
                rejectedCorruptCount = rejected,
                phase = if (allFinished) TransferPhase.DONE else TransferPhase.TRANSFERRING
            )
        } finally {
            encTemp.delete()
            decTemp.delete()
        }
    }

    private fun saveDecryptedToMediaStore(plainFile: File, meta: IncomingManifestItem): Boolean {
        val resolver = context.contentResolver
        val collection = if (meta.isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val relFolder = ShareReceiveFolder.resolveRelativePath(receiveFolderKey, isVideo = meta.isVideo)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, meta.displayName.ifBlank { "Memory_${System.currentTimeMillis()}" })
            put(MediaStore.MediaColumns.MIME_TYPE, meta.mimeType.ifBlank { if (meta.isVideo) "video/mp4" else "image/jpeg" })
            put(MediaStore.MediaColumns.RELATIVE_PATH, relFolder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val insertedUri: Uri = resolver.insert(collection, values) ?: return false
        return try {
            resolver.openOutputStream(insertedUri)?.use { out ->
                FileInputStream(plainFile).use { input -> input.copyTo(out) }
            } ?: run {
                resolver.delete(insertedUri, null, null)
                return false
            }
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(insertedUri, done, null, null)
            true
        } catch (_: Exception) {
            resolver.delete(insertedUri, null, null)
            false
        }
    }

    private fun cleanupTempFiles() {
        tempDir.listFiles()?.forEach { it.delete() }
    }

    companion object {
        const val SERVICE_ID = "com.symbiux.memory.share.v1"

        fun requiredNearbyPermissions(): Array<String> = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.NEARBY_WIFI_DEVICES
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
            else -> arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
    }
}
