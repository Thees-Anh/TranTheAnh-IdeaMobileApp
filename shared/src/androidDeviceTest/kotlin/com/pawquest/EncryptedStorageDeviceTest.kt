package com.pawquest

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.pawquest.data.auth.EncryptedSessionManager
import com.pawquest.data.offline.AndroidOfflineCache
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import com.pawquest.data.offline.OfflineKeys
import com.pawquest.data.security.EncryptedPreferences
import com.pawquest.data.security.KeystoreAesGcm
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class EncryptedStorageDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun raw() = context.getSharedPreferences("pawquest_offline_v2", Context.MODE_PRIVATE)

    @Test fun offlineCacheStoresOnlyCiphertextAndReadsItBack() {
        val cache = AndroidOfflineCache(context)
        val secret = "Quest title ${UUID.randomUUID()}"
        try {
            cache.write(OfflineKeys.QUESTS, secret)
            val stored = raw().getString(OfflineKeys.QUESTS, null)!!
            assertFalse("Plaintext must never reach disk", stored.contains("Quest title"))
            assertEquals(secret, cache.read(OfflineKeys.QUESTS))
        } finally { cache.clear() }
    }

    @Test fun valueMovedToAnotherKeyOrTamperedReadsAsMissing() {
        val cache = AndroidOfflineCache(context)
        try {
            cache.write(OfflineKeys.ACCOUNT, "account")
            cache.write(OfflineKeys.PET, "pet")
            val account = raw().getString(OfflineKeys.ACCOUNT, null)!!
            raw().edit().putString(OfflineKeys.PET, account).commit()
            assertNull("Associated data binds a value to its key", cache.read(OfflineKeys.PET))
            raw().edit().putString(OfflineKeys.ACCOUNT, account.dropLast(4) + "AAA=").commit()
            assertNull("GCM tag rejects modified ciphertext", cache.read(OfflineKeys.ACCOUNT))
            assertNull("Unreadable entries are dropped", raw().getString(OfflineKeys.ACCOUNT, null))
        } finally { cache.clear() }
    }

    @Test fun legacyPlaintextCacheIsDeleted() {
        context.getSharedPreferences("pawquest_offline", Context.MODE_PRIVATE).edit().putString("quests", "old").commit()
        AndroidOfflineCache(context)
        assertNull(context.getSharedPreferences("pawquest_offline", Context.MODE_PRIVATE).getString("quests", null))
    }

    @Test fun legacySessionIsMigratedToTheV2KeyWithoutSignOut() = runBlocking {
        val project = "https://session-migrate-${UUID.randomUUID()}.invalid"
        val id = MessageDigest.getInstance("SHA-256").digest(project.toByteArray()).take(12).joinToString("") { "%02x".format(it) }
        val legacyFile = File(context.noBackupFilesDir, "supabase-session-$id.bin")
        val newFile = File(context.noBackupFilesDir, "supabase-session-v2-$id.bin")
        val session = UserSession(accessToken = "access", refreshToken = "refresh", expiresIn = 3600, tokenType = "bearer")
        val manager = EncryptedSessionManager(context, project)
        try {
            legacyFile.writeText(KeystoreAesGcm("pawquest.supabase.$id").encrypt(Json.encodeToString(session).toByteArray()))
            assertEquals("refresh", manager.loadSession().refreshToken)
            assertFalse("Old file is removed", legacyFile.exists())
            assertTrue("Session now lives in the v2 file", newFile.exists())
            assertFalse(newFile.readText().contains("refresh"))
            assertEquals("refresh", EncryptedSessionManager(context, project).loadSession().refreshToken)
        } finally { manager.deleteSession(); legacyFile.delete() }
    }

    @Test fun encryptedPreferencesMigrateLegacyPlaintextAndStoreOnlyCiphertext() {
        val id = UUID.randomUUID().toString()
        val legacy = context.getSharedPreferences("legacy-$id", Context.MODE_PRIVATE)
        legacy.edit().putString("name", "Mochi").putInt("hunger", 42).putLong("level", 7L).putBoolean("failed", true).commit()
        val prefs = EncryptedPreferences(context, "enc-$id", "pawquest.test.$id", "legacy-$id")
        val raw = context.getSharedPreferences("enc-$id", Context.MODE_PRIVATE)
        try {
            assertEquals("Mochi", prefs.getString("name", null))
            assertEquals(42, prefs.getInt("hunger", 0))
            assertEquals(7L, prefs.getLong("level", 0))
            assertTrue(prefs.getBoolean("failed", false))
            assertTrue("Legacy plaintext is emptied", context.getSharedPreferences("legacy-$id", Context.MODE_PRIVATE).all.isEmpty())
            prefs.edit(commit = true) { putString("title", "Học tiếng Anh").putInt("count", 3) }
            assertFalse(raw.all.values.any { it.toString().contains("Mochi") || it.toString().contains("tiếng Anh") })
            raw.edit().putString("count", raw.getString("hunger", null)).commit()
            assertFalse("Swapped value is rejected", prefs.contains("count"))
            prefs.edit(commit = true) { clear().putString("owner", "u1") }
            assertEquals("u1", prefs.getString("owner", null))
            assertNull(prefs.getString("name", null))
        } finally { raw.edit().clear().commit(); context.deleteSharedPreferences("enc-$id") }
    }

    @Test fun everyEncryptionUsesAFreshIv() {
        val crypto = KeystoreAesGcm("pawquest.test.${UUID.randomUUID()}")
        val first = crypto.encrypt("same".toByteArray())
        val second = crypto.encrypt("same".toByteArray())
        assertNotEquals(first.substringBefore(':'), second.substringBefore(':'))
        assertEquals("same", crypto.decrypt(second).toString(Charsets.UTF_8))
    }
}
