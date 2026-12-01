package com.pawquest.data.offline

import android.content.Context
import com.pawquest.data.security.KeystoreAesGcm

/**
 * App-private, encrypted offline cache. Every value is AES-256-GCM encrypted with a
 * non-exportable Android Keystore key, its cache key bound as associated data so values
 * cannot be swapped between slots. Backup and device transfer are excluded; the cache is
 * cleared on sign-out/account switch. An unreadable value (tampered, invalidated key) is
 * dropped and reads as missing: the server stays the source of truth.
 */
class AndroidOfflineCache(context: Context) : OfflineCache {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val crypto = KeystoreAesGcm(KEY_ALIAS)

    init {
        // Versions before encryption kept plaintext copies in another file: remove it.
        app.deleteSharedPreferences(LEGACY_PLAINTEXT_FILE)
    }

    override fun read(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        return try {
            crypto.decrypt(stored, key.toByteArray(Charsets.UTF_8)).toString(Charsets.UTF_8)
        } catch (_: Exception) {
            prefs.edit().remove(key).apply()
            null
        }
    }

    override fun write(key: String, value: String) {
        val encrypted = try {
            crypto.encrypt(value.toByteArray(Charsets.UTF_8), key.toByteArray(Charsets.UTF_8))
        } catch (_: Exception) {
            // Keystore unavailable: never fall back to plaintext, just skip this cache entry.
            prefs.edit().remove(key).apply()
            return
        }
        prefs.edit().putString(key, encrypted).apply()
    }

    override fun clear() { prefs.edit().clear().apply() }

    private companion object {
        const val FILE = "pawquest_offline_v2"
        const val LEGACY_PLAINTEXT_FILE = "pawquest_offline"
        const val KEY_ALIAS = "pawquest.offline.cache.v1"
    }
}
