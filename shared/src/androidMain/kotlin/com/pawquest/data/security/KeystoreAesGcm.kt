package com.pawquest.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-256-GCM with a non-exportable key held in Android Keystore under [alias].
 * Output is `base64(iv):base64(ciphertext+tag)`; a fresh random IV is required for every
 * encryption. [aad] binds a ciphertext to its context (e.g. the cache key it was stored under),
 * so a value moved to another slot fails authentication. Any tampering, a wrong [aad] or an
 * invalidated key makes [decrypt] throw; callers treat that as "no data".
 */
class KeystoreAesGcm(private val alias: String) {
    // Only a handle to the Keystore entry is cached; key material never leaves Keystore.
    @Volatile private var cached: SecretKey? = null

    private fun key(): SecretKey = cached ?: synchronized(this) { cached ?: loadOrCreate().also { cached = it } }

    private fun loadOrCreate(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true).build())
        }.generateKey()
    }

    fun encrypt(plain: ByteArray, aad: ByteArray? = null): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        aad?.let(cipher::updateAAD)
        val encrypted = cipher.doFinal(plain)
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    fun decrypt(stored: String, aad: ByteArray? = null): ByteArray {
        val parts = stored.split(':', limit = 2)
        require(parts.size == 2) { "Not an encrypted value" }
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, Base64.decode(parts[0], Base64.NO_WRAP)))
        }
        aad?.let(cipher::updateAAD)
        return cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP))
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}
