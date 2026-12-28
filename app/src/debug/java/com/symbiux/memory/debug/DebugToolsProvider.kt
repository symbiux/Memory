package com.symbiux.memory.debug

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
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
import com.symbiux.memory.data.security.Sha256Helper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.text.Charsets.UTF_8

// Debug-only implementation exposing the Phase 0 Nearby Connections 100 MB test screen.
// Removed completely from release APKs via src/release/DebugToolsProvider.kt.
object DebugToolsProvider : DebugToolsContract {
    override val isAvailable: Boolean = true

    @Composable
    override fun NearbyTestScreen(onBack: () -> Unit, onMessage: (String) -> Unit) {
        Nearby100MbDebugScreen(onBack = onBack, onMessage = onMessage)
    }
}

private const val SERVICE_ID = "com.symbiux.memory.phase0.nearbytest"
private const val TEST_FILE_SIZE_BYTES = 100L * 1024L * 1024L // 100 MiB
private const val GENERATE_CHUNK_BYTES = 256 * 1024 // 256 KB buffer keeps RAM low

private enum class NearbyRole { NONE, SENDER, RECEIVER }

private fun requiredNearbyPermissions(): Array<String> = when {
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

private fun hasAllPermissions(context: Context, permissions: Array<String>): Boolean =
    permissions.all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Nearby100MbDebugScreen(
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val connectionsClient = remember(context) { Nearby.getConnectionsClient(context) }
    val permissions = remember { requiredNearbyPermissions() }

    var permissionsGranted by remember { mutableStateOf(hasAllPermissions(context, permissions)) }
    var statusText by remember { mutableStateOf("Idle. Generate a 100 MB file on the sender, then pair.") }
    var role by remember { mutableStateOf(NearbyRole.NONE) }
    var isGenerating by remember { mutableStateOf(false) }
    var localFile by remember { mutableStateOf<File?>(null) }
    var localSha256 by remember { mutableStateOf<String?>(null) }
    var expectedRemoteSha256 by remember { mutableStateOf<String?>(null) }
    var receivedSha256 by remember { mutableStateOf<String?>(null) }
    var hashMatch by remember { mutableStateOf<Boolean?>(null) }
    var pendingEndpointId by remember { mutableStateOf<String?>(null) }
    var connectedEndpointId by remember { mutableStateOf<String?>(null) }
    var authCode by remember { mutableStateOf<String?>(null) }
    var transferProgress by remember { mutableFloatStateOf(0f) }
    var transferSummary by remember { mutableStateOf("") }
    var transferStartMs by remember { mutableStateOf(0L) }
    var incomingFilePayload by remember { mutableStateOf<Payload?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        permissionsGranted = grants.values.all { it }
        statusText = if (permissionsGranted) {
            "Permissions granted. Ready for offline test."
        } else {
            "Nearby permissions were denied. Grant them to test on two phones."
        }
    }

    fun cleanupTempFiles() {
        localFile?.delete()
        localFile = null
        val dir = File(context.cacheDir, "nearby_debug")
        dir.listFiles()?.forEach { it.delete() }
    }

    fun resetConnection() {
        connectionsClient.stopAdvertising()
        connectionsClient.stopDiscovery()
        connectionsClient.stopAllEndpoints()
        role = NearbyRole.NONE
        pendingEndpointId = null
        connectedEndpointId = null
        authCode = null
        incomingFilePayload = null
        transferProgress = 0f
    }

    DisposableEffect(Unit) {
        onDispose {
            resetConnection()
            cleanupTempFiles()
        }
    }

    fun verifyReceivedFileIfReady() {
        val payload = incomingFilePayload ?: return
        val expected = expectedRemoteSha256 ?: return
        scope.launch {
            statusText = "Checking SHA-256 of received file..."
            val result = withContext(Dispatchers.IO) {
                val pfd = payload.asFile()?.asParcelFileDescriptor()
                if (pfd != null) {
                    val tempCopy = File(context.cacheDir, "nearby_debug/received_verify.bin").apply {
                        parentFile?.mkdirs()
                    }
                    pfd.use { descriptor ->
                        java.io.FileInputStream(descriptor.fileDescriptor).use { input ->
                            FileOutputStream(tempCopy).use { output ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read <= 0) break
                                    output.write(buf, 0, read)
                                }
                                output.fd.sync()
                            }
                        }
                    }
                    val digest = Sha256Helper.digestFile(tempCopy)
                    tempCopy.delete()
                    digest
                } else {
                    @Suppress("DEPRECATION")
                    val legacyFile = payload.asFile()?.asJavaFile()
                    if (legacyFile != null && legacyFile.exists()) {
                        val digest = Sha256Helper.digestFile(legacyFile)
                        legacyFile.delete()
                        digest
                    } else {
                        null
                    }
                }
            }
            if (result != null) {
                receivedSha256 = result
                val matched = result.equals(expected, ignoreCase = true)
                hashMatch = matched
                statusText = if (matched) {
                    "Complete: received 100 MB file matches SHA-256!"
                } else {
                    "Complete, but SHA-256 did NOT match!"
                }
            } else {
                hashMatch = false
                statusText = "Could not read received file payload."
            }
            incomingFilePayload = null
        }
    }

    val payloadCallback = remember {
        object : PayloadCallback() {
            override fun onPayloadReceived(endpointId: String, payload: Payload) {
                when (payload.type) {
                    Payload.Type.BYTES -> {
                        val text = payload.asBytes()?.toString(UTF_8).orEmpty()
                        if (text.startsWith("SHA256:")) {
                            expectedRemoteSha256 = text.removePrefix("SHA256:").trim()
                            verifyReceivedFileIfReady()
                        }
                    }
                    Payload.Type.FILE -> {
                        transferStartMs = System.currentTimeMillis()
                        statusText = "Receiving 100 MB file..."
                        incomingFilePayload = payload
                    }
                }
            }

            override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
                if (update.totalBytes > 1024L * 1024L) {
                    val progress = (update.bytesTransferred.toFloat() / update.totalBytes.toFloat())
                        .coerceIn(0f, 1f)
                    transferProgress = progress
                    val elapsedSec = ((System.currentTimeMillis() - transferStartMs).coerceAtLeast(1L)) / 1000.0
                    val mbDone = update.bytesTransferred / (1024.0 * 1024.0)
                    val mbTotal = update.totalBytes / (1024.0 * 1024.0)
                    val speed = mbDone / elapsedSec
                    transferSummary = String.format("%.1f / %.1f MB (%.1f MB/s)", mbDone, mbTotal, speed)
                }
                if (update.status == PayloadTransferUpdate.Status.SUCCESS && role == NearbyRole.RECEIVER) {
                    verifyReceivedFileIfReady()
                } else if (update.status == PayloadTransferUpdate.Status.FAILURE) {
                    statusText = "Transfer failed."
                }
            }
        }
    }

    val connectionLifecycleCallback = remember {
        object : ConnectionLifecycleCallback() {
            override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
                pendingEndpointId = endpointId
                authCode = info.authenticationDigits
                statusText = "Compare the code on both phones, then both tap Accept."
            }

            override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
                pendingEndpointId = null
                if (result.status.isSuccess) {
                    connectedEndpointId = endpointId
                    connectionsClient.stopAdvertising()
                    connectionsClient.stopDiscovery()
                    if (role == NearbyRole.SENDER) {
                        val file = localFile
                        val hash = localSha256
                        if (file != null && hash != null) {
                            transferStartMs = System.currentTimeMillis()
                            statusText = "Connected. Sending 100 MB file..."
                            connectionsClient.sendPayload(
                                endpointId,
                                Payload.fromBytes("SHA256:$hash".toByteArray(UTF_8))
                            )
                            connectionsClient.sendPayload(endpointId, Payload.fromFile(file))
                        } else {
                            statusText = "Connected, but no test file was generated."
                        }
                    } else {
                        statusText = "Connected. Waiting for 100 MB file..."
                    }
                } else {
                    authCode = null
                    statusText = "Connection rejected or failed."
                }
            }

            override fun onDisconnected(endpointId: String) {
                connectedEndpointId = null
                authCode = null
                statusText = "Disconnected."
            }
        }
    }

    val discoveryCallback = remember {
        object : EndpointDiscoveryCallback() {
            override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
                statusText = "Found receiver. Requesting connection..."
                connectionsClient.requestConnection(
                    "Memory-Sender",
                    endpointId,
                    connectionLifecycleCallback
                )
            }

            override fun onEndpointLost(endpointId: String) {
                statusText = "Receiver lost."
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.debug_nearby_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("nearby_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = stringResource(R.string.debug_nearby_no_internet_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (transferProgress > 0f) {
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { transferProgress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (transferSummary.isNotBlank()) {
                                Text(
                                    text = transferSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Both phones must confirm the matching pairing code before transfer begins.
                val visibleCode = authCode
                if (visibleCode != null && pendingEndpointId != null) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nearby_code_card")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.debug_nearby_code_label),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = visibleCode,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        pendingEndpointId?.let { connectionsClient.rejectConnection(it) }
                                        pendingEndpointId = null
                                        authCode = null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(stringResource(R.string.action_reject))
                                }
                                Button(
                                    onClick = {
                                        pendingEndpointId?.let {
                                            connectionsClient.acceptConnection(it, payloadCallback)
                                        }
                                        statusText = "Accepted. Waiting for the other phone..."
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(stringResource(R.string.action_accept))
                                }
                            }
                        }
                    }
                }

                // SHA-256 comparison card
                if (localSha256 != null || receivedSha256 != null || hashMatch != null) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            hashMatch?.let { matched ->
                                Text(
                                    text = stringResource(
                                        if (matched) R.string.debug_nearby_hash_match
                                        else R.string.debug_nearby_hash_mismatch
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (matched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            }
                            localSha256?.let {
                                Text(
                                    text = "Sender SHA-256:\n$it",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                                )
                            }
                            expectedRemoteSha256?.let {
                                Text(
                                    text = "Expected SHA-256:\n$it",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                                )
                            }
                            receivedSha256?.let {
                                Text(
                                    text = "Received SHA-256:\n$it",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                                )
                            }
                        }
                    }
                }

                if (!permissionsGranted) {
                    Button(
                        onClick = { permissionLauncher.launch(permissions) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.debug_nearby_permissions))
                    }
                }

                Button(
                    enabled = !isGenerating,
                    onClick = {
                        isGenerating = true
                        hashMatch = null
                        receivedSha256 = null
                        statusText = "Generating 100 MB random test file..."
                        scope.launch {
                            val (file, digest) = withContext(Dispatchers.IO) {
                                val outFile = File(context.cacheDir, "nearby_debug/sample_100mb.bin").apply {
                                    parentFile?.mkdirs()
                                }
                                val md = MessageDigest.getInstance("SHA-256")
                                val rng = SecureRandom()
                                val buffer = ByteArray(GENERATE_CHUNK_BYTES)
                                var remaining = TEST_FILE_SIZE_BYTES
                                FileOutputStream(outFile).use { out ->
                                    while (remaining > 0) {
                                        rng.nextBytes(buffer)
                                        val toWrite = minOf(remaining, buffer.size.toLong()).toInt()
                                        out.write(buffer, 0, toWrite)
                                        md.update(buffer, 0, toWrite)
                                        remaining -= toWrite
                                    }
                                    out.fd.sync()
                                }
                                val hex = with(Sha256Helper) { md.digest().toHexStringLower() }
                                outFile to hex
                            }
                            localFile = file
                            localSha256 = digest
                            isGenerating = false
                            statusText = "100 MB test file ready. Tap Send 100 MB."
                            onMessage("100 MB test file generated")
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("nearby_generate_button")
                ) {
                    Text(stringResource(R.string.debug_nearby_generate))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        enabled = permissionsGranted && localFile != null && !isGenerating,
                        onClick = {
                            resetConnection()
                            role = NearbyRole.SENDER
                            statusText = "Searching for nearby receiver..."
                            val options = DiscoveryOptions.Builder()
                                .setStrategy(Strategy.P2P_POINT_TO_POINT)
                                .build()
                            connectionsClient.startDiscovery(SERVICE_ID, discoveryCallback, options)
                                .addOnFailureListener {
                                    statusText = "Discovery failed: ${it.message ?: "unknown error"}"
                                }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("nearby_send_button")
                    ) {
                        Text(stringResource(R.string.debug_nearby_send))
                    }

                    OutlinedButton(
                        enabled = permissionsGranted && !isGenerating,
                        onClick = {
                            resetConnection()
                            hashMatch = null
                            receivedSha256 = null
                            expectedRemoteSha256 = null
                            role = NearbyRole.RECEIVER
                            statusText = "Advertising as receiver..."
                            val options = AdvertisingOptions.Builder()
                                .setStrategy(Strategy.P2P_POINT_TO_POINT)
                                .build()
                            connectionsClient.startAdvertising(
                                "Memory-Receiver",
                                SERVICE_ID,
                                connectionLifecycleCallback,
                                options
                            ).addOnFailureListener {
                                statusText = "Advertising failed: ${it.message ?: "unknown error"}"
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("nearby_receive_button")
                    ) {
                        Text(stringResource(R.string.debug_nearby_receive))
                    }
                }

                OutlinedButton(
                    onClick = {
                        resetConnection()
                        statusText = "Stopped."
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.debug_nearby_stop))
                }
            }
        }
    }
}
