package com.symbiux.memory.data.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// Availability status for strong fingerprint / biometric authentication on this device.
enum class BiometricAvailability {
    AVAILABLE,
    NONE_ENROLLED,
    UNAVAILABLE
}

// Wraps Android BiometricPrompt + Android Keystore (AES-256-GCM) with CryptoObject binding.
// Never stores biometric data. Each lock system uses its own distinct Keystore key alias so
// App Lock and Photo Vault remain completely independent.
object BiometricAuthHelper {
    const val ALIAS_VAULT_BIO = "memory_vault_bio_key_v1"
    const val ALIAS_APP_LOCK_BIO = "memory_app_lock_bio_key_v1"

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun availability(context: Context): BiometricAvailability {
        val manager = BiometricManager.from(context)
        return when (manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NONE_ENROLLED
            else -> BiometricAvailability.UNAVAILABLE
        }
    }

    fun deleteKey(alias: String) {
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(alias)) ks.deleteEntry(alias)
        }
    }

    private fun getOrCreateKey(alias: String): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
            .setRandomizedEncryptionRequired(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        generator.init(builder.build())
        return generator.generateKey()
    }

    private fun getExistingKey(alias: String): SecretKey? {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return ks.getKey(alias, null) as? SecretKey
    }

    // Prompts biometric verification to encrypt [plainBytes] under the system Keystore key [alias].
    fun authenticateAndEncrypt(
        activity: FragmentActivity,
        alias: String,
        title: String,
        subtitle: String,
        negativeLabel: String,
        plainBytes: ByteArray,
        onSuccess: (ivAndCiphertext: ByteArray) -> Unit,
        onError: (message: String) -> Unit
    ) {
        val cipher = try {
            val key = getOrCreateKey(alias)
            Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key) }
        } catch (_: KeyPermanentlyInvalidatedException) {
            deleteKey(alias)
            onError("Fingerprints changed on this phone. Please try enabling again.")
            return
        } catch (_: Exception) {
            onError("Fingerprint key could not be initialized on this device.")
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val authedCipher = result.cryptoObject?.cipher
                    if (authedCipher == null) {
                        onError("Fingerprint authentication did not unlock the key.")
                        return
                    }
                    runCatching {
                        val iv = authedCipher.iv
                        val encrypted = authedCipher.doFinal(plainBytes)
                        val blob = ByteArray(1 + iv.size + encrypted.size)
                        blob[0] = iv.size.toByte()
                        System.arraycopy(iv, 0, blob, 1, iv.size)
                        System.arraycopy(encrypted, 0, blob, 1 + iv.size, encrypted.size)
                        blob
                    }.onSuccess(onSuccess)
                        .onFailure { onError("Could not secure key with fingerprint.") }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_USER_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButtonText(negativeLabel)
            .build()

        prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
    }

    // Prompts biometric verification to decrypt [blob] created by [authenticateAndEncrypt].
    fun authenticateAndDecrypt(
        activity: FragmentActivity,
        alias: String,
        title: String,
        subtitle: String,
        negativeLabel: String,
        blob: ByteArray,
        onSuccess: (plainBytes: ByteArray) -> Unit,
        onKeyInvalidated: () -> Unit,
        onError: (message: String) -> Unit
    ) {
        if (blob.size < 29) {
            onKeyInvalidated()
            return
        }
        val ivLen = blob[0].toInt() and 0xFF
        if (ivLen !in 12..16 || blob.size <= 1 + ivLen + 16) {
            onKeyInvalidated()
            return
        }
        val iv = blob.copyOfRange(1, 1 + ivLen)
        val ciphertext = blob.copyOfRange(1 + ivLen, blob.size)

        val cipher = try {
            val key = getExistingKey(alias)
            if (key == null) {
                onKeyInvalidated()
                return
            }
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            deleteKey(alias)
            onKeyInvalidated()
            return
        } catch (_: Exception) {
            onError("Fingerprint unlock is unavailable. Please enter your PIN.")
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val authedCipher = result.cryptoObject?.cipher
                    if (authedCipher == null) {
                        onError("Fingerprint authentication failed. Please enter your PIN.")
                        return
                    }
                    runCatching {
                        authedCipher.doFinal(ciphertext)
                    }.onSuccess(onSuccess)
                        .onFailure {
                            deleteKey(alias)
                            onKeyInvalidated()
                        }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_USER_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButtonText(negativeLabel)
            .build()

        prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
    }
}
