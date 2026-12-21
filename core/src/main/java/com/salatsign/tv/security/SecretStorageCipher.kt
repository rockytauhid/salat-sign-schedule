// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Envelope encryption abstraction for long-lived secrets stored in Preferences DataStore
 * (TV EC identity private key and Multi-TV group secret).
 *
 * Uses an Android Keystore AES-256-GCM master key (API 26+ compatible, no lock-screen auth
 * requirement so unattended Android TV signage boots cleanly after `RECEIVE_BOOT_COMPLETED`).
 */
interface SecretStorageCipher {

    sealed interface DecryptResult {
        data class Success(
            val plaintext: String,
            val needsReencryption: Boolean = false
        ) : DecryptResult

        data class KeyLost(val reason: String) : DecryptResult
    }

    fun encrypt(plaintext: String): String
    fun decrypt(stored: String): DecryptResult

    companion object {
        const val PREFIX_V1: String = "enc:v1:"
    }
}

/**
 * Pass-through cipher for deterministic JVM unit tests where AndroidKeyStore is unavailable.
 */
object NoOpSecretStorageCipher : SecretStorageCipher {
    override fun encrypt(plaintext: String): String = plaintext

    override fun decrypt(stored: String): SecretStorageCipher.DecryptResult =
        SecretStorageCipher.DecryptResult.Success(plaintext = stored, needsReencryption = false)
}

/**
 * Android Keystore-backed AES-256-GCM envelope cipher (API 26+).
 *
 * Stored format: `enc:v1:<ivBase64>:<ciphertextWithTagBase64>`.
 * Legacy unprefixed plaintext values are decrypted transparently with `needsReencryption = true`
 * so `SettingsRepository` can migrate them in place without rotating keys or breaking
 * existing paired phones or linked peer TVs.
 */
class AndroidKeystoreSecretCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
    private val keyStoreProvider: String = ANDROID_KEYSTORE
) : SecretStorageCipher {

    companion object {
        const val DEFAULT_KEY_ALIAS: String = "salatsign_datastore_kek_v1"
        private const val ANDROID_KEYSTORE: String = "AndroidKeyStore"
        private const val TRANSFORMATION: String = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS: Int = 128
        private const val GCM_IV_BYTES: Int = 12
    }

    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(keyStoreProvider).apply { load(null) }
        val existing = ks.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, keyStoreProvider)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .setUserAuthenticationRequired(false)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    override fun encrypt(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        require(iv != null && iv.size == GCM_IV_BYTES) { "Keystore AES-GCM produced invalid IV" }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val b64 = Base64.getEncoder()
        return "${SecretStorageCipher.PREFIX_V1}${b64.encodeToString(iv)}:${b64.encodeToString(ciphertext)}"
    }

    override fun decrypt(stored: String): SecretStorageCipher.DecryptResult {
        if (stored.isEmpty()) {
            return SecretStorageCipher.DecryptResult.Success("", needsReencryption = false)
        }
        if (!stored.startsWith(SecretStorageCipher.PREFIX_V1)) {
            // Legacy unencrypted DataStore value: accept and flag for in-place migration.
            return SecretStorageCipher.DecryptResult.Success(stored, needsReencryption = true)
        }
        val payload = stored.removePrefix(SecretStorageCipher.PREFIX_V1)
        val parts = payload.split(":", limit = 2)
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            return SecretStorageCipher.DecryptResult.KeyLost("Corrupted encrypted secret format")
        }
        return try {
            val ks = KeyStore.getInstance(keyStoreProvider).apply { load(null) }
            val key = ks.getKey(keyAlias, null) as? SecretKey
                ?: return SecretStorageCipher.DecryptResult.KeyLost("Android Keystore key missing")
            val iv = Base64.getDecoder().decode(parts[0])
            if (iv.size != GCM_IV_BYTES) {
                return SecretStorageCipher.DecryptResult.KeyLost("Invalid encrypted secret IV")
            }
            val ct = Base64.getDecoder().decode(parts[1])
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plain = cipher.doFinal(ct).toString(StandardCharsets.UTF_8)
            SecretStorageCipher.DecryptResult.Success(plain, needsReencryption = false)
        } catch (e: GeneralSecurityException) {
            SecretStorageCipher.DecryptResult.KeyLost(e.javaClass.simpleName + ": " + (e.message ?: "Keystore decrypt failed"))
        } catch (e: IllegalArgumentException) {
            SecretStorageCipher.DecryptResult.KeyLost("Invalid Base64 in encrypted secret: ${e.message}")
        } catch (e: Exception) {
            SecretStorageCipher.DecryptResult.KeyLost(e.javaClass.simpleName + ": " + (e.message ?: "Secret decrypt error"))
        }
    }
}
