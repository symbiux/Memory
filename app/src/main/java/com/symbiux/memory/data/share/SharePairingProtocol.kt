package com.symbiux.memory.data.share

import android.net.Uri
import android.os.Build
import java.security.SecureRandom
import java.util.Base64

// Holds one short-lived pairing session encoded inside the receiver's QR code.
// A fresh 256-bit key is generated for every Receive session and expires after 2 minutes.
data class SharePairingSession(
    val token: String,
    val deviceName: String,
    val keyBytes: ByteArray,
    val visualCode: String,
    val expiresAtMillis: Long
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean = nowMillis >= expiresAtMillis

    fun remainingSeconds(nowMillis: Long = System.currentTimeMillis()): Int =
        ((expiresAtMillis - nowMillis).coerceAtLeast(0L) / 1000L).toInt()

    // Builds the endpoint name advertised over Nearby Connections without leaking private data.
    fun advertisingName(): String = "MEM|$token|$deviceName"

    // Encodes the pairing offer into a compact QR URI string.
    fun toQrPayload(): String {
        val keyEncoded = Base64.getUrlEncoder().withoutPadding().encodeToString(keyBytes)
        val safeName = Uri.encode(deviceName)
        return "$SCHEME://$HOST/$VERSION?id=$token&name=$safeName&key=$keyEncoded&code=$visualCode&exp=$expiresAtMillis"
    }

    // Overwrites the in-memory key when the session finishes or expires.
    fun wipeKey() {
        keyBytes.fill(0)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SharePairingSession) return false
        return token == other.token &&
            deviceName == other.deviceName &&
            keyBytes.contentEquals(other.keyBytes) &&
            visualCode == other.visualCode &&
            expiresAtMillis == other.expiresAtMillis
    }

    override fun hashCode(): Int {
        var result = token.hashCode()
        result = 31 * result + deviceName.hashCode()
        result = 31 * result + keyBytes.contentHashCode()
        result = 31 * result + visualCode.hashCode()
        result = 31 * result + expiresAtMillis.hashCode()
        return result
    }

    companion object {
        const val SCHEME = "memory-share"
        const val HOST = "pair"
        const val VERSION = "v1"
        const val KEY_LENGTH_BYTES = 32 // 256-bit AES key
        const val EXPIRY_MILLIS = 2L * 60L * 1000L // 2 minutes

        private val secureRandom = SecureRandom()

        fun createNew(
            deviceName: String = defaultDeviceName(),
            nowMillis: Long = System.currentTimeMillis()
        ): SharePairingSession {
            val key = ByteArray(KEY_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
            val tokenBytes = ByteArray(6).also { secureRandom.nextBytes(it) }
            val token = tokenBytes.joinToString("") { "%02x".format(it) }
            val code = "%04d".format(secureRandom.nextInt(10_000))
            val cleanName = deviceName.replace("|", " ").trim().take(28).ifEmpty { "Android phone" }
            return SharePairingSession(
                token = token,
                deviceName = cleanName,
                keyBytes = key,
                visualCode = code,
                expiresAtMillis = nowMillis + EXPIRY_MILLIS
            )
        }

        // Parses and validates a scanned QR string, rejecting malformed or expired codes.
        fun parseQrPayload(
            raw: String,
            nowMillis: Long = System.currentTimeMillis()
        ): SharePairingSession? {
            if (!raw.startsWith("$SCHEME://$HOST/$VERSION?")) return null
            val queryPart = raw.substringAfter("?", missingDelimiterValue = "")
            if (queryPart.isEmpty()) return null
            val params = queryPart.split("&").mapNotNull { entry ->
                val idx = entry.indexOf('=')
                if (idx <= 0) null
                else entry.substring(0, idx) to Uri.decode(entry.substring(idx + 1))
            }.toMap()

            val token = params["id"]?.takeIf { it.matches(Regex("^[0-9a-fA-F]{12}$")) } ?: return null
            val keyEncoded = params["key"] ?: return null
            val code = params["code"]?.takeIf { it.matches(Regex("^\\d{4}$")) } ?: return null
            val exp = params["exp"]?.toLongOrNull() ?: return null
            val name = params["name"]?.replace("|", " ")?.trim()?.take(28).orEmpty()
                .ifEmpty { "Memory phone" }

            val keyBytes = runCatching { Base64.getUrlDecoder().decode(keyEncoded) }.getOrNull() ?: return null
            if (keyBytes.size != KEY_LENGTH_BYTES) return null

            val session = SharePairingSession(
                token = token.lowercase(),
                deviceName = name,
                keyBytes = keyBytes,
                visualCode = code,
                expiresAtMillis = exp
            )
            return if (session.isExpired(nowMillis)) null else session
        }

        fun extractTokenFromEndpointName(endpointName: String): String? {
            if (!endpointName.startsWith("MEM|")) return null
            val parts = endpointName.split("|", limit = 3)
            return parts.getOrNull(1)?.lowercase()?.takeIf { it.length == 12 }
        }

        fun extractDisplayNameFromEndpointName(endpointName: String): String {
            if (!endpointName.startsWith("MEM|")) return endpointName.ifBlank { "Nearby phone" }
            val parts = endpointName.split("|", limit = 3)
            return parts.getOrNull(2)?.ifBlank { "Nearby phone" } ?: "Nearby phone"
        }

        fun defaultDeviceName(): String {
            val model = Build.MODEL?.trim().orEmpty()
            val manufacturer = Build.MANUFACTURER?.trim()?.replaceFirstChar { it.uppercase() }.orEmpty()
            return when {
                model.isBlank() -> "Memory phone"
                model.startsWith(manufacturer, ignoreCase = true) -> model
                else -> "$manufacturer $model".trim()
            }.take(28)
        }
    }
}
