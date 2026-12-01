package com.pawquest.data.security

import android.content.Context
import android.content.SharedPreferences

/**
 * SharedPreferences whose values are AES-256-GCM encrypted with a Keystore key ([KeystoreAesGcm]).
 * Each value is bound to its preference key as associated data, so values cannot be swapped
 * between keys. Key names stay readable; they carry no user data. An unreadable value
 * (tampered, invalidated key) is removed and reads as absent. If Keystore fails on write the
 * key is removed instead: a plaintext fallback is never written.
 *
 * [legacyPlaintextFile], when given, is migrated once (values re-encrypted) and then deleted.
 */
class EncryptedPreferences(context: Context, file: String, keyAlias: String, legacyPlaintextFile: String? = null) {
    private val app = context.applicationContext
    private val prefs: SharedPreferences = app.getSharedPreferences(file, Context.MODE_PRIVATE)
    private val crypto = KeystoreAesGcm(keyAlias)

    init {
        if (legacyPlaintextFile != null) synchronized(MIGRATION_LOCK) { migrate(legacyPlaintextFile) }
    }

    private fun migrate(legacyFile: String) {
        val legacy = app.getSharedPreferences(legacyFile, Context.MODE_PRIVATE)
        val values = legacy.all
        if (values.isNotEmpty()) {
            val editor = prefs.edit()
            values.forEach { (key, value) ->
                if (value != null && !prefs.contains(key)) encryptInto(editor, key, value.toString())
            }
            editor.commit()
        }
        legacy.edit().clear().commit()
        app.deleteSharedPreferences(legacyFile)
    }

    private fun aad(key: String) = key.toByteArray(Charsets.UTF_8)

    private fun encryptInto(editor: SharedPreferences.Editor, key: String, value: String) {
        try { editor.putString(key, crypto.encrypt(value.toByteArray(Charsets.UTF_8), aad(key))) }
        catch (_: Exception) { editor.remove(key) }
    }

    private fun read(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        return try { crypto.decrypt(stored, aad(key)).toString(Charsets.UTF_8) }
        catch (_: Exception) { prefs.edit().remove(key).apply(); null }
    }

    fun contains(key: String) = read(key) != null
    fun getString(key: String, default: String?): String? = read(key) ?: default
    fun getInt(key: String, default: Int): Int = read(key)?.toIntOrNull() ?: default
    fun getLong(key: String, default: Long): Long = read(key)?.toLongOrNull() ?: default
    fun getBoolean(key: String, default: Boolean): Boolean = read(key)?.toBooleanStrictOrNull() ?: default

    inner class Editor internal constructor(private val editor: SharedPreferences.Editor) {
        fun putString(key: String, value: String?): Editor {
            if (value == null) editor.remove(key) else encryptInto(editor, key, value)
            return this
        }
        fun putInt(key: String, value: Int) = putString(key, value.toString())
        fun putLong(key: String, value: Long) = putString(key, value.toString())
        fun putBoolean(key: String, value: Boolean) = putString(key, value.toString())
        fun remove(key: String): Editor { editor.remove(key); return this }
        fun clear(): Editor { editor.clear(); return this }
    }

    /** Applies [block] as one SharedPreferences transaction ([commit] = synchronous). */
    fun edit(commit: Boolean = false, block: Editor.() -> Unit) {
        val editor = prefs.edit()
        Editor(editor).block()
        if (commit) editor.commit() else editor.apply()
    }

    private companion object { val MIGRATION_LOCK = Any() }
}
