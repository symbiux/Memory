package com.symbiux.memory.data.vault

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

// Derives PIN and recovery-code wrapping keys using Bouncy Castle Argon2id (approved library).
// Wraps a random 256-bit Vault Master Key (VMK) with AES-256-GCM so changing a PIN never
// needs to re-encrypt every Vault photo. Never logs PINs, codes, salts, or keys.
class VaultKeyManager(
    private val coreDao: MemoryCoreDao,
    private val memoryKb: Int = DEFAULT_ARGON2_MEMORY_KB,
    private val iterations: Int = DEFAULT_ARGON2_ITERATIONS
) {
    private val rng = SecureRandom()

    data class SetupResult(
        val masterKeyBytes: ByteArray,
        val recoveryCode: String
    )

    sealed interface UnlockResult {
        data class Success(val masterKeyBytes: ByteArray) : UnlockResult
        data object WrongCredential : UnlockResult
        data class LockedOut(val waitSeconds: Int) : UnlockResult
    }

    suspend fun isConfigured(): Boolean =
        !coreDao.getPreference(KEY_PIN_WRAPPED_VMK).isNullOrBlank() &&
            !coreDao.getPreference(KEY_PIN_SALT).isNullOrBlank()

    suspend fun setupVault(pin: String): SetupResult {
        require(pin.length == 6 && pin.all { it.isDigit() }) { "PIN must be 6 digits" }
        val masterKey = ByteArray(32).also { rng.nextBytes(it) }
        val recoveryCode = generateRecoveryCode()

        val pinSalt = ByteArray(16).also { rng.nextBytes(it) }
        val pinKek = deriveArgon2id(pin.toByteArray(Charsets.UTF_8), pinSalt)
        val pinWrapped = wrapKey(masterKey, pinKek)
        pinKek.fill(0)

        val recSalt = ByteArray(16).also { rng.nextBytes(it) }
        val normalizedRec = normalizeRecoveryCode(recoveryCode)
        val recKek = deriveArgon2id(normalizedRec.toByteArray(Charsets.UTF_8), recSalt)
        val recWrapped = wrapKey(masterKey, recKek)
        recKek.fill(0)

        val now = System.currentTimeMillis()
        coreDao.putPreference(AppPreferenceEntity(KEY_PIN_SALT, encode(pinSalt), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_PIN_WRAPPED_VMK, encode(pinWrapped), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_REC_SALT, encode(recSalt), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_REC_WRAPPED_VMK, encode(recWrapped), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_ARGON_MEM, memoryKb.toString(), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_ARGON_ITER, iterations.toString(), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_FAILED_ATTEMPTS, "0", now))
        coreDao.putPreference(AppPreferenceEntity(KEY_LOCKOUT_UNTIL, "0", now))

        return SetupResult(masterKeyBytes = masterKey, recoveryCode = recoveryCode)
    }

    suspend fun remainingLockoutSeconds(nowMillis: Long = System.currentTimeMillis()): Int {
        val until = coreDao.getPreference(KEY_LOCKOUT_UNTIL)?.toLongOrNull() ?: 0L
        return if (until > nowMillis) ((until - nowMillis) / 1000L).toInt().coerceAtLeast(1) else 0
    }

    suspend fun unlockWithPin(pin: String, nowMillis: Long = System.currentTimeMillis()): UnlockResult {
        val lockout = remainingLockoutSeconds(nowMillis)
        if (lockout > 0) return UnlockResult.LockedOut(lockout)

        val saltB64 = coreDao.getPreference(KEY_PIN_SALT) ?: return UnlockResult.WrongCredential
        val wrappedB64 = coreDao.getPreference(KEY_PIN_WRAPPED_VMK) ?: return UnlockResult.WrongCredential
        val mem = coreDao.getPreference(KEY_ARGON_MEM)?.toIntOrNull() ?: memoryKb
        val iter = coreDao.getPreference(KEY_ARGON_ITER)?.toIntOrNull() ?: iterations

        val kek = deriveArgon2id(pin.toByteArray(Charsets.UTF_8), decode(saltB64), mem, iter)
        val masterKey = try {
            unwrapKey(decode(wrappedB64), kek)
        } finally {
            kek.fill(0)
        }

        return if (masterKey != null) {
            coreDao.putPreference(AppPreferenceEntity(KEY_FAILED_ATTEMPTS, "0", nowMillis))
            coreDao.putPreference(AppPreferenceEntity(KEY_LOCKOUT_UNTIL, "0", nowMillis))
            UnlockResult.Success(masterKey)
        } else {
            val attempts = (coreDao.getPreference(KEY_FAILED_ATTEMPTS)?.toIntOrNull() ?: 0) + 1
            coreDao.putPreference(AppPreferenceEntity(KEY_FAILED_ATTEMPTS, attempts.toString(), nowMillis))
            if (attempts >= 5) {
                val penaltySec = (30L shl (attempts - 5).coerceAtMost(4)).coerceAtMost(300L)
                coreDao.putPreference(
                    AppPreferenceEntity(KEY_LOCKOUT_UNTIL, (nowMillis + penaltySec * 1000L).toString(), nowMillis)
                )
                UnlockResult.LockedOut(penaltySec.toInt())
            } else {
                UnlockResult.WrongCredential
            }
        }
    }

    suspend fun unlockWithRecoveryCode(code: String, nowMillis: Long = System.currentTimeMillis()): UnlockResult {
        val lockout = remainingLockoutSeconds(nowMillis)
        if (lockout > 0) return UnlockResult.LockedOut(lockout)

        val saltB64 = coreDao.getPreference(KEY_REC_SALT) ?: return UnlockResult.WrongCredential
        val wrappedB64 = coreDao.getPreference(KEY_REC_WRAPPED_VMK) ?: return UnlockResult.WrongCredential
        val mem = coreDao.getPreference(KEY_ARGON_MEM)?.toIntOrNull() ?: memoryKb
        val iter = coreDao.getPreference(KEY_ARGON_ITER)?.toIntOrNull() ?: iterations

        val normalized = normalizeRecoveryCode(code)
        val kek = deriveArgon2id(normalized.toByteArray(Charsets.UTF_8), decode(saltB64), mem, iter)
        val masterKey = try {
            unwrapKey(decode(wrappedB64), kek)
        } finally {
            kek.fill(0)
        }

        return if (masterKey != null) {
            coreDao.putPreference(AppPreferenceEntity(KEY_FAILED_ATTEMPTS, "0", nowMillis))
            coreDao.putPreference(AppPreferenceEntity(KEY_LOCKOUT_UNTIL, "0", nowMillis))
            UnlockResult.Success(masterKey)
        } else {
            UnlockResult.WrongCredential
        }
    }

    sealed interface ChangePinResult {
        data class Success(val masterKeyBytes: ByteArray) : ChangePinResult
        data object WrongCurrentPin : ChangePinResult
        data class LockedOut(val waitSeconds: Int) : ChangePinResult
        data object InvalidNewPin : ChangePinResult
    }

    // Re-wraps the existing Vault Master Key with a new Argon2id salt/PIN after verifying the current PIN.
    // Never needs to re-encrypt locked photos and never touches App Lock preferences.
    suspend fun changePin(
        currentPin: String,
        newPin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): ChangePinResult {
        if (newPin.length != 6 || !newPin.all { it.isDigit() }) {
            return ChangePinResult.InvalidNewPin
        }
        return when (val verify = unlockWithPin(currentPin, nowMillis)) {
            is UnlockResult.LockedOut -> ChangePinResult.LockedOut(verify.waitSeconds)
            is UnlockResult.WrongCredential -> ChangePinResult.WrongCurrentPin
            is UnlockResult.Success -> {
                val newSalt = ByteArray(16).also { rng.nextBytes(it) }
                val newKek = deriveArgon2id(newPin.toByteArray(Charsets.UTF_8), newSalt)
                val newWrapped = wrapKey(verify.masterKeyBytes, newKek)
                newKek.fill(0)
                coreDao.putPreference(AppPreferenceEntity(KEY_PIN_SALT, encode(newSalt), nowMillis))
                coreDao.putPreference(AppPreferenceEntity(KEY_PIN_WRAPPED_VMK, encode(newWrapped), nowMillis))
                coreDao.putPreference(AppPreferenceEntity(KEY_ARGON_MEM, memoryKb.toString(), nowMillis))
                coreDao.putPreference(AppPreferenceEntity(KEY_ARGON_ITER, iterations.toString(), nowMillis))
                ChangePinResult.Success(verify.masterKeyBytes)
            }
        }
    }

    suspend fun isFingerprintEnabled(): Boolean =
        coreDao.getPreference(KEY_BIO_ENABLED) == "true" &&
            !coreDao.getPreference(KEY_BIO_WRAPPED_VMK).isNullOrBlank()

    suspend fun isAutoLockOnBackground(): Boolean =
        coreDao.getPreference(KEY_AUTO_LOCK_BG) != "false"

    suspend fun saveBiometricMasterKey(wrappedByKeystore: ByteArray) {
        val now = System.currentTimeMillis()
        coreDao.putPreference(AppPreferenceEntity(KEY_BIO_WRAPPED_VMK, encode(wrappedByKeystore), now))
        coreDao.putPreference(AppPreferenceEntity(KEY_BIO_ENABLED, "true", now))
    }

    suspend fun getBiometricWrappedMasterKey(): ByteArray? {
        val b64 = coreDao.getPreference(KEY_BIO_WRAPPED_VMK)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { decode(b64) }.getOrNull()
    }

    suspend fun disableFingerprint() {
        val now = System.currentTimeMillis()
        coreDao.putPreference(AppPreferenceEntity(KEY_BIO_ENABLED, "false", now))
        coreDao.putPreference(AppPreferenceEntity(KEY_BIO_WRAPPED_VMK, "", now))
        com.symbiux.memory.data.security.BiometricAuthHelper.deleteKey(
            com.symbiux.memory.data.security.BiometricAuthHelper.ALIAS_VAULT_BIO
        )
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

    private fun wrapKey(masterKey: ByteArray, kek: ByteArray): ByteArray {
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(kek, "AES"), GCMParameterSpec(128, iv))
        val enc = cipher.doFinal(masterKey)
        return ByteBuffer.allocate(iv.size + enc.size).put(iv).put(enc).array()
    }

    private fun unwrapKey(blob: ByteArray, kek: ByteArray): ByteArray? = runCatching {
        if (blob.size <= 28) return null
        val iv = blob.copyOfRange(0, 12)
        val enc = blob.copyOfRange(12, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(kek, "AES"), GCMParameterSpec(128, iv))
        cipher.doFinal(enc)
    }.getOrNull()

    private fun generateRecoveryCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val groups = (0 until 4).map {
            (0 until 4).map { alphabet[rng.nextInt(alphabet.length)] }.joinToString("")
        }
        return groups.joinToString("-")
    }

    private fun normalizeRecoveryCode(raw: String): String =
        raw.uppercase().replace(Regex("[^A-Z0-9]"), "")

    private fun encode(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(b64: String): ByteArray =
        Base64.decode(b64, Base64.NO_WRAP)

    companion object {
        const val DEFAULT_ARGON2_MEMORY_KB = 32 * 1024 // 32 MiB responsive on mid-range Android 11+ phones
        const val DEFAULT_ARGON2_ITERATIONS = 3
        const val KEY_PIN_SALT = "vault_pin_salt"
        const val KEY_PIN_WRAPPED_VMK = "vault_pin_wrapped_vmk"
        const val KEY_REC_SALT = "vault_rec_salt"
        const val KEY_REC_WRAPPED_VMK = "vault_rec_wrapped_vmk"
        const val KEY_ARGON_MEM = "vault_argon_mem"
        const val KEY_ARGON_ITER = "vault_argon_iter"
        const val KEY_FAILED_ATTEMPTS = "vault_failed_attempts"
        const val KEY_LOCKOUT_UNTIL = "vault_lockout_until"
        const val KEY_BIO_ENABLED = "vault_bio_enabled"
        const val KEY_BIO_WRAPPED_VMK = "vault_bio_wrapped_vmk"
        const val KEY_AUTO_LOCK_BG = "vault_auto_lock_bg"
    }
}
