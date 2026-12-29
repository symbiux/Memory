package com.symbiux.memory.data.security

import android.util.Base64
import com.symbiux.memory.data.db.AppPreferenceEntity
import com.symbiux.memory.data.db.MemoryCoreDao
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

// Completely independent App Lock security manager protecting the whole Memory app.
// Uses its own preference keys, Argon2id salt, wrapped verification token, lockout counter,
// and Android Keystore biometric alias — changing App Lock NEVER touches the Photo Vault.
class AppLockKeyManager(
    private val coreDao: MemoryCoreDao,
    private val memoryKb: Int = DEFAULT_ARGON2_MEMORY_KB,
    private val iterations: Int = DEFAULT_ARGON2_ITERATIONS
) {
    private val rng = SecureRandom()

    sealed interface UnlockResult {
        data object Success : UnlockResult
        data object WrongCredential : UnlockResult
        data class LockedOut(val waitSeconds: Int) : UnlockResult
    }

    sealed interface ChangePinResult {
        data object Success : ChangePinResult
        data object WrongCurrentPin : ChangePinResult
        data class LockedOut(val waitSeconds: Int) : ChangePinResult
        data object InvalidNewPin : ChangePinResult
    }

    suspend fun isConfigured(): Boolean =
        !coreDao.getPreference(KEY_PIN_WRAPPED_TOKEN).isNullOrBlank() &&
            !coreDao.getPreference(KEY_PIN_SALT).isNullOrBlank()

    suspend fun isEnabled(): Boolean =
        coreDao.getPreference(KEY_ENABLED) == "true" && isConfigured()

    suspend fun isFingerprintEnabled(): Boolean =
        coreDao.getPreference(KEY_BIO_ENABLED) == "true" &&
            !coreDao.getPreference(KEY_BIO_WRAPPED_TOKEN).isNullOrBlank()

    suspend fun isAutoLockOnBackground(): Boolean =
        coreDao.getPreference(KEY_AUTO_LOCK_BG) != "false"

    suspend fun setupPin(pin: String): ByteArray {
        require(pin.length == 6 && pin.all { it.isDigit() }) { "PIN must be 6 digits" }
        val token = ByteArray(32).also { rng.nextBytes(it) }
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val kek = deriveArgon2id(pin.toByteArray(Charsets.UTF_8), salt)
        val wrapped = wrapToken(token, kek)
        kek.fill(0)

        val now = System.currentTimeMillis()
        coreDao.putPreference(AppPreferenceEntity(KEY_ENABLED, "true", now))
        coreDao.putPreference(AppPreferenceEntity(KEY_PIN_SALT, encode(salt), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_PIN_WRAPPED_TOKEN, encode(wrapped), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_BIO_VERIFY_HASH, Sha256Helper.digestBytes(token), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_ARGON_MEM, memoryKb.toString(), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_ARGON_ITER, iterations.toString(), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_FAILED_ATTEMPTS, "0", now))
        coreDao.putPreference(AppPreferenceEntity(KEY_LOCKOUT_UNTIL, "0", now))
        if (coreDao.getPreference(KEY_AUTO_LOCK_BG) == null) {
            coreDao.putPreference(AppPreferenceEntity(KEY_AUTO_LOCK_BG, "true", now))
        }
        return token
    }

    suspend fun remainingLockoutSeconds(nowMillis: Long = System.currentTimeMillis()): Int {
        val until = coreDao.getPreference(KEY_LOCKOUT_UNTIL)?.toLongOrNull() ?: 0L
        return if (until > nowMillis) ((until - nowMillis) / 1000L).toInt().coerceAtLeast(1) else 0
    }

    suspend fun verifyPin(pin: String, nowMillis: Long = System.currentTimeMillis()): Pair<UnlockResult, ByteArray?> {
        val lockout = remainingLockoutSeconds(nowMillis)
        if (lockout > 0) return UnlockResult.LockedOut(lockout) to null

        val saltB64 = coreDao.getPreference(KEY_PIN_SALT) ?: return UnlockResult.WrongCredential to null
        val wrappedB64 = coreDao.getPreference(KEY_PIN_WRAPPED_TOKEN) ?: return UnlockResult.WrongCredential to null
        val mem = coreDao.getPreference(KEY_ARGON_MEM)?.toIntOrNull() ?: memoryKb
        val iter = coreDao.getPreference(KEY_ARGON_ITER)?.toIntOrNull() ?: iterations

        val kek = deriveArgon2id(pin.toByteArray(Charsets.UTF_8), decode(saltB64), mem, iter)
        val token = try {
            unwrapToken(decode(wrappedB64), kek)
        } finally {
            kek.fill(0)
        }

        return if (token != null) {
            coreDao.putPreference(AppPreferenceEntity(KEY_FAILED_ATTEMPTS, "0", nowMillis))
            coreDao.putPreference(AppPreferenceEntity(KEY_LOCKOUT_UNTIL, "0", nowMillis))
            UnlockResult.Success to token
        } else {
            val attempts = (coreDao.getPreference(KEY_FAILED_ATTEMPTS)?.toIntOrNull() ?: 0) + 1
            coreDao.putPreference(AppPreferenceEntity(KEY_FAILED_ATTEMPTS, attempts.toString(), nowMillis))
            if (attempts >= 5) {
                val penaltySec = (30L shl (attempts - 5).coerceAtMost(4)).coerceAtMost(300L)
                coreDao.putPreference(
                    AppPreferenceEntity(KEY_LOCKOUT_UNTIL, (nowMillis + penaltySec * 1000L).toString(), nowMillis)
                )
                UnlockResult.LockedOut(penaltySec.toInt()) to null
            } else {
                UnlockResult.WrongCredential to null
            }
        }
    }

    suspend fun changePin(
        currentPin: String,
        newPin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): ChangePinResult {
        if (newPin.length != 6 || !newPin.all { it.isDigit() }) {
            return ChangePinResult.InvalidNewPin
        }
        val (check, token) = verifyPin(currentPin, nowMillis)
        return when (check) {
            is UnlockResult.LockedOut -> ChangePinResult.LockedOut(check.waitSeconds)
            is UnlockResult.WrongCredential -> ChangePinResult.WrongCurrentPin
            is UnlockResult.Success -> {
                val activeToken = token ?: return ChangePinResult.WrongCurrentPin
                try {
                    val newSalt = ByteArray(16).also { rng.nextBytes(it) }
                    val newKek = deriveArgon2id(newPin.toByteArray(Charsets.UTF_8), newSalt)
                    val newWrapped = wrapToken(activeToken, newKek)
                    newKek.fill(0)
                    coreDao.putPreference(AppPreferenceEntity(KEY_PIN_SALT, encode(newSalt), nowMillis))
                    coreDao.putPreference(AppPreferenceEntity(KEY_PIN_WRAPPED_TOKEN, encode(newWrapped), nowMillis))
                    coreDao.putPreference(AppPreferenceEntity(KEY_ARGON_MEM, memoryKb.toString(), nowMillis))
                    coreDao.putPreference(AppPreferenceEntity(KEY_ARGON_ITER, iterations.toString(), nowMillis))
                    ChangePinResult.Success
                } finally {
                    activeToken.fill(0)
                }
            }
        }
    }

    suspend fun disableWithPin(currentPin: String, nowMillis: Long = System.currentTimeMillis()): UnlockResult {
        val (res, token) = verifyPin(currentPin, nowMillis)
        token?.fill(0)
        if (res is UnlockResult.Success) {
            clearAllAppLockData(nowMillis)
        }
        return res
    }

    suspend fun clearAllAppLockData(nowMillis: Long = System.currentTimeMillis()) {
        coreDao.putPreference(AppPreferenceEntity(KEY_ENABLED, "false", nowMillis))
        coreDao.putPreference(AppPreferenceEntity(KEY_PIN_SALT, "", nowMillis))
        coreDao.putPreference(AppPreferenceEntity(KEY_PIN_WRAPPED_TOKEN, "", nowMillis))
        coreDao.putPreference(AppPreferenceEntity(KEY_BIO_ENABLED, "false", nowMillis))
        coreDao.putPreference(AppPreferenceEntity(KEY_BIO_WRAPPED_TOKEN, "", nowMillis))
        coreDao.putPreference(AppPreferenceEntity(KEY_BIO_VERIFY_HASH, "", nowMillis))
        coreDao.putPreference(AppPreferenceEntity(KEY_FAILED_ATTEMPTS, "0", nowMillis))
        coreDao.putPreference(AppPreferenceEntity(KEY_LOCKOUT_UNTIL, "0", nowMillis))
        BiometricAuthHelper.deleteKey(BiometricAuthHelper.ALIAS_APP_LOCK_BIO)
    }

    suspend fun saveBiometricToken(wrappedByKeystore: ByteArray) {
        val now = System.currentTimeMillis()
        coreDao.putPreference(AppPreferenceEntity(KEY_BIO_WRAPPED_TOKEN, encode(wrappedByKeystore), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_BIO_ENABLED, "true", now))
    }

    suspend fun getBiometricWrappedToken(): ByteArray? {
        val b64 = coreDao.getPreference(KEY_BIO_WRAPPED_TOKEN)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { decode(b64) }.getOrNull()
    }

    suspend fun verifyBiometricToken(decryptedToken: ByteArray): Boolean {
        val expectedHash = coreDao.getPreference(KEY_BIO_VERIFY_HASH)?.takeIf { it.isNotBlank() } ?: return false
        val actualHash = Sha256Helper.digestBytes(decryptedToken)
        return actualHash.equals(expectedHash, ignoreCase = true)
    }

    suspend fun disableFingerprint() {
        val now = System.currentTimeMillis()
        coreDao.putPreference(AppPreferenceEntity(KEY_BIO_ENABLED, "false", now))
        coreDao.putPreference(AppPreferenceEntity(KEY_BIO_WRAPPED_TOKEN, "", now))
        BiometricAuthHelper.deleteKey(BiometricAuthHelper.ALIAS_APP_LOCK_BIO)
    }

    suspend fun setAutoLockOnBackground(enabled: Boolean) {
        coreDao.putPreference(AppPreferenceEntity(KEY_AUTO_LOCK_BG, enabled.toString(), System.currentTimeMillis()))
    }

    private fun deriveArgon2id(
        secret: ByteArray,
        salt: ByteArray,
        memKb: Int = memoryKb,
        iter: Int = iterations
    ): ByteArray {
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withIterations(iter)
            .withMemoryAsKB(memKb)
            .withParallelism(1)
            .withSalt(salt)
            .build()
        val gen = Argon2BytesGenerator()
        gen.init(params)
        val out = ByteArray(32)
        gen.generateBytes(secret, out, 0, out.size)
        return out
    }

    private fun wrapToken(token: ByteArray, kek: ByteArray): ByteArray {
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(kek, "AES"), GCMParameterSpec(128, iv))
        val enc = cipher.doFinal(token)
        return ByteBuffer.allocate(iv.size + enc.size).put(iv).put(enc).array()
    }

    private fun unwrapToken(blob: ByteArray, kek: ByteArray): ByteArray? = runCatching {
        if (blob.size <= 28) return null
        val iv = blob.copyOfRange(0, 12)
        val enc = blob.copyOfRange(12, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(kek, "AES"), GCMParameterSpec(128, iv))
        cipher.doFinal(enc)
    }.getOrNull()

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(b64: String): ByteArray = Base64.decode(b64, Base64.NO_WRAP)

    companion object {
        const val DEFAULT_ARGON2_MEMORY_KB = 32 * 1024
        const val DEFAULT_ARGON2_ITERATIONS = 3
        const val KEY_ENABLED = "app_lock_enabled"
        const val KEY_PIN_SALT = "app_lock_pin_salt"
        const val KEY_PIN_WRAPPED_TOKEN = "app_lock_pin_wrapped_token"
        const val KEY_ARGON_MEM = "app_lock_argon_mem"
        const val KEY_ARGON_ITER = "app_lock_argon_iter"
        const val KEY_FAILED_ATTEMPTS = "app_lock_failed_attempts"
        const val KEY_LOCKOUT_UNTIL = "app_lock_lockout_until"
        const val KEY_BIO_ENABLED = "app_lock_bio_enabled"
        const val KEY_BIO_WRAPPED_TOKEN = "app_lock_bio_wrapped_token"
        const val KEY_BIO_VERIFY_HASH = "app_lock_bio_verify_hash"
        const val KEY_AUTO_LOCK_BG = "app_lock_auto_lock_bg"
    }
}
